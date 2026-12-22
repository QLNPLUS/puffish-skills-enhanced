package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.event.Event;
import com.sighs.apricityui.event.MouseEvent;
import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import com.sighs.apricityui.screen.ApricityScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.puffish.skillsenhanced.editor.EditorDocument;
import net.puffish.skillsenhanced.network.SkillsEditorNetwork;
import org.lwjgl.glfw.GLFW;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** AUI chrome around the existing Minecraft-native skill graph renderer and editor actions. */
public final class AuiSkillsEditorScreen extends ApricityScreen implements EditorHistoryContext {
	private static final float AUI_DOCUMENT_Z = 400.0f;
	private static final float THEME_FADE_Z = 950.0f;
	private static final long THEME_FADE_DURATION_MS = 160L;
	private final EditorDocument document;
	private final Consumer<EditorDocument> saveHandler;
	private final CategoryActions categoryActions;
	private final BooleanSupplier confirmInstanceDeletion;
	private final SkillsEditorScreen canvas;
	private boolean graphInputCaptured;
	private Document boundDocument;
	private String lastStatus;
	private String lastZoom;
	private String lastTitle;
	private String lastConnectionMode;
	private Boolean lastConnectionActive;
	private String lastPreview;
	private boolean categoryMenuOpen;
	private boolean guideMenuOpen;
	private Boolean lastGuideVerticalUi;
	private Boolean lastGuideHorizontalUi;
	private Integer lastGuideSpacingUi;
	private Boolean lastGuideToggleActive;
	private Document lastThemedDocument;
	private EditorTheme.ColorTheme lastAppliedTheme;
	private Document lastThemeButtonDocument;
	private EditorTheme.ColorTheme lastThemeButtonSelection;
	private int themeTransitionPhase;
	private long themeTransitionStartedAt;
	private String pendingThemeId;
	private String lastCanvasOverlayHtml;
	private String lastHighlightOpacity;

