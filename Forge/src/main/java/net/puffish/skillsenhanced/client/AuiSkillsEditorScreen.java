package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.event.Event;
import com.sighs.apricityui.event.MouseEvent;
import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import com.sighs.apricityui.screen.ApricityScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.puffish.skillsenhanced.editor.EditorDocument;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** AUI chrome around the existing Minecraft-native skill graph renderer and editor actions. */
public final class AuiSkillsEditorScreen extends ApricityScreen {
	private final EditorDocument document;
	private final Consumer<EditorDocument> saveHandler;
	private final CategoryActions categoryActions;
	private final SkillsEditorScreen canvas;
	private boolean graphInputCaptured;
	private Document boundDocument;
	private String lastStatus;
	private String lastZoom;
	private String lastTitle;
	private String lastConnectionMode;
	private Boolean lastConnectionActive;
	private String lastConnectionType;
	private String lastConnectionDirection;
	private String lastPreview;
	private boolean categoryMenuOpen;
	private Document lastThemedDocument;
	private EditorTheme.ColorTheme lastAppliedTheme;
	private Document lastThemeButtonDocument;
	private EditorTheme.ColorTheme lastThemeButtonSelection;

	public AuiSkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler, CategoryActions categoryActions) {
		super("screens/skills_editor.html");
		this.document = document;
		this.saveHandler = saveHandler;
		this.categoryActions = categoryActions;
		this.canvas = new SkillsEditorScreen(document, saveHandler, true, categoryActions);
	}

	@Override
	protected void init() {
		super.init();
		graphInputCaptured = false;
		canvas.prepareExternalScreen(MinecraftClient.getInstance(), width, height, this);
		var page = getLinkedDocument();
		if (page == null) {
			MinecraftClient.getInstance().setScreen(new SkillsEditorScreen(document, saveHandler, false, categoryActions));
			return;
		}
		populatePage(page);
		bindPageEvents(page);
	}

	@Override
	public void resize(MinecraftClient client, int width, int height) {
		super.resize(client, width, height);
		canvas.prepareExternalScreen(client, width, height, this);
		var page = getLinkedDocument();
		if (page != null) {
			populatePage(page);
			bindPageEvents(page);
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
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		context.fill(0, 0, width, height, 0xff202428);
		context.draw();
		canvas.renderCanvas(context, mouseX, mouseY);
		canvas.flushRenderBuffers(context);
		super.render(context, mouseX, mouseY, delta);
		canvas.renderExternalPaletteIcons(context, mouseX, mouseY);
		if (!EditorOverlayNavigation.isRenderingBehind()) {
			canvas.renderExternalOverlays(context, mouseX, mouseY);
		}
		refreshLabels(getLinkedDocument());
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			close();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	private void populatePage(Document page) {
		var title = page.getElementById("editor-title");
		if (title != null) {
			title.setTextContent(canvas.getEditorTitle());
		}
		populateDefinitionRows(page);
		populateCategoryMenu(page);
		refreshLabels(page);
	}

	private void bindPageEvents(Document page) {
		if (boundDocument == page) {
			return;
		}
		boundDocument = page;
		lastStatus = null;
		lastZoom = null;
		lastTitle = null;
		lastConnectionMode = null;
		lastConnectionType = null;
		lastConnectionDirection = null;
		lastPreview = null;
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
			case "new-category" -> canvas.openCreateCategory();
			case "toggle-category-menu" -> toggleCategoryMenu(getLinkedDocument());
			case "select-category" -> {
				canvas.selectCategory(actionElement.getAttribute("data-category"));
				categoryMenuOpen = false;
				populateCategoryMenu(getLinkedDocument());
			}
			case "import-category" -> canvas.importSelectedCategory();
			case "connections" -> canvas.toggleConnectionMode();
			case "exclusive" -> canvas.toggleExclusiveConnection();
			case "direction" -> canvas.toggleBidirectional();
			case "preview" -> canvas.cyclePreviewState();
			case "theme-color" -> canvas.selectTheme(actionElement.getAttribute("data-theme"));
			case "save" -> canvas.saveFromExternalUi();
			case "help" -> canvas.openHelp();
			case "close" -> close();
			case "edit-definition" -> canvas.editDefinition(actionElement.getAttribute("data-definition"));
			default -> { }
		}
		refreshLabels(getLinkedDocument());
	}

	private void onMouseDown(Event event) {
		if (!(event instanceof MouseEvent mouse)) {
			return;
		}
		var x = mouse.clientX;
		var y = mouse.clientY;
		var actionElement = closestAttribute(event.target, "data-action");
		var action = actionElement == null ? "" : actionElement.getAttribute("data-action");
		var overCategoryMenu = insideCategoryMenu(x, y);
		if (categoryMenuOpen && !overCategoryMenu && !"toggle-category-menu".equals(action)) {
			setCategoryMenuOpen(false, getLinkedDocument());
		}
		if (actionElement != null) {
			if (mouse.button == GLFW.GLFW_MOUSE_BUTTON_1) {
				event.preventDefault();
				handleAction(actionElement);
			}
			return;
		}
		if (overCategoryMenu) {
			event.preventDefault();
			return;
		}
		// The footer status text spans the available area in some AUI builds and can
		// become the hit target over the preview button. Route that button by its box
		// as a fallback so clicks on the label are never swallowed by the status layer.
		if (mouse.button == GLFW.GLFW_MOUSE_BUTTON_1 && x >= 170 && x < 242
				&& y >= height - 25 && y < height - 5) {
			event.preventDefault();
			canvas.cyclePreviewState();
			refreshLabels(getLinkedDocument());
			return;
		}
		if (!insideEditorInput(x, y)) {
			return;
		}
		graphInputCaptured = canvas.mouseClicked(x, y, mouse.button);
	}

	private void onMouseMove(Event event) {
		if (!(event instanceof MouseEvent mouse) || !graphInputCaptured) {
			return;
		}
		canvas.mouseDragged(mouse.clientX, mouse.clientY, 0, mouse.movementX, mouse.movementY);
	}

	private void onMouseUp(Event event) {
		if (!(event instanceof MouseEvent mouse) || !graphInputCaptured) {
			return;
		}
		canvas.mouseReleased(mouse.clientX, mouse.clientY, mouse.button);
		graphInputCaptured = false;
		populatePage(getLinkedDocument());
	}

	private void onWheel(Event event) {
		if (!(event instanceof MouseEvent mouse)) {
			return;
		}
		if (insideCategoryMenu(mouse.clientX, mouse.clientY)) {
			return;
		}
		if (!insideEditorInput(mouse.clientX, mouse.clientY)) {
			return;
		}
		canvas.mouseScrolled(mouse.clientX, mouse.clientY, -Math.signum(mouse.deltaY));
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
		setStaticText(page, "save-editor", "保存并重载");
		setStaticText(page, "help-editor", "?");
		var helpButton = page.getElementById("help-editor");
		if (helpButton != null) helpButton.setAttribute("title", EditorLanguage.translate("编辑器操作说明"));
		setStaticText(page, "close-editor", "关闭");
		setStaticText(page, "library-title", "技能库");
		setStaticText(page, "library-help", "拖入画布放置 · …编辑");
		setStaticText(page, "library-empty", "创建技能后会显示在这里");
		setStaticText(page, "connection-mode", "连线模式");
		setStaticText(page, "connection-type", "普通");
		setStaticText(page, "connection-direction", "双向");
		setTextWhenChanged(page, "editor-title", canvas.getEditorTitle(), lastTitle);
		lastTitle = canvas.getEditorTitle();
		setTextWhenChanged(page, "status", canvas.getStatus(), lastStatus);
		lastStatus = canvas.getStatus();
		setTextWhenChanged(page, "zoom-label", canvas.getZoomLabel(), lastZoom);
		lastZoom = canvas.getZoomLabel();
		setTextWhenChanged(page, "connection-mode", canvas.getConnectionModeLabel(), lastConnectionMode);
		lastConnectionMode = canvas.getConnectionModeLabel();
		var connectionModeButton = page.getElementById("connection-mode");
		var connectionActive = canvas.isConnectionModeActive();
		if (connectionModeButton != null && !Boolean.valueOf(connectionActive).equals(lastConnectionActive)) {
			connectionModeButton.setInlineStyleProperty("background", connectionActive ? "var(--bedrock-green)" : "");
			connectionModeButton.setInlineStyleProperty("border-color", connectionActive ? "var(--bedrock-green-bright)" : "");
			lastConnectionActive = connectionActive;
		}
		setTextWhenChanged(page, "connection-type", canvas.getConnectionTypeLabel(), lastConnectionType);
		lastConnectionType = canvas.getConnectionTypeLabel();
		setTextWhenChanged(page, "connection-direction", canvas.getConnectionDirectionLabel(), lastConnectionDirection);
		lastConnectionDirection = canvas.getConnectionDirectionLabel();
		var preview = EditorLanguage.translate("预览: ") + canvas.getPreviewLabel();
		setTextWhenChanged(page, "preview-state", preview, lastPreview);
		lastPreview = preview;
	}

	private void applyTheme(Document page) {
		var theme = EditorTheme.current();
		if (page == lastThemedDocument && theme == lastAppliedTheme) {
			return;
		}
		for (var id : new String[]{"toolbar", "library", "editor-canvas", "footer"}) {
			var root = page.getElementById(id);
			if (root != null) {
				root.setInlineStyleProperty("--bedrock-green", theme.primaryCss());
				root.setInlineStyleProperty("--bedrock-green-bright", theme.brightCss());
				root.setInlineStyleProperty("--bedrock-green-hover", theme.hoverCss());
				root.setInlineStyleProperty("--bedrock-selected-bg", theme.selectedCss());
				root.setInlineStyleProperty("--bedrock-accent-light", theme.lightCss());
			}
		}
		lastThemedDocument = page;
		lastAppliedTheme = theme;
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
		if (element != null) {
			element.setTextContent(EditorLanguage.translate(text));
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
		return x >= 164 && y >= 34 && y < height - 32
				|| x >= 4 && x < 160 && y >= 58 && y < height - 32;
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