	public AuiSkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler, CategoryActions categoryActions) {
		this(document, saveHandler, categoryActions, () -> false);
	}

	public AuiSkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler,
			CategoryActions categoryActions, BooleanSupplier confirmInstanceDeletion) {
		this(document, saveHandler, categoryActions, null, false, confirmInstanceDeletion);
	}

	private AuiSkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler,
			CategoryActions categoryActions, SkillsEditorScreen existingCanvas) {
		this(document, saveHandler, categoryActions, existingCanvas, false, () -> false);
	}

	private AuiSkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler,
			CategoryActions categoryActions, SkillsEditorScreen existingCanvas, boolean fadeIn) {
		this(document, saveHandler, categoryActions, existingCanvas, fadeIn, () -> false);
	}

	private AuiSkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler,
			CategoryActions categoryActions, SkillsEditorScreen existingCanvas, boolean fadeIn,
			BooleanSupplier confirmInstanceDeletion) {
		super("screens/skills_editor.html");
		this.document = document;
		this.saveHandler = saveHandler;
		this.categoryActions = categoryActions;
		this.confirmInstanceDeletion = confirmInstanceDeletion == null ? () -> false : confirmInstanceDeletion;
		this.canvas = existingCanvas == null
				? new SkillsEditorScreen(document, saveHandler, SkillsEditorNetwork::saveWithoutReload,
						SkillsEditorNetwork::reloadResources, true, categoryActions, this.confirmInstanceDeletion)
				: existingCanvas;
		if (fadeIn) {
			themeTransitionPhase = 2;
			themeTransitionStartedAt = System.currentTimeMillis();
		}
	}

	@Override
	protected void init() {
		super.init();
		graphInputCaptured = false;
		var client = Minecraft.getInstance();
		EditorTheme.loadIfNeeded(client.gameDirectory.toPath());
		var page = getLinkedDocument();
		if (page == null) {
			canvas.prepareExternalScreen(client, width, height, this);
			Minecraft.getInstance().setScreen(new SkillsEditorScreen(document, saveHandler,
					SkillsEditorNetwork::saveWithoutReload, SkillsEditorNetwork::reloadResources, false, categoryActions,
					confirmInstanceDeletion));
			return;
		}
		prepareCanvasViewport(page, client);
		populatePage(page);
		bindPageEvents(page);
	}

	@Override
	public void resize(int width, int height) {
		var client = Minecraft.getInstance();
		super.resize(width, height);
		var page = getLinkedDocument();
		if (page != null) {
			// AUI resolves its document viewport asynchronously. Rebuild the page after a window resize so
			// the toolbar/sidebar/canvas all use the new viewport instead of the previous layout.
			page.refresh();
			prepareCanvasViewport(page, client);
			populatePage(page);
			resetPageCaches();
			bindPageEvents(page);
		} else {
			canvas.prepareExternalScreen(client, width, height, this);
		}
	}

	private void syncCanvasViewport(Document page, double scaleX, double scaleY) {
		var canvasElement = page.getElementById("editor-canvas");
		var bounds = canvasElement == null ? null : canvasElement.getBoundingClientRect();
		if (bounds == null) {
			return;
		}
		canvas.setExternalCanvasViewport(bounds.left, bounds.top, bounds.right, bounds.bottom, scaleX, scaleY);
	}

	private void prepareCanvasViewport(Document page, Minecraft client) {
		page.setViewportZoom(EditorTheme.uiScale());
		var scaleX = Math.max(0.0001, page.getViewportScaleX());
		var scaleY = Math.max(0.0001, page.getViewportScaleY());
		// Keep the native canvas in the same logical coordinate space as the zoomed AUI page.
		// Using the scaled screen dimensions avoids a stale/rounded document viewport leaving
		// an uncovered strip at the right or bottom edge.
		var canvasElement = page.getElementById("editor-canvas");
		var canvasBounds = canvasElement == null ? null : canvasElement.getBoundingClientRect();
		var logicalWidth = width / scaleX;
		var logicalHeight = height / scaleY;
		if (canvasBounds != null) {
			logicalWidth = Math.max(logicalWidth, canvasBounds.right);
			logicalHeight = Math.max(logicalHeight, canvasBounds.bottom + 32.0);
		}
		canvas.prepareExternalScreen(client, Math.max(1, (int) Math.ceil(logicalWidth)),
				Math.max(1, (int) Math.ceil(logicalHeight)), this);
		if (canvasBounds != null) {
			canvas.setExternalCanvasViewport(canvasBounds.left, canvasBounds.top, canvasBounds.right,
					canvasBounds.bottom, scaleX, scaleY);
		}
	}

	@Override
	public void removed() {
		if (EditorOverlayNavigation.isOpeningOverlayFrom(this)) {
			return;
		}
		super.removed();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		var frameStarted = EditorRenderDiagnostics.start(EditorRenderDiagnostics.FRAME);
		context.fill(0, 0, width, height, 0xff202428);
		UiDraw.flush(context);
		var page = getLinkedDocument();
		var viewportScaleX = page == null ? 1.0 : Math.max(0.0001, page.getViewportScaleX());
		var viewportScaleY = page == null ? 1.0 : Math.max(0.0001, page.getViewportScaleY());
		if (page != null) {
			syncCanvasViewport(page, viewportScaleX, viewportScaleY);
		}
		var matrices = context.pose();
		matrices.pushMatrix();
		matrices.scale((float) viewportScaleX, (float) viewportScaleY);
		try {
			canvas.renderCanvas(context, (int) Math.round(mouseX / viewportScaleX), (int) Math.round(mouseY / viewportScaleY));
			canvas.flushRenderBuffers(context);
			canvas.renderExternalPaletteIcons(context,
					(int) Math.round(mouseX / viewportScaleX), (int) Math.round(mouseY / viewportScaleY));
		} finally {
			matrices.popMatrix();
		}
		if (page != null) {
			var syncStarted = EditorRenderDiagnostics.start(EditorRenderDiagnostics.AUI_SYNC);
			syncCanvasOverlays(page);
			refreshLabels(page);
			EditorRenderDiagnostics.record(EditorRenderDiagnostics.AUI_SYNC, syncStarted);
		}
		matrices.pushMatrix();
		matrices.translate(0.0f, 0.0f);
		var documentStarted = EditorRenderDiagnostics.start(EditorRenderDiagnostics.AUI_DOCUMENT);
		try {
			super.extractRenderState(context, mouseX, mouseY, delta);
			UiDraw.flush(context);
		} finally {
			matrices.popMatrix();
			EditorRenderDiagnostics.record(EditorRenderDiagnostics.AUI_DOCUMENT, documentStarted);
		}
		AuiRuntimeDiagnostics.capture(this, page, null, false, AUI_DOCUMENT_Z);
		if (!EditorOverlayNavigation.isRenderingBehind() && !categoryMenuOpen) {
			matrices.pushMatrix();
			matrices.scale((float) viewportScaleX, (float) viewportScaleY);
			try {
				canvas.renderExternalOverlays(context,
						(int) Math.round(mouseX / viewportScaleX), (int) Math.round(mouseY / viewportScaleY));
			} finally {
				matrices.popMatrix();
			}
		}
		if (!EditorOverlayNavigation.isRenderingBehind()) {
			renderThemeTransition(context);
		}
		EditorRenderDiagnostics.record(EditorRenderDiagnostics.FRAME, frameStarted);
		if (!EditorOverlayNavigation.isRenderingBehind()) {
			EditorRenderDiagnostics.renderOverlay(context, font, 8, 40, width);
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		int keyCode = event.key();
		int scanCode = event.scancode();
		int modifiers = event.modifiers();
		if (keyCode == GLFW.GLFW_KEY_F8) {
			EditorRenderDiagnostics.toggle();
			return true;
		}
		if (canvas.isContextMenuOpen()) {
			if (keyCode == GLFW.GLFW_KEY_ESCAPE) canvas.dismissContextMenu();
			return true;
		}
		if (EditorHistoryShortcuts.hasControlModifier(modifiers)
				&& (keyCode == GLFW.GLFW_KEY_C || keyCode == GLFW.GLFW_KEY_V)) {
			canvas.keyPressed(new net.minecraft.client.input.KeyEvent(keyCode, scanCode, modifiers));
			var page = getLinkedDocument();
			if (page != null) {
				populateDefinitionRows(page);
				refreshLabels(page);
			}
			return true;
		}
		if (EditorHistoryShortcuts.hasControlModifier(modifiers) && keyCode == GLFW.GLFW_KEY_S) {
			canvas.saveOnlyFromExternalUi();
			refreshLabels(getLinkedDocument());
			return true;
		}
		var historyCommand = EditorHistoryShortcuts.commandFor(keyCode, modifiers);
		if (historyCommand != EditorHistoryShortcuts.Command.NONE) {
			applyHistoryCommand(historyCommand);
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			requestBeforeLeaving(this::closeImmediately);
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
			canvas.keyPressed(new net.minecraft.client.input.KeyEvent(keyCode, scanCode, modifiers));
			return true;
		}
		if (!categoryMenuOpen && !EditorHistoryShortcuts.hasControlModifier(modifiers)
				&& (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT
						|| keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_DOWN)
				&& canvas.keyPressed(new net.minecraft.client.input.KeyEvent(keyCode, scanCode, modifiers))) {
			refreshLabels(getLinkedDocument());
			return true;
		}
		return super.keyPressed(event);
	}

	@Override public EditorDocument historyDocument() { return document; }
	@Override public SkillsEditorScreen historyCanvas() { return canvas; }
	@Override public Screen historyRootScreen() { return this; }

	@Override
	public boolean applyHistoryCommand(EditorHistoryShortcuts.Command command) {
		var changed = canvas.applyHistoryCommand(command);
		var page = getLinkedDocument();
		if (page != null) {
			lastCanvasOverlayHtml = null;
			populatePage(page);
		}
		return changed;
	}

	private void populatePage(Document page) {
		var title = page.getElementById("editor-title");
		if (title != null) {
			title.setTextContent(canvas.getEditorTitle());
		}
		populateDefinitionRows(page);
		populateCategoryMenu(page);
		setGuideMenuOpen(guideMenuOpen, page);
		refreshLabels(page);
	}

	private void resetPageCaches() {
		lastCanvasOverlayHtml = null;
		lastStatus = null;
		lastZoom = null;
		lastTitle = null;
		lastConnectionMode = null;
		lastConnectionActive = null;
		lastPreview = null;
		lastGuideVerticalUi = null;
		lastGuideHorizontalUi = null;
		lastGuideSpacingUi = null;
		lastGuideToggleActive = null;
	}

	private void bindPageEvents(Document page) {
		if (boundDocument == page) {
			return;
		}
		boundDocument = page;
		lastCanvasOverlayHtml = null;
		lastStatus = null;
		lastZoom = null;
		lastTitle = null;
		lastConnectionMode = null;
		lastPreview = null;
		lastGuideVerticalUi = null;
		lastGuideHorizontalUi = null;
		lastGuideSpacingUi = null;
		lastGuideToggleActive = null;
		page.addEventListener("mousedown", this::onMouseDown);
		page.addEventListener("mousemove", this::onMouseMove);
		page.addEventListener("mouseup", this::onMouseUp);
		page.addEventListener("wheel", this::onWheel);
		page.addEventListener("contextmenu", Event::preventDefault);
	}

	private void handleAction(Element actionElement) {
		var action = actionElement.getAttribute("data-action");
		switch (action) {
			case "create-skill" -> {
				canvas.createSkill();
				populatePage(getLinkedDocument());
			}
			case "category" -> canvas.openCategoryProperties();
			case "new-category" -> requestBeforeLeaving(canvas::openCreateCategory);
			case "toggle-category-menu" -> toggleCategoryMenu(getLinkedDocument());
			case "select-category" -> {
				canvas.selectCategory(actionElement.getAttribute("data-category"));
				categoryMenuOpen = false;
				populateCategoryMenu(getLinkedDocument());
			}
			case "import-category" -> requestBeforeLeaving(canvas::importSelectedCategory);
			case "toggle-guide-menu" -> setGuideMenuOpen(!guideMenuOpen, getLinkedDocument());
			case "toggle-guide-vertical" -> canvas.toggleGuideVertical();
			case "toggle-guide-horizontal" -> canvas.toggleGuideHorizontal();
			case "set-guide-spacing" -> applyGuideSpacing(actionElement.getAttribute("data-spacing"));
			case "adjust-guide-spacing" -> adjustGuideSpacing(actionElement.getAttribute("data-delta"));
			case "reset-guide-offset" -> canvas.resetGuideOffset();
			case "connections" -> canvas.toggleConnectionMode();
			case "exclusive" -> canvas.toggleExclusiveConnection();
			case "direction" -> canvas.toggleBidirectional();
			case "ui-zoom-in" -> adjustEditorUiScale(1);
			case "ui-zoom-out" -> adjustEditorUiScale(-1);
			case "preview" -> canvas.cyclePreviewState();
			case "theme-color" -> beginThemeRefresh(actionElement.getAttribute("data-theme"));
			case "save" -> canvas.saveOnlyFromExternalUi();
			case "save-reload" -> canvas.saveFromExternalUi();
			case "reload-resources" -> canvas.reloadResourcesFromExternalUi();
			case "help" -> canvas.openHelp();
			case "close" -> requestBeforeLeaving(this::closeImmediately);
			case "edit-definition" -> canvas.editDefinition(actionElement.getAttribute("data-definition"));
			default -> { }
		}
		refreshLabels(getLinkedDocument());
	}

	private void adjustEditorUiScale(int direction) {
		var client = Minecraft.getInstance();
		var scale = EditorTheme.adjustUiScale(direction, client.gameDirectory.toPath());
		var page = getLinkedDocument();
		if (page != null) {
			page.setViewportZoom(scale);
			prepareCanvasViewport(page, client);
			lastCanvasOverlayHtml = null;
			refreshLabels(page);
		}
	}

	private void requestBeforeLeaving(Runnable continueAction) {
		canvas.finishActiveCanvasGesture();
		if (!canvas.hasUnsavedChanges()) {
			continueAction.run();
			return;
		}
		var dialog = new AuiUnsavedChangesScreen(this, canvas, continueAction);
		EditorOverlayNavigation.open(Minecraft.getInstance(), this, dialog);
	}

	void deleteCurrentCategoryWithPrompt() {
		requestBeforeLeaving(canvas::deleteCurrentCategory);
	}

	@Override
	public void onClose() {
		requestBeforeLeaving(this::closeImmediately);
	}

	private void closeImmediately() {
		Minecraft.getInstance().setScreen(null);
	}

	private void beginThemeRefresh(String themeId) {
		if (themeTransitionPhase != 0) {
			return;
		}
		if (EditorTheme.current().id().equalsIgnoreCase(themeId)) {
			return;
		}
		pendingThemeId = themeId;
		themeTransitionPhase = 1;
		themeTransitionStartedAt = System.currentTimeMillis();
	}

	private void renderThemeTransition(GuiGraphicsExtractor context) {
		if (themeTransitionPhase == 0) {
			return;
		}
		var now = System.currentTimeMillis();
		var progress = Math.min(1.0, (double) (now - themeTransitionStartedAt) / THEME_FADE_DURATION_MS);
		var eased = progress * progress * (3.0 - 2.0 * progress);
		var alpha = (int) Math.round(255.0 * (themeTransitionPhase == 1 ? eased : 1.0 - eased));
		var matrices = context.pose();
		matrices.pushMatrix();
		matrices.translate(0.0f, 0.0f);
		context.fill(0, 0, width, height, (alpha << 24));
		UiDraw.flush(context);
		matrices.popMatrix();
		if (progress < 1.0) {
			return;
		}
		if (themeTransitionPhase == 1) {
			canvas.selectTheme(pendingThemeId);
			Minecraft.getInstance().setScreen(
					new AuiSkillsEditorScreen(document, saveHandler, categoryActions, canvas, true, confirmInstanceDeletion));
		} else {
			themeTransitionPhase = 0;
			pendingThemeId = null;
		}
	}

	private void onMouseDown(Event event) {
		if (!(event instanceof MouseEvent mouse)) {
			return;
		}
		if (themeTransitionPhase != 0) {
			event.preventDefault();
			return;
		}
		var x = mouse.clientX;
		var y = mouse.clientY;
		var actionElement = closestAttribute(event.target, "data-action");
		var action = actionElement == null ? "" : actionElement.getAttribute("data-action");
		var overCategoryMenu = insideCategoryMenu(x, y);
		var overGuideMenu = insideGuideMenu(x, y);
		if (categoryMenuOpen && !overCategoryMenu && !"toggle-category-menu".equals(action)) {
			setCategoryMenuOpen(false, getLinkedDocument());
		}
		if (guideMenuOpen && !overGuideMenu && !"toggle-guide-menu".equals(action)) {
			setGuideMenuOpen(false, getLinkedDocument());
		}
		if (canvas.isContextMenuOpen()) {
			event.preventDefault();
			canvas.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(mouse.button, 0)), false);
			graphInputCaptured = false;
			var page = getLinkedDocument();
			if (page != null) {
				populateDefinitionRows(page);
				refreshLabels(page);
			}
			return;
		}
		if (mouse.button == GLFW.GLFW_MOUSE_BUTTON_2 && !overCategoryMenu && insideEditorInput(x, y)) {
			event.preventDefault();
			canvas.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(mouse.button, 0)), false);
			graphInputCaptured = false;
			return;
		}
		if (mouse.button == GLFW.GLFW_MOUSE_BUTTON_1 && dispatchScaleOrFooterActionAt(x, y, action)) {
			event.preventDefault();
			return;
		}
		if (actionElement != null) {
			if (mouse.button == GLFW.GLFW_MOUSE_BUTTON_1) {
				event.preventDefault();
				handleAction(actionElement);
			}
			return;
		}
		if (overCategoryMenu || overGuideMenu) {
			event.preventDefault();
			return;
		}
		if (!insideEditorInput(x, y)) {
			return;
		}
		graphInputCaptured = canvas.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(mouse.button, 0)), false);
	}

	private void onMouseMove(Event event) {
		if (themeTransitionPhase != 0 || !(event instanceof MouseEvent mouse) || !graphInputCaptured) {
			return;
		}
		canvas.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(mouse.clientX, mouse.clientY, new net.minecraft.client.input.MouseButtonInfo(0, 0)), mouse.movementX, mouse.movementY);
	}

	private void onMouseUp(Event event) {
		if (themeTransitionPhase != 0 || !(event instanceof MouseEvent mouse) || !graphInputCaptured) {
			return;
		}
		canvas.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(mouse.clientX, mouse.clientY, new net.minecraft.client.input.MouseButtonInfo(mouse.button, 0)));
		graphInputCaptured = false;
		populatePage(getLinkedDocument());
	}

	private void onWheel(Event event) {
		if (themeTransitionPhase != 0 || !(event instanceof MouseEvent mouse)) {
			return;
		}
		if (insideCategoryMenu(mouse.clientX, mouse.clientY)) {
			return;
		}
		if (insideGuideMenu(mouse.clientX, mouse.clientY)) {
			return;
		}
		if (!insideEditorInput(mouse.clientX, mouse.clientY)) {
			return;
		}
		canvas.mouseScrolled(mouse.clientX, mouse.clientY, 0.0, -Math.signum(mouse.deltaY));
		refreshLabels(getLinkedDocument());
		populateDefinitionRows(getLinkedDocument());
	}

	private void populateDefinitionRows(Document page) {
		if (page == null) {
			return;
		}
		var rows = page.getElementById("definition-list");
		if (rows == null) {
			return;
		}
		var html = new StringBuilder();
		var ids = canvas.getVisibleDefinitionIds();
		for (var definitionId : ids) {
			var selected = canvas.isPaletteDefinitionSelected(definitionId) ? " selected" : "";
			html.append("<div class=\"palette-row").append(selected).append("\" data-definition=\"")
					.append(escapeHtml(definitionId)).append("\"><div class=\"palette-icon-space\"></div>")
					.append("<div class=\"palette-labels\"><div class=\"palette-title\">")
					.append(escapeHtml(document.getSkillTitle(definitionId)))
					.append("</div><div class=\"palette-id\">").append(escapeHtml(definitionId)).append("</div></div>")
					.append("<span class=\"palette-uses\">").append(document.getDefinitionUseCount(definitionId)).append("</span>")
					.append("<button class=\"palette-edit\" type=\"button\" data-action=\"edit-definition\" data-definition=\"")
					.append(escapeHtml(definitionId)).append("\">…</button></div>");
		}
		rows.setInnerHTML(html.toString());
		var empty = page.getElementById("library-empty");
		if (empty != null) {
			empty.setInlineStyleProperty("display", ids.isEmpty() ? "block" : "none");
		}
		var count = page.getElementById("library-count");
		if (count != null) {
			count.setTextContent(Integer.toString(document.getDefinitionIds().size()));
		}
	}

	public void setAvailableCategories(java.util.List<String> categories) {
		canvas.setAvailableCategories(categories);
		var page = getLinkedDocument();
		if (page != null) {
			populateCategoryMenu(page);
			refreshLabels(page);
		}
	}

	private void populateCategoryMenu(Document page) {
		if (page == null) {
			return;
		}
		var toggle = page.getElementById("category-picker-toggle");
		if (toggle != null) {
			var selected = canvas.getSelectedCategory();
			toggle.setTextContent(selected == null ? EditorLanguage.translate("选择分类 ▾") : selected + " ▾");
		}
		var menu = page.getElementById("category-menu");
		if (menu == null) {
			return;
		}
		var html = new StringBuilder();
		for (var category : canvas.getAvailableCategories()) {
			html.append("<button type=\"button\" class=\"category-option\" data-action=\"select-category\" data-category=\"")
					.append(escapeHtml(category)).append("\">")
					.append(escapeHtml(category.equals(canvas.getSelectedCategory()) ? "✓  " + category : category))
					.append("</button>");
		}
		if (html.isEmpty()) {
			html.append("<div class=\"category-option\">").append(escapeHtml(EditorLanguage.translate("尚未找到可用分类"))).append("</div>");
		}
		menu.setInnerHTML(html.toString());
		menu.setInlineStyleProperty("display", categoryMenuOpen ? "block" : "none");
	}

	private void toggleCategoryMenu(Document page) {
		if (page == null) {
			return;
		}
		setCategoryMenuOpen(!categoryMenuOpen, page);
	}

	private void setCategoryMenuOpen(boolean open, Document page) {
		categoryMenuOpen = open;
		if (page == null) {
			return;
		}
		var menu = page.getElementById("category-menu");
		if (menu != null) {
			menu.setInlineStyleProperty("display", open ? "block" : "none");
		}
	}

	private void applyGuideSpacing(String rawSpacing) {
		try {
			canvas.setGuideSpacing(Integer.parseInt(rawSpacing == null ? "" : rawSpacing.trim()));
		} catch (NumberFormatException ignored) {
		}
	}

	private void adjustGuideSpacing(String rawDelta) {
		try {
			canvas.setGuideSpacing(canvas.getGuideSpacing() + Integer.parseInt(rawDelta == null ? "" : rawDelta.trim()));
		} catch (NumberFormatException ignored) {
		}
	}

	private void setGuideMenuOpen(boolean open, Document page) {
		guideMenuOpen = open;
		if (page == null) {
			return;
		}
		var menu = page.getElementById("guide-menu");
		if (menu != null) {
			menu.setInlineStyleProperty("display", open ? "block" : "none");
		}
	}

	private boolean insideGuideMenu(double x, double y) {
		if (!guideMenuOpen) {
			return false;
		}
		var page = getLinkedDocument();
		var menu = page == null ? null : page.getElementById("guide-menu");
		if (menu == null || !menu.isVisible) {
			return false;
		}
		var bounds = menu.getBoundingClientRect();
		return x >= bounds.left && x < bounds.right && y >= bounds.top && y < bounds.bottom;
	}

	private void refreshGuideMenu(Document page) {
		if (page == null) {
			return;
		}
		setStaticText(page, "guide-picker-toggle", "参考线 ▾");
		setStaticText(page, "guide-section", "间距（像素）");
		setStaticText(page, "guide-hint", "按住 Alt 拖动画布可移动参考线");
		setStaticText(page, "guide-reset-offset", "复位参考线位置");
		var vertical = canvas.isGuideVerticalVisible();
		if (!Boolean.valueOf(vertical).equals(lastGuideVerticalUi)) {
			setGuideOption(page, "guide-toggle-vertical", vertical, "竖向参考线");
			lastGuideVerticalUi = vertical;
		}
		var horizontal = canvas.isGuideHorizontalVisible();
		if (!Boolean.valueOf(horizontal).equals(lastGuideHorizontalUi)) {
			setGuideOption(page, "guide-toggle-horizontal", horizontal, "横向参考线");
			lastGuideHorizontalUi = horizontal;
		}
		var spacing = canvas.getGuideSpacing();
		if (!Integer.valueOf(spacing).equals(lastGuideSpacingUi)) {
			setText(page, "guide-spacing-value", spacing + " px");
			for (var preset : page.querySelectorAll(".guide-preset")) {
				var selected = Integer.toString(spacing).equals(preset.getAttribute("data-spacing"));
				preset.setAttribute("class", selected ? "guide-preset active" : "guide-preset");
			}
			lastGuideSpacingUi = spacing;
		}
		var active = canvas.isGuideVisible();
		if (!Boolean.valueOf(active).equals(lastGuideToggleActive)) {
			var toggle = page.getElementById("guide-picker-toggle");
			if (toggle != null) {
				toggle.setAttribute("class", active ? "toolbar-button active" : "toolbar-button");
				toggle.setAttribute("title", EditorLanguage.translate("参考线设置"));
				toggle.setAttribute("aria-label", EditorLanguage.translate("参考线设置"));
			}
			lastGuideToggleActive = active;
		}
	}

	private void setGuideOption(Document page, String id, boolean on, String label) {
		var element = page.getElementById(id);
		if (element == null) {
			return;
		}
		element.setAttribute("class", on ? "guide-option on" : "guide-option");
		var text = EditorLanguage.translate(on ? "✓ " + label : label);
		if (!text.equals(element.getTextContent())) {
			element.setTextContent(text);
		}
	}

	private boolean insideCategoryMenu(double x, double y) {
		if (!categoryMenuOpen) {
			return false;
		}
		var page = getLinkedDocument();
		var menu = page == null ? null : page.getElementById("category-menu");
		if (menu == null || !menu.isVisible) {
			return false;
		}
		var bounds = menu.getBoundingClientRect();
		return x >= bounds.left && x < bounds.right && y >= bounds.top && y < bounds.bottom;
	}

	private void refreshLabels(Document page) {
		if (page == null) {
			return;
		}
		applyTheme(page);
		refreshThemeButtons(page);
		setStaticText(page, "add-skill", "新增技能");
		setStaticText(page, "category-settings", "分类设置");
		setStaticText(page, "create-category", "新建分类");
		setStaticText(page, "import-category", "导入分类");
		setStaticText(page, "save-editor", "保存");
		setStaticText(page, "save-reload-editor", "保存并重载");
		setStaticText(page, "reload-resources-editor", "资源包重载");
		setStaticText(page, "help-editor", "*");
		var helpButton = page.getElementById("help-editor");
		if (helpButton != null) helpButton.setAttribute("title", EditorLanguage.translate("编辑器操作说明"));
		refreshUiZoomButtonLabels(page);
		refreshGuideMenu(page);
		setStaticText(page, "close-editor", "关闭");
		setStaticText(page, "library-title", "技能库");
		setStaticText(page, "library-help", "拖入画布放置 · …编辑");
		setStaticText(page, "library-empty", "创建技能后会显示在这里");
		setStaticText(page, "connection-mode", "连线模式");
		setTextWhenChanged(page, "editor-title", canvas.getEditorTitle(), lastTitle);
		lastTitle = canvas.getEditorTitle();
		setTextWhenChanged(page, "status", canvas.getStatus(), lastStatus);
		lastStatus = canvas.getStatus();
		setTextWhenChanged(page, "zoom-label", canvas.getZoomLabel(), lastZoom);
		lastZoom = canvas.getZoomLabel();
		setText(page, "cursor-position", canvas.getCursorPositionLabel());
		setTextWhenChanged(page, "connection-mode", canvas.getConnectionModeLabel(), lastConnectionMode);
		lastConnectionMode = canvas.getConnectionModeLabel();
		var connectionModeButton = page.getElementById("connection-mode");
		var connectionActive = canvas.isConnectionModeActive();
		if (connectionModeButton != null && !Boolean.valueOf(connectionActive).equals(lastConnectionActive)) {
			connectionModeButton.setInlineStyleProperty("background", connectionActive ? "var(--bedrock-green)" : "");
			connectionModeButton.setInlineStyleProperty("border-color", connectionActive ? "var(--bedrock-green-bright)" : "");
			lastConnectionActive = connectionActive;
		}
		// Keep stateful toggle labels tied to the actual canvas mode without resetting them
		// to their initial HTML values before checking whether they changed.
		setText(page, "connection-type", canvas.getConnectionTypeLabel());
		setText(page, "connection-direction", canvas.getConnectionDirectionLabel());
		var preview = EditorLanguage.translate("预览: ") + canvas.getPreviewLabel();
		setTextWhenChanged(page, "preview-state", preview, lastPreview);
		lastPreview = preview;
	}

	private void syncCanvasOverlays(Document page) {
		var container = page.getElementById("canvas-overlays");
		if (container == null) {
			return;
		}
		var html = new StringBuilder();
		if (canvas.isSelectionBoxVisible()) {
			var bounds = canvas.getSelectionBoxBounds();
			var centerX = (bounds[0] + bounds[2]) / 2.0 - 164;
			var centerY = (bounds[1] + bounds[3]) / 2.0 - 34;
			var width = Math.max(1, bounds[2] - bounds[0]);
			var height = Math.max(1, bounds[3] - bounds[1]);
			var theme = EditorTheme.current();
			var strokeWidth = 1.0 / Math.max(0.0001, page.getViewportScaleX());
			html.append("<div class=\"canvas-selection-box\" style=\"border-width:")
					.append(strokeWidth).append("px;border-color:")
					.append(theme.brightCss()).append(";background-color:").append(theme.selectionOverlayCss())
					.append(";left:")
					.append(centerX).append("px;top:").append(centerY).append("px;width:").append(width)
					.append("px;height:").append(height).append("px;\"></div>");
		}
		for (var outline : canvas.getCanvasNodeOutlines()) {
			var theme = EditorTheme.current();
			var highlighted = outline.highlighted();
			var outlineColor = highlighted && !outline.hovered() ? theme.lightCss()
					: outline.hovered() && !outline.selected() && !outline.connecting() ? "#eef3f4" : theme.brightCss();
			var baseStrokeWidth = 2.0;
			var strokeWidth = baseStrokeWidth / Math.max(0.0001, page.getViewportScaleX());
			var active = outline.selected() || outline.connecting();
			html.append("<div class=\"canvas-node-outline");
			if (outline.selected()) html.append(" selected");
			if (outline.highlighted()) html.append(" highlighted");
			if (outline.hovered()) html.append(" hovered");
			if (outline.connecting()) html.append(" connecting");
			html.append("\" style=\"border-width:").append(strokeWidth).append("px;border-color:")
					.append(outlineColor).append(";background-color:")
					.append(active ? theme.nodeSelectionOverlayCss() : "transparent").append(";box-shadow:")
					.append(highlighted ? "0 0 " + (4.0 / Math.max(0.0001, page.getViewportScaleX()))
							+ "px var(--bedrock-accent-light)" : "none").append(";left:")
					.append(outline.centerX() - 164).append("px;top:")
					.append(outline.centerY() - 34).append("px;width:").append(outline.size()).append("px;height:")
					.append(outline.size()).append("px;\"></div>");
		}
		var markup = html.toString();
		if (!markup.equals(lastCanvasOverlayHtml)) {
			container.setInnerHTML(markup);
			lastCanvasOverlayHtml = markup;
		}
		var highlightOpacity = Float.toString(canvas.getDefinitionHighlightAlpha());
		if (!highlightOpacity.equals(lastHighlightOpacity)) {
			for (var outline : page.querySelectorAll(".canvas-node-outline.highlighted")) {
				outline.setInlineStyleProperty("opacity", highlightOpacity);
			}
			lastHighlightOpacity = highlightOpacity;
		}
	}

	private void applyTheme(Document page) {
		var theme = EditorTheme.current();
		if (page == lastThemedDocument && theme == lastAppliedTheme) {
			return;
		}
		for (var id : new String[]{"toolbar", "library", "editor-canvas", "footer"}) {
			var root = page.getElementById(id);
			if (root != null) {
				applyThemeVariables(root, theme);
			}
		}
		for (var selector : new String[]{".toolbar-button", ".palette-edit", ".palette-row", ".category-option",
				".theme-swatch", ".canvas-node-outline", ".canvas-selection-box", "#library-title", "#library-count",
				"#save-editor", "#save-reload-editor", "#reload-resources-editor", "#canvas-overlays"}) {
			for (var element : page.querySelectorAll(selector)) {
				applyThemeVariables(element, theme);
			}
		}
		var toolbar = page.getElementById("toolbar");
		if (toolbar != null) toolbar.setInlineStyleProperty("border-bottom-color", theme.primaryCss());
		var libraryTitle = page.getElementById("library-title");
		if (libraryTitle != null) libraryTitle.setInlineStyleProperty("border-left-color", theme.brightCss());
		var libraryCount = page.getElementById("library-count");
		if (libraryCount != null) {
			libraryCount.setInlineStyleProperty("border-color", theme.brightCss());
			libraryCount.setInlineStyleProperty("background-color", theme.selectedCss());
			libraryCount.setInlineStyleProperty("color", theme.lightCss());
		}
		for (var buttonId : new String[]{"save-editor", "reload-resources-editor"}) {
			var button = page.getElementById(buttonId);
			if (button != null) {
				button.setInlineStyleProperty("border-color", theme.brightCss());
				button.setInlineStyleProperty("background-color", theme.primaryCss());
			}
		}
		for (var row : page.querySelectorAll(".palette-row.selected")) {
			row.setInlineStyleProperty("border-color", theme.brightCss());
		}
		for (var swatch : page.querySelectorAll(".theme-swatch.selected")) {
			swatch.setInlineStyleProperty("outline-color", theme.brightCss());
		}
		lastConnectionActive = null;
		lastThemedDocument = page;
		lastAppliedTheme = theme;
	}

	private void applyThemeVariables(Element element, EditorTheme.ColorTheme theme) {
		element.setInlineStyleProperty("--bedrock-green", theme.primaryCss());
		element.setInlineStyleProperty("--bedrock-green-bright", theme.brightCss());
		element.setInlineStyleProperty("--bedrock-green-hover", theme.hoverCss());
		element.setInlineStyleProperty("--bedrock-selected-bg", theme.selectedCss());
		element.setInlineStyleProperty("--bedrock-accent-light", theme.lightCss());
		element.setInlineStyleProperty("--bedrock-accent-text", theme.accentTextCss());
		element.setInlineStyleProperty("--bedrock-selection-overlay", theme.selectionOverlayCss());
		element.setInlineStyleProperty("--bedrock-node-selection-overlay", theme.nodeSelectionOverlayCss());
	}

	private void refreshThemeButtons(Document page) {
		var selected = EditorTheme.current();
		if (page == lastThemeButtonDocument && selected == lastThemeButtonSelection) {
			return;
		}
		for (var theme : EditorTheme.ColorTheme.values()) {
			var button = page.getElementById("theme-" + theme.id());
			if (button != null) {
				var active = theme == selected;
				button.setAttribute("class", active ? "theme-swatch selected" : "theme-swatch");
				button.setAttribute("aria-pressed", Boolean.toString(active));
				var label = EditorLanguage.translate("主题颜色：" + theme.label());
				button.setAttribute("title", label);
				button.setAttribute("aria-label", label);
			}
		}
		var container = page.getElementById("theme-colors");
		if (container != null) {
			container.setAttribute("aria-label", EditorLanguage.translate("主题颜色"));
		}
		lastThemeButtonDocument = page;
		lastThemeButtonSelection = selected;
	}

	private void setTextWhenChanged(Document page, String id, String text, String previous) {
		if (!text.equals(previous)) {
			setText(page, id, text);
		}
	}

	private void setText(Document page, String id, String text) {
		var element = page.getElementById(id);
		var localized = EditorLanguage.translate(text);
		if (element != null && !localized.equals(element.getTextContent())) {
			element.setTextContent(localized);
		}
	}

	private void refreshUiZoomButtonLabels(Document page) {
		var percent = Math.round(EditorTheme.uiScale() * 100.0) + "%";
		setElementTitle(page, "ui-zoom-in", "放大编辑器界面", percent);
		setElementTitle(page, "ui-zoom-out", "缩小编辑器界面", percent);
	}

	private void setElementTitle(Document page, String id, String label, String percent) {
		var element = page.getElementById(id);
		if (element == null) {
			return;
		}
		var localized = EditorLanguage.translate(label) + " (" + percent + ")";
		if (!localized.equals(element.getAttribute("title"))) {
			element.setAttribute("title", localized);
		}
		if (!localized.equals(element.getAttribute("aria-label"))) {
			element.setAttribute("aria-label", localized);
		}
	}

	private void setStaticText(Document page, String id, String sourceText) {
		var element = page.getElementById(id);
		var localized = EditorLanguage.translate(sourceText);
		if (element != null && !localized.equals(element.getTextContent())) {
			element.setTextContent(localized);
		}
	}

	private boolean insideEditorInput(double x, double y) {
		var page = getLinkedDocument();
		var viewportHeight = page == null ? height : page.getViewportSize().height();
		return x >= 164 && y >= 34 && y < viewportHeight - 32
				|| x >= 4 && x < 160 && y >= 58 && y < viewportHeight - 32;
	}

	private boolean dispatchScaleOrFooterActionAt(double x, double y, String actualAction) {
		var page = getLinkedDocument();
		if (page == null) {
			return false;
		}
		var viewport = page.getViewportSize();
		if ("ui-zoom-in".equals(actualAction) || "ui-zoom-out".equals(actualAction)) return false;
		if (y < viewport.height() - 25 || y >= viewport.height() - 5) {
			return false;
		}
		if (x >= 8 && x < 66 && !"connections".equals(actualAction)) {
			canvas.toggleConnectionMode();
		} else if (x >= 70 && x < 116 && !"exclusive".equals(actualAction)) {
			canvas.toggleExclusiveConnection();
		} else if (x >= 120 && x < 166 && !"direction".equals(actualAction)) {
			canvas.toggleBidirectional();
		} else if (x >= 170 && x < 270 && !"preview".equals(actualAction)) {
			canvas.cyclePreviewState();
		} else {
			return false;
		}
		refreshLabels(page);
		return true;
	}

	private Element closestAttribute(Object target, String attribute) {
		if (!(target instanceof Element element)) {
			return null;
		}
		var current = element;
		while (current != null) {
			if (current.hasAttribute(attribute)) {
				return current;
			}
			current = current.parentElement;
		}
		return null;
	}

	private String escapeHtml(String value) {
		return value.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;")
				.replace("\"", "&quot;")
				.replace("'", "&#39;");
	}
}
