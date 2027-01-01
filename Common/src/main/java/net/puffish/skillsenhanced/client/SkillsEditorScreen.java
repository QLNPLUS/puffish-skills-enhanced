package net.puffish.skillsenhanced.client;

import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.puffish.skillsenhanced.editor.EditorDocument;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;
import java.util.function.BooleanSupplier;
import java.lang.reflect.InvocationTargetException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** In-game node canvas for editing a Pufferfish's Skills category. */
public final class SkillsEditorScreen extends Screen implements EditorHistoryContext {
	private static final Identifier WIDGETS_TEXTURE = Identifier.of("minecraft", "textures/gui/advancements/widgets.png");
	private static final float DRAG_OVERLAY_Z = 800.0f;
	private static final int SIDEBAR_WIDTH = 164;
	private static final int SIDEBAR_LIST_TOP = 70;
	private static final int SIDEBAR_ROW_HEIGHT = 38;
	private static final int CONTEXT_MENU_WIDTH = 144;
	private static final int CONTEXT_MENU_ROW_HEIGHT = 20;
	private static final int CONTEXT_MENU_PADDING = 4;
	private static final int CONTEXT_MENU_HEIGHT = CONTEXT_MENU_PADDING * 2 + CONTEXT_MENU_ROW_HEIGHT * 3;
	private static final int CANVAS_TOP = 34;
	private static final int CANVAS_BOTTOM = 32;
	private static final long HIGHLIGHT_FADE_IN_NANOS = 140_000_000L;
	private static final long HIGHLIGHT_FADE_OUT_NANOS = 220_000_000L;
	private static final long HIGHLIGHT_HOLD_NANOS = 380_000_000L;
	private static final String[] PREVIEW_STATES = {"锁定", "可用", "可购买", "已解锁", "排斥"};
	/** Minecraft's advancement widget sheet: 26x26 frames, three columns, two state rows. */
	private static final int ADVANCEMENT_FRAME_SIZE = 26;
	private static final int ADVANCEMENT_SHEET_SIZE = 256;
	private static final int ICON_SIZE = 16;
	private static final int GUIDE_DEFAULT_SPACING = 32;
	private static final int GUIDE_MIN_SPACING = 4;
	private static final int GUIDE_MAX_SPACING = 256;
	private static final double GUIDE_DRAG_TOLERANCE = 4.0;
	private static final int GUIDE_LINE_COLOR = 0x30ffffff;
	private static final int GUIDE_LINE_ORIGIN_COLOR = 0x66ffffff;
	private static final int GUIDE_LINE_LIMIT = 4096;
	private static final int HIT_MASK_NODE_LIMIT = 120;
	private static final int HIT_MASK_BOUNDARY = 0x663dd17a;
	private static final int HIT_MASK_BOX = 0x66d14a3d;
	private static final int HIT_MASK_FILL = 0x333dd17a;

	private final EditorDocument document;
	private final Consumer<EditorDocument> saveHandler;
	private final Consumer<EditorDocument> saveOnlyHandler;
	private final Runnable reloadResourcesHandler;
	private final CategoryActions categoryActions;
	private final BooleanSupplier confirmInstanceDeletion;
	private final SkillConnectionRenderer connectionRenderer = new SkillConnectionRenderer();
	private static final NodeHitMaskCache hitMasks = new NodeHitMaskCache();

	public static void clearHitMasks() {
		hitMasks.clear();
	}
	private final boolean externalChrome;
	private Screen returnScreen;
	private String savedSnapshot;
	private double panX;
	private double panY;
	private double scale = 1.0;
	private String draggingSkill;
	private boolean skillDragHistoryActive;
	private boolean draggingSelectedGroup;
	private final Map<String, int[]> groupDragStartPositions = new LinkedHashMap<>();
	private double dragOffsetX;
	private double dragOffsetY;
	private String pendingShiftClickSkill;
	private double pendingShiftClickStartX;
	private double pendingShiftClickStartY;
	private boolean pendingShiftClickMoved;
	private boolean draggingCanvas;
	private boolean selectingSkills;
	private boolean selectionHistoryActive;
	private boolean selectionDragMoved;
	private boolean selectionAdditive;
	private final Set<String> selectionBaseSkills = new LinkedHashSet<>();
	private double selectionStartX;
	private double selectionStartY;
	private double selectionCurrentX;
	private double selectionCurrentY;
	private final Set<String> selectedSkills = new LinkedHashSet<>();
	private List<ClipboardSkill> copiedSkills = List.of();
	private List<EditorDocument.Connection> copiedConnections = List.of();
	private int pasteSequence;
	private double lastMouseX;
	private double lastMouseY;
	private double canvasPanStartX;
	private double canvasPanStartY;
	private double cursorMouseX;
	private double cursorMouseY;
	private boolean cursorOverCanvas;
	private double canvasViewportLeft = SIDEBAR_WIDTH;
	private double canvasViewportTop = CANVAS_TOP;
	private double canvasViewportRight;
	private double canvasViewportBottom;
	private double canvasRenderScaleX = 1.0;
	private double canvasRenderScaleY = 1.0;
	private long lastBackgroundClickNanos;
	private double lastBackgroundClickX;
	private double lastBackgroundClickY;
	private boolean connectionMode;
	private boolean exclusiveConnection;
	private boolean bidirectional = true;
	private int previewState = 1;
	private String firstConnectionSkill;
	private String status = "从左侧拖入技能；右键节点编辑属性";
	private String hoveredSkill;
	private int sidebarScroll;
	private String selectedPaletteDefinition;
	private ContextMenu contextMenu;
	private String draggingPaletteDefinition;
	private double paletteDragStartX;
	private double paletteDragStartY;
	private boolean paletteDragMoved;
	private String lastPaletteClickDefinition;
	private long lastPaletteClickNanos;
	private String highlightedDefinition;
	private long highlightStartedNanos;
	private long highlightUntilNanos;
	private List<String> availableCategories = List.of();
	private String selectedCategory;
	private boolean guideVerticalVisible;
	private boolean guideHorizontalVisible;
	private int guideSpacing = GUIDE_DEFAULT_SPACING;
	private double guideOffsetX;
	private double guideOffsetY;
	private boolean draggingGuides;
	private boolean guideDragAxisX;
	private boolean guideDragAxisY;

	public SkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler) {
		this(document, saveHandler, saveHandler, () -> { }, false, null, () -> false);
	}

	public SkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler, boolean externalChrome) {
		this(document, saveHandler, saveHandler, () -> { }, externalChrome, null, () -> false);
	}

	public SkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler, boolean externalChrome,
			CategoryActions categoryActions) {
		this(document, saveHandler, saveHandler, () -> { }, externalChrome, categoryActions, () -> false);
	}

	public SkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler, boolean externalChrome,
			CategoryActions categoryActions, BooleanSupplier confirmInstanceDeletion) {
		this(document, saveHandler, saveHandler, () -> { }, externalChrome, categoryActions, confirmInstanceDeletion);
	}

	public SkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler,
			Consumer<EditorDocument> saveOnlyHandler, Runnable reloadResourcesHandler, boolean externalChrome,
			CategoryActions categoryActions, BooleanSupplier confirmInstanceDeletion) {
		super(EditorLanguage.text("技能树编辑器"));
		this.document = document;
		this.saveHandler = saveHandler;
		this.saveOnlyHandler = saveOnlyHandler == null ? saveHandler : saveOnlyHandler;
		this.reloadResourcesHandler = reloadResourcesHandler == null ? () -> { } : reloadResourcesHandler;
		this.externalChrome = externalChrome;
		this.categoryActions = categoryActions;
		this.confirmInstanceDeletion = confirmInstanceDeletion == null ? () -> false : confirmInstanceDeletion;
		this.selectedSkills.addAll(document.getSelectedSkillIds());
		this.returnScreen = this;
		this.selectedCategory = qualifiedCategory(document.getNamespace(), document.getCategoryId());
		this.savedSnapshot = document.toJson();
	}

	@Override
	protected void init() {
		clearChildren();
		canvasViewportRight = Math.max(SIDEBAR_WIDTH + 1, width);
		canvasViewportBottom = Math.max(CANVAS_TOP + 1, height - CANVAS_BOTTOM);
		canvasRenderScaleX = 1.0;
		canvasRenderScaleY = 1.0;
		if (client != null) {
			EditorTheme.loadIfNeeded(client.runDirectory.toPath());
		}
		if (externalChrome) {
			return;
		}
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("新增技能"), button -> createSkill())
				.dimensions(8, 7, 68, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("分类设置"), button -> openScreen(new CategoryPropertiesScreen(document, this)))
				.dimensions(80, 7, 72, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("新建分类"), button -> requestBeforeLeaving(this::openCreateCategory))
				.dimensions(156, 7, 72, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text(categoryPickerLabel()), button -> openCategoryPicker())
				.dimensions(232, 7, 144, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("导入分类"), button -> requestBeforeLeaving(this::importSelectedCategory))
				.dimensions(380, 7, 68, 20).build());
		var footerButtonTop = height - CANVAS_BOTTOM + 7;
		addDrawableChild(new ConnectionModeButton(8, footerButtonTop, 58, 20, () -> connectionMode, () -> {
			toggleConnectionMode();
			init();
		}));
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text(exclusiveConnection ? "排斥" : "普通"), button -> {
			exclusiveConnection = !exclusiveConnection;
			status = exclusiveConnection ? "新连线类型：排斥" : "新连线类型：普通";
			init();
		}).dimensions(70, footerButtonTop, 46, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text(bidirectional ? "双向" : "单向"), button -> {
			bidirectional = !bidirectional;
			status = bidirectional ? "新连线方向：双向" : "新连线方向：单向";
			init();
		}).dimensions(120, footerButtonTop, 46, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("预览: " + PREVIEW_STATES[previewState]), button -> {
			previewState = (previewState + 1) % PREVIEW_STATES.length;
			button.setMessage(EditorLanguage.text("预览: " + PREVIEW_STATES[previewState]));
		}).dimensions(170, footerButtonTop, 100, 20).build());
		var themes = EditorTheme.ColorTheme.values();
		for (var i = 0; i < themes.length; i++) {
			var theme = themes[i];
			addDrawableChild(new ThemeColorButton(width - 78 + i * 12, height - 21, theme, () -> selectTheme(theme.id())));
		}
		var closeButtonX = width - 50;
		var saveAndReloadX = closeButtonX - 4 - 62;
		var saveOnlyX = saveAndReloadX - 4 - 40;
		var reloadResourcesX = saveOnlyX - 4 - 62;
		var helpButtonX = reloadResourcesX - 4 - 20;
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("*"), button -> openHelp())
				.dimensions(helpButtonX, 7, 20, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("资源包重载"), button -> reloadResourcesFromExternalUi())
				.dimensions(reloadResourcesX, 7, 62, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("保存"), button -> saveOnlyFromExternalUi())
				.dimensions(saveOnlyX, 7, 40, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("保存并重载"), button -> save())
				.dimensions(saveAndReloadX, 7, 62, 20).build());
		addDrawableChild(new DangerButton(closeButtonX, 7, 42, 20, this::close));
	}

	public void createSkill() {
		var id = "skill_" + (document.getDefinitionIds().size() + 1);
		document.beginUndoableEdit();
		try {
			var addedId = document.addDefinition(id, "新技能");
			selectedPaletteDefinition = addedId;
			status = "已创建技能定义 " + addedId + "；从左侧拖入画布可创建实例";
		} finally {
			document.endUndoableEdit();
		}
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public void prepareExternalScreen(MinecraftClient client, int width, int height, Screen returnScreen) {
		this.client = client;
		this.textRenderer = client.textRenderer;
		this.width = width;
		this.height = height;
		canvasViewportRight = Math.max(SIDEBAR_WIDTH + 1, width);
		canvasViewportBottom = Math.max(CANVAS_TOP + 1, height - CANVAS_BOTTOM);
		canvasRenderScaleX = 1.0;
		canvasRenderScaleY = 1.0;
		EditorTheme.loadIfNeeded(client.runDirectory.toPath());
		this.returnScreen = returnScreen == null ? this : returnScreen;
	}

	/** Keeps native graph drawing aligned to the actual AUI canvas bounds at editor zoom levels. */
	public void setExternalCanvasViewport(double left, double top, double right, double bottom,
			double renderScaleX, double renderScaleY) {
		if (!Double.isFinite(left) || !Double.isFinite(top) || !Double.isFinite(right) || !Double.isFinite(bottom)) {
			return;
	}
		canvasViewportLeft = Math.max(0.0, left);
		canvasViewportTop = Math.max(0.0, top);
		canvasViewportRight = Math.max(canvasViewportLeft + 1.0, right);
		canvasViewportBottom = Math.max(canvasViewportTop + 1.0, bottom);
		canvasRenderScaleX = Double.isFinite(renderScaleX) && renderScaleX > 0.0 ? renderScaleX : 1.0;
		canvasRenderScaleY = Double.isFinite(renderScaleY) && renderScaleY > 0.0 ? renderScaleY : 1.0;
	}

	public void selectTheme(String themeId) {
		if (client != null) {
			EditorTheme.select(themeId, client.runDirectory.toPath());
		}
	}

	public String getStatus() {
		return EditorLanguage.translate(status);
	}

	public EditorDocument getEditorDocument() {
		return document;
	}

	@Override public EditorDocument historyDocument() { return document; }
	@Override public SkillsEditorScreen historyCanvas() { return this; }
	@Override public Screen historyRootScreen() { return returnScreen == null ? this : returnScreen; }

	/** Applies one history step and repairs transient canvas state after restoration. */
	@Override
	public boolean applyHistoryCommand(EditorHistoryShortcuts.Command command) {
		endSkillDragHistory();
		var changed = switch (command) {
			case UNDO -> document.undo();
			case REDO -> document.redo();
			case NONE -> false;
		};
		if (command == EditorHistoryShortcuts.Command.NONE) {
			return false;
		}
		if (changed) {
			var skillIds = document.getSkillIdsSnapshot();
			selectedSkills.clear();
			selectedSkills.addAll(document.getSelectedSkillIds());
			selectedSkills.retainAll(skillIds);
			syncSelectionHistory();
			selectionBaseSkills.clear();
			selectingSkills = false;
			selectionDragMoved = false;
			draggingSelectedGroup = false;
			groupDragStartPositions.keySet().retainAll(skillIds);
			if (draggingSkill != null && !document.getSkills().has(draggingSkill)) draggingSkill = null;
			if (firstConnectionSkill != null && !document.getSkills().has(firstConnectionSkill)) firstConnectionSkill = null;
			if (selectedPaletteDefinition != null && !document.getDefinitions().has(selectedPaletteDefinition)) {
				selectedPaletteDefinition = null;
			}
			status = command == EditorHistoryShortcuts.Command.UNDO ? "已撤销" : "已重做";
		} else {
			status = command == EditorHistoryShortcuts.Command.UNDO ? "没有可撤销的操作" : "没有可重做的操作";
		}
		return changed;
	}

	public int getSelectedSkillCount() {
		return (int) selectedSkills.stream().filter(document.getSkills()::has).count();
	}

	public List<String> getSelectedSkillIdsSnapshot() {
		return selectedSkills.stream().filter(document.getSkills()::has).toList();
	}

	private void syncSelectionHistory() {
		document.setSelectedSkillIds(getSelectedSkillIdsSnapshot());
	}

	public void reconcileSelectionWithDocument() {
		var skillIds = document.getSkillIdsSnapshot();
		selectedSkills.retainAll(skillIds);
		selectionBaseSkills.retainAll(skillIds);
		groupDragStartPositions.keySet().retainAll(skillIds);
		syncSelectionHistory();
	}

	private void beginSelectionHistory() {
		if (!selectionHistoryActive) {
			document.beginUndoableEdit();
			selectionHistoryActive = true;
		}
	}

	private void endSelectionHistory() {
		if (selectionHistoryActive) {
			selectionHistoryActive = false;
			document.endUndoableEdit();
		}
	}

	public boolean applyDefinitionToSelectedSkills(String definitionId) {
		var targetDefinition = definitionId == null ? "" : definitionId.trim();
		if (targetDefinition.isEmpty() || !document.getDefinitions().has(targetDefinition)) {
			status = "技能定义不存在：" + targetDefinition;
			return false;
		}
		var selected = getSelectedSkillIdsSnapshot();
		if (selected.isEmpty()) {
			status = "请先选中一个或多个技能实例";
			return false;
		}
		document.beginUndoableEdit();
		try {
			for (var skillId : selected) {
				document.setSkillDefinition(skillId, targetDefinition);
			}
		} finally {
			document.endUndoableEdit();
		}
		status = "已将 " + selected.size() + " 个技能实例的定义更换为 " + targetDefinition + "；坐标和连线已保留";
		return true;
	}

	public void requestDeleteSkillInstance(String skillId, Screen confirmationReturnScreen) {
		endSkillDragHistory();
		if (!document.getSkills().has(skillId)) {
			status = "技能实例已不存在：" + skillId;
			return;
		}
		if (!confirmInstanceDeletion.getAsBoolean()) {
			deleteSkillInstance(skillId);
			if (client != null) client.setScreen(returnScreen);
			return;
		}
		var dialog = createExternalForm("deleteSkillConfirm",
				new Class<?>[]{SkillsEditorScreen.class, String.class, Screen.class},
				this, skillId, confirmationReturnScreen);
		if (dialog != null) {
			openScreen(dialog);
			return;
		}
		if (client == null) return;
		var confirmation = new ConfirmScreen(confirmed -> {
			client.setScreen(confirmed ? returnScreen : confirmationReturnScreen);
			if (confirmed) deleteSkillInstance(skillId);
		}, EditorLanguage.text("删除技能实例"),
				EditorLanguage.text("确认删除技能实例 " + skillId + " 及其相关连线？未被其他实例引用的定义也会一并移除。"),
				EditorLanguage.text("删除"), EditorLanguage.text("取消"));
		openScreen(confirmation);
	}

	public void deleteSkillInstance(String skillId) {
		endSkillDragHistory();
		if (!document.getSkills().has(skillId)) return;
		document.beginUndoableEdit();
		try {
			document.removeSkill(skillId);
			selectedSkills.remove(skillId);
			selectionBaseSkills.remove(skillId);
			groupDragStartPositions.remove(skillId);
			if (skillId.equals(firstConnectionSkill)) firstConnectionSkill = null;
			if (skillId.equals(hoveredSkill)) hoveredSkill = null;
			syncSelectionHistory();
		} finally {
			document.endUndoableEdit();
		}
		status = "已删除技能实例 " + skillId + " 及相关连线";
	}

	public void returnToEditor() {
		if (client != null) client.setScreen(returnScreen);
	}

	public void deleteSelectedSkills() {
		document.beginUndoableEdit();
		try {
			deleteSelectedSkillsInEdit();
		} finally {
			document.endUndoableEdit();
		}
	}

	private void deleteSelectedSkillsInEdit() {
		var selected = List.copyOf(selectedSkills);
		var deleted = 0;
		for (var skillId : selected) {
			if (document.getSkills().has(skillId)) {
				document.removeSkill(skillId);
				deleted++;
			}
		}
		selectedSkills.clear();
		selectionBaseSkills.clear();
		groupDragStartPositions.clear();
		draggingSkill = null;
		draggingSelectedGroup = false;
		selectingSkills = false;
		selectionDragMoved = false;
		syncSelectionHistory();
		if (deleted == 0) {
			status = "所选技能实例已不存在";
			return;
		}
		status = "已删除 " + deleted + " 个选中技能实例及相关连线";
	}

	private void confirmDeleteSelectedSkills() {
		endSkillDragHistory();
		var selectedCount = getSelectedSkillCount();
		if (selectedCount == 0) {
			status = "请先框选一个或多个技能实例，再按 Delete 删除";
			return;
		}
		if (!confirmInstanceDeletion.getAsBoolean()) {
			deleteSelectedSkills();
			return;
		}
		var dialog = createExternalForm("deleteSelectionConfirm",
				new Class<?>[]{SkillsEditorScreen.class, Screen.class}, this, returnScreen);
		if (dialog != null) {
			openScreen(dialog);
			return;
		}
		if (client == null) {
			return;
		}
		var message = "确认删除选中的 " + selectedCount + " 个技能实例及其连线？未被其他实例引用的定义也会一并移除。";
		var confirmation = new ConfirmScreen(confirmed -> {
			client.setScreen(returnScreen);
			if (confirmed) {
				deleteSelectedSkills();
			}
		}, EditorLanguage.text("删除技能实例"), EditorLanguage.text(message),
				EditorLanguage.text("删除"), EditorLanguage.text("取消"));
		openScreen(confirmation);
	}

	public boolean hasUnsavedChanges() {
		return !savedSnapshot.equals(document.toJson());
	}

	public boolean saveForContinue() {
		return requestSave(saveHandler, "保存请求已发送，等待服务端重载");
	}

	public boolean saveOnlyFromExternalUi() {
		return requestSave(saveOnlyHandler, "保存请求已发送，资源包尚未重载");
	}

	public void reloadResourcesFromExternalUi() {
		reloadResourcesHandler.run();
		status = "资源包重载请求已发送；未保存的编辑内容不会写入数据包";
	}

	private boolean requestSave(Consumer<EditorDocument> handler, String requestStatus) {
		if (document.isDraft()) {
			status = "这是临时草稿；请先导入分类或使用“新建分类”创建分类，再保存";
			return false;
		}
		var problems = document.validate();
		if (!problems.isEmpty()) {
			status = "无法保存：" + problems.get(0);
			return false;
		}
		handler.accept(document);
		savedSnapshot = document.toJson();
		status = requestStatus;
		return true;
	}

	public void discardUnsavedChanges() {
		endSkillDragHistory();
		document.restoreEditableData(EditorDocument.fromJson(savedSnapshot));
		document.clearUndoHistory();
		selectedSkills.clear();
		selectionBaseSkills.clear();
		groupDragStartPositions.clear();
		syncSelectionHistory();
		firstConnectionSkill = null;
		highlightedDefinition = null;
		selectingSkills = false;
		draggingSelectedGroup = false;
		status = "已丢弃未保存的更改";
	}

	public java.util.List<CanvasNodeOutline> getCanvasNodeOutlines() {
		var highlightAlpha = getDefinitionHighlightAlpha();
		if (selectedSkills.isEmpty() && highlightAlpha <= 0.0f && hoveredSkill == null && firstConnectionSkill == null) {
			return List.of();
		}
		var outlines = new java.util.ArrayList<CanvasNodeOutline>();
		for (var skillId : document.getSkillIdsSnapshot()) {
			var selected = selectedSkills.contains(skillId);
			var highlighted = highlightAlpha > 0.0f && highlightedDefinition != null
					&& highlightedDefinition.equals(document.getSkillDefinitionId(skillId));
			var hovered = skillId.equals(hoveredSkill);
			var connecting = skillId.equals(firstConnectionSkill);
			if (!selected && !highlighted && !hovered && !connecting) {
				continue;
			}
			var screen = toScreen(document.getSkillX(skillId), document.getSkillY(skillId));
			var halfSize = Math.round(13f * definitionSize(skillId) * (float) scale);
			if (selected || connecting) {
				halfSize += 3;
			}
			if (screen[0] + halfSize < canvasViewportLeft || screen[0] - halfSize > canvasViewportRight
					|| screen[1] + halfSize < canvasViewportTop || screen[1] - halfSize > canvasViewportBottom) {
				continue;
			}
			outlines.add(new CanvasNodeOutline(screen[0], screen[1], halfSize * 2 + 1,
					selected, highlighted, hovered, connecting));
		}
		return outlines;
	}

	public float getDefinitionHighlightAlpha() {
		if (highlightedDefinition == null) {
			return 0.0f;
		}
		var now = System.nanoTime();
		if (now >= highlightUntilNanos) {
			highlightedDefinition = null;
			return 0.0f;
		}
		var elapsed = now - highlightStartedNanos;
		var remaining = highlightUntilNanos - now;
		var fadeIn = Math.min(1.0, (double) elapsed / HIGHLIGHT_FADE_IN_NANOS);
		var fadeOut = Math.min(1.0, (double) remaining / HIGHLIGHT_FADE_OUT_NANOS);
		return (float) Math.max(0.0, Math.min(fadeIn, fadeOut));
	}

	public record CanvasNodeOutline(int centerX, int centerY, int size, boolean selected, boolean highlighted,
			boolean hovered, boolean connecting) { }

	private record CanvasSegment(float startX, float startY, float endX, float endY, boolean arrowVisible) { }

	public boolean isSelectionBoxVisible() {
		return selectingSkills && selectionDragMoved;
	}

	public double[] getSelectionBoxBounds() {
		return new double[]{Math.min(selectionStartX, selectionCurrentX), Math.min(selectionStartY, selectionCurrentY),
				Math.max(selectionStartX, selectionCurrentX), Math.max(selectionStartY, selectionCurrentY)};
	}

	public String getZoomLabel() {
		return String.format("%.0f%%", scale * 100);
	}

	public String getCursorPositionLabel() {
		if (!cursorOverCanvas) {
			return "";
		}
		var world = toWorld(cursorMouseX, cursorMouseY);
		return String.format(java.util.Locale.ROOT, "X %d, Y %d", Math.round(world[0]), Math.round(world[1]));
	}

	public void centerCanvasView() {
		panX = 0.0;
		panY = 0.0;
		scale = 1.0;
		status = "画布已居中并重置为 100%";
	}

	public boolean isGuideVerticalVisible() {
		return guideVerticalVisible;
	}

	public boolean isGuideHorizontalVisible() {
		return guideHorizontalVisible;
	}

	public boolean isGuideVisible() {
		return guideVerticalVisible || guideHorizontalVisible;
	}

	public int getGuideSpacing() {
		return guideSpacing;
	}

	public void toggleGuideVertical() {
		guideVerticalVisible = !guideVerticalVisible;
		status = guideStatusText();
	}

	public void toggleGuideHorizontal() {
		guideHorizontalVisible = !guideHorizontalVisible;
		status = guideStatusText();
	}

	/** Clamps and applies the guide pitch in canvas pixels; returns the value actually used. */
	public int setGuideSpacing(int spacing) {
		guideSpacing = Math.max(GUIDE_MIN_SPACING, Math.min(GUIDE_MAX_SPACING, spacing));
		if (!isGuideVisible()) {
			guideHorizontalVisible = true;
			guideVerticalVisible = true;
		}
		status = guideStatusText();
		return guideSpacing;
	}

	public void resetGuideOffset() {
		guideOffsetX = 0.0;
		guideOffsetY = 0.0;
		status = guideStatusText();
	}

	private String guideStatusText() {
		var mode = !isGuideVisible() ? "参考线已关闭"
				: guideVerticalVisible && guideHorizontalVisible ? "参考线：横竖"
				: guideVerticalVisible ? "参考线：仅竖向" : "参考线：仅横向";
		return mode + "，间距 " + guideSpacing + "px";
	}

	public String getConnectionModeLabel() {
		return EditorLanguage.translate("连线模式");
	}

	public boolean isConnectionModeActive() {
		return connectionMode;
	}

	public String getConnectionTypeLabel() {
		return EditorLanguage.translate(exclusiveConnection ? "排斥" : "普通");
	}

	public String getConnectionDirectionLabel() {
		return EditorLanguage.translate(bidirectional ? "双向" : "单向");
	}

	public String getPreviewLabel() {
		return EditorLanguage.translate(PREVIEW_STATES[previewState]);
	}

	public boolean isPaletteDefinitionSelected(String definitionId) {
		return definitionId.equals(selectedPaletteDefinition);
	}

	public java.util.List<String> getVisibleDefinitionIds() {
		var ids = document.getDefinitionIds();
		var visibleRows = Math.max(0, (height - CANVAS_BOTTOM - 8 - SIDEBAR_LIST_TOP) / SIDEBAR_ROW_HEIGHT);
		var maxScroll = Math.max(0, ids.size() - visibleRows);
		sidebarScroll = Math.max(0, Math.min(sidebarScroll, maxScroll));
		var end = Math.min(ids.size(), sidebarScroll + visibleRows);
		return ids.subList(Math.min(sidebarScroll, end), end);
	}

	public String getEditorTitle() {
		if (document.isDraft()) {
			return EditorLanguage.translate("技能树编辑器 · 新建分类草稿");
		}
		return EditorLanguage.translate(document.getTitle()) + "  [" + document.getNamespace() + ":" + document.getCategoryId() + "]";
	}

	public List<String> getAvailableCategories() {
		return availableCategories;
	}

	public String getSelectedCategory() {
		return selectedCategory;
	}

	public void setAvailableCategories(List<String> categories) {
		availableCategories = List.copyOf(categories);
		if (!availableCategories.contains(selectedCategory)) {
			var current = qualifiedCategory(document.getNamespace(), document.getCategoryId());
			selectedCategory = availableCategories.contains(current) ? current : availableCategories.stream().findFirst().orElse(null);
		}
		if (!externalChrome && client != null && client.currentScreen == this) {
			init();
		}
	}

	public void selectCategory(String category) {
		if (availableCategories.contains(category)) {
			selectedCategory = category;
		}
	}

	public void requestCategories() {
		if (categoryActions != null) {
			categoryActions.requestCategories();
		}
	}

	public void openCreateCategory() {
		if (categoryActions == null) {
			status = "分类管理需要连接到服务端";
			return;
		}
		var screen = createExternalForm("categoryCreate",
				new Class<?>[]{EditorDocument.class, SkillsEditorScreen.class, Screen.class, CategoryActions.class},
				document, this, returnScreen, categoryActions);
		openScreen(screen == null ? new CategoryCreateScreen(document, returnScreen, categoryActions) : screen);
	}

	public void openHelp() {
		var screen = createExternalForm("help", new Class<?>[]{SkillsEditorScreen.class, Screen.class}, this, returnScreen);
		openScreen(screen == null ? new EditorHelpScreen(returnScreen) : screen);
	}

	public void openCategoryPicker() {
		if (availableCategories.isEmpty()) {
			requestCategories();
			status = "正在读取可用分类…";
			return;
		}
		openScreen(new CategoryPickerScreen(returnScreen, availableCategories, selectedCategory, this::selectCategory));
	}

	public void importSelectedCategory() {
		if (categoryActions == null) {
			status = "分类管理需要连接到服务端";
			return;
		}
		if (selectedCategory == null || selectedCategory.isBlank()) {
			requestCategories();
			status = "请先选择要导入的分类";
			return;
		}
		var separator = selectedCategory.indexOf(':');
		if (separator <= 0 || separator == selectedCategory.length() - 1) {
			status = "分类标识格式无效：" + selectedCategory;
			return;
		}
		categoryActions.importCategory(selectedCategory.substring(0, separator),
				selectedCategory.substring(separator + 1));
		status = "正在导入 " + selectedCategory + "…";
	}

	public void requestBeforeLeaving(Runnable continueAction) {
		endSkillDragHistory();
		if (!hasUnsavedChanges()) {
			continueAction.run();
			return;
		}
		openScreen(new EditorUnsavedChangesScreen(this, this, continueAction));
	}

	public void deleteCurrentCategory() {
		if (categoryActions == null || document.isDraft()) {
			status = "当前分类无法从服务端数据包中删除";
			return;
		}
		var namespace = document.getNamespace();
		var categoryId = document.getCategoryId();
		categoryActions.deleteCategory(namespace, categoryId);
		status = "正在删除分类并重载数据包：" + namespace + ":" + categoryId;
	}

	@Override
	public void close() {
		requestBeforeLeaving(this::closeImmediately);
	}

	private void closeImmediately() {
		if (client != null) {
			client.setScreen(null);
		}
	}

	private String categoryPickerLabel() {
		return selectedCategory == null ? EditorLanguage.translate("选择分类 ▾") : selectedCategory + " ▾";
	}

	private static String qualifiedCategory(String namespace, String categoryId) {
		return namespace + ":" + categoryId;
	}

	private static final class ConnectionModeButton extends ButtonWidget {
		private final BooleanSupplier active;

		private ConnectionModeButton(int x, int y, int width, int height, BooleanSupplier active, Runnable onPress) {
			super(x, y, width, height, EditorLanguage.text("连线模式"), button -> onPress.run(), DEFAULT_NARRATION_SUPPLIER);
			this.active = active;
		}

		@Override
		protected void renderButton(DrawContext context, int mouseX, int mouseY, float delta) {
			var enabled = active.getAsBoolean();
			var hovered = isHovered();
			var x = getX();
			var y = getY();
			var buttonColor = enabled
					? (hovered ? EditorTheme.current().hoverArgb() : EditorTheme.current().primaryArgb())
					: (hovered ? 0xff4b5559 : 0xff3a4145);
			var borderColor = enabled ? EditorTheme.current().brightArgb() : 0xff687176;
			context.fill(x, y, x + width, y + height, buttonColor);
			context.fill(x, y, x + width, y + 1, borderColor);
			context.fill(x, y, x + 1, y + height, borderColor);
			context.fill(x + width - 1, y, x + width, y + height, borderColor);
			context.fill(x, y + height - 1, x + width, y + height, 0xff151719);
			context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, getMessage(),
					x + width / 2, y + (height - 8) / 2, 0xffffffff);
		}
	}

	private static final class DangerButton extends ButtonWidget {
		private DangerButton(int x, int y, int width, int height, Runnable onPress) {
			super(x, y, width, height, EditorLanguage.text("关闭"), button -> onPress.run(), DEFAULT_NARRATION_SUPPLIER);
		}

		@Override
		protected void renderButton(DrawContext context, int mouseX, int mouseY, float delta) {
			var hovered = isHovered();
			var x = getX();
			var y = getY();
			var fill = hovered ? 0xff754039 : 0xff623632;
			var border = hovered ? 0xffe1766e : 0xffc65f58;
			context.fill(x, y, x + width, y + height, fill);
			context.fill(x, y, x + width, y + 1, border);
			context.fill(x, y, x + 1, y + height, border);
			context.fill(x + width - 1, y, x + width, y + height, border);
			context.fill(x, y + height - 1, x + width, y + height, 0xff171a1c);
			context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, getMessage(),
					x + width / 2, y + (height - 8) / 2, 0xffffffff);
		}
	}

	private static final class ThemeColorButton extends ButtonWidget {
		private final EditorTheme.ColorTheme theme;

		private ThemeColorButton(int x, int y, EditorTheme.ColorTheme theme, Runnable onPress) {
			super(x, y, 10, 10, EditorLanguage.text("主题颜色：" + theme.label()), button -> onPress.run(), DEFAULT_NARRATION_SUPPLIER);
			this.theme = theme;
			setTooltip(Tooltip.of(EditorLanguage.text("主题颜色：" + theme.label())));
		}

		@Override
		protected void renderButton(DrawContext context, int mouseX, int mouseY, float delta) {
			var active = EditorTheme.current() == theme;
			var border = active || isHovered() ? EditorTheme.current().brightArgb() : 0xff687176;
			var buttonX = getX();
			var buttonY = getY();
			context.fill(buttonX, buttonY, buttonX + width, buttonY + height, border);
			context.fill(buttonX + 2, buttonY + 2, buttonX + width - 2, buttonY + height - 2, theme.primaryArgb());
		}
	}

	public void toggleConnectionMode() {
		endSkillDragHistory();
		connectionMode = !connectionMode;
		firstConnectionSkill = null;
		document.beginUndoableEdit();
		try {
			selectedSkills.clear();
			selectionBaseSkills.clear();
			selectingSkills = false;
			selectionDragMoved = false;
			draggingSelectedGroup = false;
			groupDragStartPositions.clear();
			syncSelectionHistory();
		} finally {
			document.endUndoableEdit();
		}
		status = connectionMode ? "依次点击两个技能创建连线；右键连线可删除" : "连线模式已关闭";
	}

	public void toggleExclusiveConnection() {
		exclusiveConnection = !exclusiveConnection;
		status = exclusiveConnection ? "新连线类型：排斥" : "新连线类型：普通";
	}

	public void toggleBidirectional() {
		bidirectional = !bidirectional;
		status = bidirectional ? "新连线方向：双向" : "新连线方向：单向";
	}

	public void cyclePreviewState() {
		previewState = (previewState + 1) % PREVIEW_STATES.length;
	}

	public void openCategoryProperties() {
		var screen = createExternalForm("category",
				new Class<?>[]{EditorDocument.class, SkillsEditorScreen.class, Screen.class}, document, this, returnScreen);
		openScreen(screen == null ? new CategoryPropertiesScreen(document, this, returnScreen) : screen);
	}

	public void editDefinition(String definitionId) {
		if (document.getDefinitions().has(definitionId)) {
			selectedPaletteDefinition = definitionId;
			var screen = createExternalForm("definition",
					new Class<?>[]{EditorDocument.class, String.class, SkillsEditorScreen.class, Screen.class},
					document, definitionId, this, returnScreen);
			openScreen(screen == null
					? SkillPropertiesScreen.forDefinition(document, definitionId, this, returnScreen) : screen);
		}
	}

	private void openSkillProperties(String skillId) {
		var screen = createExternalForm("skill",
				new Class<?>[]{EditorDocument.class, String.class, SkillsEditorScreen.class, Screen.class},
				document, skillId, this, returnScreen);
		openScreen(screen == null ? new SkillPropertiesScreen(document, skillId, this, returnScreen) : screen);
	}

	private Screen createExternalForm(String method, Class<?>[] parameterTypes, Object... arguments) {
		if (!externalChrome) {
			return null;
		}
		try {
			var factory = Class.forName("net.puffish.skillsenhanced.client.AuiEditorScreenFactory", true,
					SkillsEditorScreen.class.getClassLoader());
			return (Screen) factory.getMethod(method, parameterTypes).invoke(null, arguments);
		} catch (ReflectiveOperationException | LinkageError exception) {
			var cause = exception instanceof InvocationTargetException invocation && invocation.getCause() != null
					? invocation.getCause() : exception;
			status = "AUI 表单无法打开，已回退到原界面：" + cause.getMessage();
			return null;
		}
	}

	private void openScreen(Screen screen) {
		endSkillDragHistory();
		if (client != null) {
			EditorOverlayNavigation.open(client, returnScreen, screen);
		}
	}

	private int snap(double coordinate) {
		return (int) Math.round(coordinate / 16.0) * 16;
	}

	private void save() {
		saveForContinue();
	}

	public void saveFromExternalUi() {
		save();
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		var frameStarted = EditorRenderDiagnostics.start(EditorRenderDiagnostics.FRAME);
		renderBackground(context);
		renderCanvas(context, mouseX, mouseY);
		drawSkillSidebar(context, mouseX, mouseY);

		context.fill(0, 0, width, CANVAS_TOP, 0xff242832);
		context.drawTextWithShadow(textRenderer, EditorLanguage.text(getEditorTitle()), 462, 12, 0xffeeeeee);
		context.fill(0, height - CANVAS_BOTTOM, width, height, 0xff242832);
		var footerStatusCenter = (280 + width - 110) / 2;
		context.drawCenteredTextWithShadow(textRenderer, EditorLanguage.text(status), footerStatusCenter, height - 21, 0xffeeeeee);
		var cursorLabel = getCursorPositionLabel();
		if (!cursorLabel.isEmpty()) {
			context.drawTextWithShadow(textRenderer, EditorLanguage.text(cursorLabel), width - 214, height - 21, 0xffbbbbbb);
		}
		context.drawTextWithShadow(textRenderer, EditorLanguage.text(getZoomLabel()), width - 102, height - 21, 0xffbbbbbb);
		super.render(context, mouseX, mouseY, delta);
		if (!EditorOverlayNavigation.isRenderingBehind()) {
			renderExternalOverlays(context, mouseX, mouseY);
		}
		EditorRenderDiagnostics.record(EditorRenderDiagnostics.FRAME, frameStarted);
		if (!EditorOverlayNavigation.isRenderingBehind()) {
			EditorRenderDiagnostics.renderOverlay(context, textRenderer, 8, CANVAS_TOP + 4, width);
		}
	}

	public void renderCanvas(DrawContext context, int mouseX, int mouseY) {
		var canvasStarted = EditorRenderDiagnostics.start(EditorRenderDiagnostics.CANVAS);
		cursorMouseX = mouseX;
		cursorMouseY = mouseY;
		cursorOverCanvas = inCanvas(mouseX, mouseY);
		var clipLeft = (int) Math.floor(canvasViewportLeft);
		var clipTop = (int) Math.floor(canvasViewportTop);
		var clipRight = (int) Math.ceil(canvasViewportRight);
		var clipBottom = (int) Math.ceil(canvasViewportBottom);
		context.enableScissor((int) Math.floor(canvasViewportLeft * canvasRenderScaleX),
				(int) Math.floor(canvasViewportTop * canvasRenderScaleY),
				(int) Math.ceil(canvasViewportRight * canvasRenderScaleX),
				(int) Math.ceil(canvasViewportBottom * canvasRenderScaleY));
		try {
			context.fill(clipLeft, clipTop, clipRight, clipBottom, 0xff000000);
			var matrices = context.getMatrices();
			matrices.push();
			try {
				matrices.translate(canvasCenterX() + panX, canvasCenterY() + panY, 0.0);
				matrices.scale((float) scale, (float) scale, 1.0f);
				var backgroundStarted = EditorRenderDiagnostics.start(EditorRenderDiagnostics.BACKGROUND);
				drawBackground(context);
				EditorRenderDiagnostics.record(EditorRenderDiagnostics.BACKGROUND, backgroundStarted);
				drawConnections(context);
				drawSkills(context, mouseX, mouseY);
			} finally {
				matrices.pop();
			}
			drawGuides(context, clipLeft, clipTop, clipRight, clipBottom);
			if (SkillHitBoxSettings.editorOverlayEnabled()) {
				// Screen space, still inside the canvas scissor: the overlay must stay crisp at any zoom.
				drawHitMaskOverlay(context);
			}
		} finally {
			context.disableScissor();
			EditorRenderDiagnostics.record(EditorRenderDiagnostics.CANVAS, canvasStarted);
		}
	}

	public void renderExternalPaletteIcons(DrawContext context, int mouseX, int mouseY) {
		var paletteStarted = EditorRenderDiagnostics.start(EditorRenderDiagnostics.PALETTE);
		var definitionIds = document.getDefinitionIds();
		var bottom = Math.max(CANVAS_TOP, height - CANVAS_BOTTOM);
		var visibleRows = Math.max(0, (bottom - 8 - SIDEBAR_LIST_TOP) / SIDEBAR_ROW_HEIGHT);
		var maxScroll = Math.max(0, definitionIds.size() - visibleRows);
		sidebarScroll = Math.max(0, Math.min(sidebarScroll, maxScroll));
		flushRenderBuffers(context);
		context.fill(0, CANVAS_TOP, SIDEBAR_WIDTH, bottom, 0xff171b1e);
		context.fill(SIDEBAR_WIDTH - 1, CANVAS_TOP, SIDEBAR_WIDTH, bottom, 0xff555e63);
		for (int row = 0; row < visibleRows; row++) {
			var index = sidebarScroll + row;
			if (index >= definitionIds.size()) {
				break;
			}
			var definitionId = definitionIds.get(index);
			var rowY = SIDEBAR_LIST_TOP + row * SIDEBAR_ROW_HEIGHT;
			var selected = definitionId.equals(selectedPaletteDefinition);
			var hovered = mouseX >= 5 && mouseX < SIDEBAR_WIDTH - 5
					&& mouseY >= rowY && mouseY < rowY + SIDEBAR_ROW_HEIGHT - 2;
			var fill = selected ? EditorTheme.current().selectedArgb(0xff)
					: hovered ? 0xff323a3e : 0xff252a2e;
			var border = selected ? EditorTheme.current().brightArgb() : 0xff343b3f;
			context.fill(5, rowY, SIDEBAR_WIDTH - 5, rowY + SIDEBAR_ROW_HEIGHT - 2, fill);
			context.fill(5, rowY, SIDEBAR_WIDTH - 5, rowY + 1, border);
			context.fill(5, rowY, 6, rowY + SIDEBAR_ROW_HEIGHT - 2, border);
			context.fill(SIDEBAR_WIDTH - 6, rowY, SIDEBAR_WIDTH - 5, rowY + SIDEBAR_ROW_HEIGHT - 2, border);
			context.fill(5, rowY + SIDEBAR_ROW_HEIGHT - 3, SIDEBAR_WIDTH - 5,
					rowY + SIDEBAR_ROW_HEIGHT - 2, 0xff111416);
		}
		var matrices = context.getMatrices();
		matrices.push();
		for (int row = 0; row < visibleRows; row++) {
			var index = sidebarScroll + row;
			if (index >= definitionIds.size()) {
				break;
			}
			var definitionId = definitionIds.get(index);
			var rowY = SIDEBAR_LIST_TOP + row * SIDEBAR_ROW_HEIGHT;
			drawScaledDefinitionFrame(context, definitionId, 24, rowY + 18, 0.72f);
		}
		context.draw();
		matrices.pop();
		for (int row = 0; row < visibleRows; row++) {
			var index = sidebarScroll + row;
			if (index >= definitionIds.size()) {
				break;
			}
			var definitionId = definitionIds.get(index);
			var rowY = SIDEBAR_LIST_TOP + row * SIDEBAR_ROW_HEIGHT;
			drawScaledDefinitionIcon(context, definitionId, 24, rowY + 18, 0.72f);
		}
		flushRenderBuffers(context);
		EditorRenderDiagnostics.setCounter("palette_visible",
				Math.min(visibleRows, Math.max(0, definitionIds.size() - sidebarScroll)));
		EditorRenderDiagnostics.record(EditorRenderDiagnostics.PALETTE, paletteStarted);
	}

	public void renderExternalOverlays(DrawContext context, int mouseX, int mouseY) {
		if (contextMenu == null && draggingPaletteDefinition == null && hoveredSkill == null) {
			return;
		}
		flushRenderBuffers(context);
		var matrices = context.getMatrices();
		matrices.push();
		matrices.translate(0.0, 0.0, DRAG_OVERLAY_Z);
		if (contextMenu != null) {
			drawContextMenu(context, mouseX, mouseY);
		} else if (draggingPaletteDefinition != null) {
			drawPaletteDrag(context, mouseX, mouseY);
		} else if (hoveredSkill != null) {
			var title = document.getSkillTitle(hoveredSkill);
			var description = document.getDefinitionString(hoveredSkill, "description", "");
			var lines = new java.util.ArrayList<Text>();
			lines.add(EditorLanguage.text(title));
			if (!description.isBlank()) {
				for (var descriptionLine : description.split("\\R", -1)) {
					lines.add(EditorLanguage.text(descriptionLine).formatted(net.minecraft.util.Formatting.GRAY));
				}
			}
			if (client != null && client.options.advancedItemTooltips) {
				lines.add(EditorLanguage.text(hoveredSkill).formatted(net.minecraft.util.Formatting.DARK_GRAY));
			}
			// AUI renders the canvas under a local zoom transform. Draw the tooltip in
			// the unscaled screen coordinate space so Minecraft clamps it against the
			// actual viewport instead of flipping it too early near the canvas bottom.
			var scaleX = Math.max(0.0001, canvasRenderScaleX);
			var scaleY = Math.max(0.0001, canvasRenderScaleY);
			matrices.push();
			matrices.scale((float) (1.0 / scaleX), (float) (1.0 / scaleY), 1.0f);
			context.drawTooltip(textRenderer, lines,
					(int) Math.round(mouseX * scaleX), (int) Math.round(mouseY * scaleY));
			matrices.pop();
		}
		flushRenderBuffers(context);
		matrices.pop();
	}

	public void flushRenderBuffers(DrawContext context) {
		context.draw();
		if (client != null) {
			client.getBufferBuilders().getEntityVertexConsumers().draw();
		}
	}

	private double canvasCenterY() {
		return (canvasViewportTop + canvasViewportBottom) / 2.0;
	}

	private double canvasCenterX() {
		return (canvasViewportLeft + canvasViewportRight) / 2.0;
	}

	private int canvasWidth() {
		return Math.max(1, (int) Math.ceil(canvasViewportRight - canvasViewportLeft));
	}

	private int canvasHeight() {
		return Math.max(1, (int) Math.ceil(canvasViewportBottom - canvasViewportTop));
	}

	private void drawSkillSidebar(DrawContext context, int mouseX, int mouseY) {
		var bottom = Math.max(CANVAS_TOP, height - CANVAS_BOTTOM);
		context.fill(0, CANVAS_TOP, SIDEBAR_WIDTH, bottom, 0xff171b22);
		context.fill(SIDEBAR_WIDTH - 1, CANVAS_TOP, SIDEBAR_WIDTH, bottom, EditorTheme.current().brightArgb());
		context.fill(8, 39, 10, 51, EditorTheme.current().brightArgb());
		context.drawTextWithShadow(textRenderer, EditorLanguage.text("技能库"), 10, 40, 0xffffffff);
		context.drawText(textRenderer, EditorLanguage.translate("拖入画布放置 · …编辑"), 10, 49, 0xffaeb7c2, false);
		var definitionIds = document.getDefinitionIds();
		var countLeft = SIDEBAR_WIDTH - 28;
		var countTop = CANVAS_TOP + 5;
		context.fill(countLeft, countTop, countLeft + 18, countTop + 16, EditorTheme.current().brightArgb());
		context.fill(countLeft + 1, countTop + 1, countLeft + 17, countTop + 15, EditorTheme.current().selectedArgb(0xff));
		context.drawCenteredTextWithShadow(textRenderer, EditorLanguage.text(Integer.toString(definitionIds.size())),
				countLeft + 9, countTop + 4, EditorTheme.current().lightArgb());
		var listBottom = bottom - 8;
		var visibleRows = Math.max(0, (listBottom - SIDEBAR_LIST_TOP) / SIDEBAR_ROW_HEIGHT);
		var maxScroll = Math.max(0, definitionIds.size() - visibleRows);
		sidebarScroll = Math.max(0, Math.min(sidebarScroll, maxScroll));
		if (definitionIds.isEmpty()) {
			context.drawTextWithShadow(textRenderer, EditorLanguage.text("创建技能后会显示在这里"), 10, SIDEBAR_LIST_TOP + 4, 0xffaeb7c2);
			return;
		}
		for (int row = 0; row < visibleRows; row++) {
			var index = sidebarScroll + row;
			if (index >= definitionIds.size()) {
				break;
			}
			var definitionId = definitionIds.get(index);
			var rowY = SIDEBAR_LIST_TOP + row * SIDEBAR_ROW_HEIGHT;
			var hovered = mouseX >= 4 && mouseX < SIDEBAR_WIDTH - 4 && mouseY >= rowY && mouseY < rowY + SIDEBAR_ROW_HEIGHT;
			var selected = definitionId.equals(selectedPaletteDefinition);
			var fill = selected ? EditorTheme.current().selectedArgb(0xff) : hovered ? 0xff303943 : 0xff252b34;
			context.fill(5, rowY, SIDEBAR_WIDTH - 5, rowY + 36, fill);
			if (selected) {
				var accent = EditorTheme.current().brightArgb();
				context.fill(5, rowY, SIDEBAR_WIDTH - 5, rowY + 1, accent);
				context.fill(5, rowY + 35, SIDEBAR_WIDTH - 5, rowY + 36, accent);
				context.fill(5, rowY, 6, rowY + 36, accent);
				context.fill(SIDEBAR_WIDTH - 6, rowY, SIDEBAR_WIDTH - 5, rowY + 36, accent);
			}
			drawScaledDefinitionFrame(context, definitionId, 24, rowY + 18, 0.72f);
			drawScaledDefinitionIcon(context, definitionId, 24, rowY + 18, 0.72f);
			var title = textRenderer.trimToWidth(document.getSkillTitle(definitionId), SIDEBAR_WIDTH - 66);
			context.drawTextWithShadow(textRenderer, EditorLanguage.text(title), 41, rowY + 6, 0xffeeeeee);
			var idText = textRenderer.trimToWidth(definitionId, SIDEBAR_WIDTH - 66);
			context.drawText(textRenderer, idText, 41, rowY + 20, 0xffaeb7c2, false);
			var uses = document.getDefinitionUseCount(definitionId);
			context.drawText(textRenderer, Integer.toString(uses), SIDEBAR_WIDTH - 48, rowY + 20, 0xff9ea8b2, false);
			context.fill(SIDEBAR_WIDTH - 32, rowY + 9, SIDEBAR_WIDTH - 10, rowY + 31,
					hovered ? EditorTheme.current().primaryArgb() : 0xff3d4148);
			context.drawCenteredTextWithShadow(textRenderer, EditorLanguage.text("…"), SIDEBAR_WIDTH - 21, rowY + 15, 0xffffffff);
		}
	}

	private int paletteRowAt(double mouseY) {
		if (mouseY < SIDEBAR_LIST_TOP || mouseY >= height - CANVAS_BOTTOM) {
			return -1;
		}
		var visibleRow = (int) (mouseY - SIDEBAR_LIST_TOP) / SIDEBAR_ROW_HEIGHT;
		var visibleRows = Math.max(0, (height - CANVAS_BOTTOM - 8 - SIDEBAR_LIST_TOP) / SIDEBAR_ROW_HEIGHT);
		if (visibleRow >= visibleRows) {
			return -1;
		}
		var index = sidebarScroll + visibleRow;
		return index >= 0 && index < document.getDefinitionIds().size() ? index : -1;
	}

	private void editPaletteDefinition(String definitionId) {
		selectedPaletteDefinition = definitionId;
		openScreen(SkillPropertiesScreen.forDefinition(document, definitionId, this, returnScreen));
	}

	public void onSkillRenamed(String oldId, String newId) {
		if (oldId.equals(firstConnectionSkill)) {
			firstConnectionSkill = newId;
		}
		if (oldId.equals(hoveredSkill)) {
			hoveredSkill = newId;
		}
		if (selectedSkills.remove(oldId)) selectedSkills.add(newId);
		if (selectionBaseSkills.remove(oldId)) selectionBaseSkills.add(newId);
		var dragPosition = groupDragStartPositions.remove(oldId);
		if (dragPosition != null) groupDragStartPositions.put(newId, dragPosition);
		syncSelectionHistory();
	}

	public void onDefinitionRenamed(String oldId, String newId) {
		if (oldId.equals(selectedPaletteDefinition)) {
			selectedPaletteDefinition = newId;
		}
		if (oldId.equals(draggingPaletteDefinition)) {
			draggingPaletteDefinition = newId;
		}
	}

	private void drawPaletteDrag(DrawContext context, int mouseX, int mouseY) {
		var left = mouseX + 10;
		var top = mouseY + 10;
		context.fill(left + 2, top + 3, left + 154, top + 42, 0x99000000);
		context.fill(left, top, left + 152, top + 40, EditorTheme.current().brightArgb());
		context.fill(left + 1, top + 1, left + 151, top + 39, EditorTheme.current().selectedArgb(0xe6));
		context.fill(left + 2, top + 2, left + 4, top + 38, EditorTheme.current().lightArgb());
		drawScaledDefinitionFrame(context, draggingPaletteDefinition, left + 24, top + 20, 0.72f);
		drawScaledDefinitionIcon(context, draggingPaletteDefinition, left + 24, top + 20, 0.72f);
		context.drawTextWithShadow(textRenderer,
				EditorLanguage.text(textRenderer.trimToWidth(document.getSkillTitle(draggingPaletteDefinition), 102)),
				left + 42, top + 8, 0xffffffff);
		context.drawText(textRenderer,
				textRenderer.trimToWidth(draggingPaletteDefinition, 102), left + 42, top + 22, 0xffb8c2cc, false);
	}

	private CanvasSegment clipConnection(int x1, int y1, int x2, int y2) {
		var centerX = canvasCenterX() + panX;
		var centerY = canvasCenterY() + panY;
		var screenX1 = centerX + x1 * scale;
		var screenY1 = centerY + y1 * scale;
		var screenX2 = centerX + x2 * scale;
		var screenY2 = centerY + y2 * scale;
		var dx = screenX2 - screenX1;
		var dy = screenY2 - screenY1;
		var padding = Math.max(2.0, 10.0 * scale);
		var left = canvasViewportLeft - padding;
		var right = canvasViewportRight + padding;
		var top = canvasViewportTop - padding;
		var bottom = canvasViewportBottom + padding;
		var start = 0.0;
		var end = 1.0;

		if (Math.abs(dx) < 0.000001) {
			if (screenX1 < left || screenX1 > right) return null;
		} else {
			var first = (left - screenX1) / dx;
			var second = (right - screenX1) / dx;
			start = Math.max(start, Math.min(first, second));
			end = Math.min(end, Math.max(first, second));
			if (start > end) return null;
		}
		if (Math.abs(dy) < 0.000001) {
			if (screenY1 < top || screenY1 > bottom) return null;
		} else {
			var first = (top - screenY1) / dy;
			var second = (bottom - screenY1) / dy;
			start = Math.max(start, Math.min(first, second));
			end = Math.min(end, Math.max(first, second));
			if (start > end) return null;
		}

		var clippedStartX = screenX1 + dx * start;
		var clippedStartY = screenY1 + dy * start;
		var clippedEndX = screenX1 + dx * end;
		var clippedEndY = screenY1 + dy * end;
		var arrowCenterX = (screenX1 + screenX2) / 2.0;
		var arrowCenterY = (screenY1 + screenY2) / 2.0;
		var arrowVisible = arrowCenterX >= left && arrowCenterX <= right
				&& arrowCenterY >= top && arrowCenterY <= bottom;
		return new CanvasSegment((float) ((clippedStartX - centerX) / scale),
				(float) ((clippedStartY - centerY) / scale), (float) ((clippedEndX - centerX) / scale),
				(float) ((clippedEndY - centerY) / scale), arrowVisible);
	}

	private boolean inCanvas(double mouseX, double mouseY) {
		return mouseX >= canvasViewportLeft && mouseY >= canvasViewportTop
				&& mouseX < canvasViewportRight && mouseY < canvasViewportBottom;
	}

	private void drawBackground(DrawContext context) {
		if (client == null) {
			return;
		}
		var textureId = identifier(document.getCategoryBackgroundTexture("minecraft:textures/gui/advancements/backgrounds/stone.png"));
		if (textureId == null) {
			return;
		}
		var custom = document.isCustomBackground();
		var textureWidth = Math.max(1, document.getCategoryBackgroundWidth());
		var textureHeight = Math.max(1, document.getCategoryBackgroundHeight());
		var position = custom ? document.getCategoryBackgroundPosition() : "tile";
		var viewWidth = Math.max(1, (int) Math.ceil(canvasWidth() / scale));
		var viewHeight = Math.max(1, (int) Math.ceil(canvasHeight() / scale));
		var left = (canvasViewportLeft - canvasCenterX() - panX) / scale;
		var top = (canvasViewportTop - canvasCenterY() - panY) / scale;
		var x = (int) Math.floor(left);
		var y = (int) Math.floor(top);
		int drawX = x;
		int drawY = y;
		int drawWidth = viewWidth;
		int drawHeight = viewHeight;
		if (position.equals("tile")) {
			// Keep the tile origin on texture-sized world-space boundaries. Recomputing it
			// from the exact viewport edge makes it jump by a pixel while the canvas pans.
			drawX = Math.floorDiv((int) Math.floor(left), textureWidth) * textureWidth;
			drawY = Math.floorDiv((int) Math.floor(top), textureHeight) * textureHeight;
			drawWidth = Math.max(textureWidth, (int) Math.ceil((left + canvasWidth() / scale - drawX) / textureWidth) * textureWidth);
			drawHeight = Math.max(textureHeight, (int) Math.ceil((top + canvasHeight() / scale - drawY) / textureHeight) * textureHeight);
		} else {
			switch (position) {
				case "fill" -> position = viewWidth * textureHeight > textureWidth * viewHeight ? "fill_width" : "fill_height";
				case "fill_width" -> {
					drawWidth = viewWidth;
					drawHeight = Math.max(1, (int) Math.ceil((double) textureHeight * drawWidth / textureWidth));
					drawY = y + viewHeight / 2 - drawHeight / 2;
				}
				case "fill_height" -> {
					drawHeight = viewHeight;
					drawWidth = Math.max(1, (int) Math.ceil((double) textureWidth * drawHeight / textureHeight));
					drawX = x + viewWidth / 2 - drawWidth / 2;
				}
			default -> {
				drawWidth = textureWidth;
				drawHeight = textureHeight;
				drawX = -drawWidth / 2;
				drawY = -drawHeight / 2;
				}
			}
		}
		if (position.equals("tile")) {
			context.drawTexture(textureId, drawX, drawY, 0, 0, drawWidth, drawHeight, textureWidth, textureHeight);
		} else {
			context.drawTexture(textureId, drawX, drawY, 0, 0, drawWidth, drawHeight, drawWidth, drawHeight);
		}
	}

	/**
	 * Draws the alignment guides in screen space so they stay one pixel wide at any zoom while still
	 * following the canvas pan and scale, which is what makes them usable as a pixel ruler.
	 */
	private void drawGuides(DrawContext context, int clipLeft, int clipTop, int clipRight, int clipBottom) {
		if (!isGuideVisible()) {
			return;
		}
		var spacing = Math.max(GUIDE_MIN_SPACING, Math.min(GUIDE_MAX_SPACING, guideSpacing));
		var originX = canvasCenterX() + panX;
		var originY = canvasCenterY() + panY;
		if (guideVerticalVisible) {
			var firstWorld = (clipLeft - originX) / scale;
			var lastWorld = (clipRight - originX) / scale;
			var start = (long) Math.ceil((firstWorld - guideOffsetX) / spacing);
			var drawn = 0;
			for (var index = start; drawn < GUIDE_LINE_LIMIT; index++, drawn++) {
				var world = guideOffsetX + index * spacing;
				if (world > lastWorld) {
					break;
				}
				var screenX = (int) Math.round(originX + world * scale);
				if (screenX < clipLeft || screenX >= clipRight) {
					continue;
				}
				context.fill(screenX, clipTop, screenX + 1, clipBottom,
						index == 0L ? GUIDE_LINE_ORIGIN_COLOR : GUIDE_LINE_COLOR);
			}
		}
		if (guideHorizontalVisible) {
			var firstWorld = (clipTop - originY) / scale;
			var lastWorld = (clipBottom - originY) / scale;
			var start = (long) Math.ceil((firstWorld - guideOffsetY) / spacing);
			var drawn = 0;
			for (var index = start; drawn < GUIDE_LINE_LIMIT; index++, drawn++) {
				var world = guideOffsetY + index * spacing;
				if (world > lastWorld) {
					break;
				}
				var screenY = (int) Math.round(originY + world * scale);
				if (screenY < clipTop || screenY >= clipBottom) {
					continue;
				}
				context.fill(clipLeft, screenY, clipRight, screenY + 1,
						index == 0L ? GUIDE_LINE_ORIGIN_COLOR : GUIDE_LINE_COLOR);
			}
		}
	}

	private double distanceToVerticalGuide(double screenX) {
		var spacing = Math.max(GUIDE_MIN_SPACING, Math.min(GUIDE_MAX_SPACING, guideSpacing));
		var originX = canvasCenterX() + panX;
		var position = (screenX - originX) / scale - guideOffsetX;
		var nearest = Math.rint(position / spacing) * spacing + guideOffsetX;
		return Math.abs(originX + nearest * scale - screenX);
	}

	private double distanceToHorizontalGuide(double screenY) {
		var spacing = Math.max(GUIDE_MIN_SPACING, Math.min(GUIDE_MAX_SPACING, guideSpacing));
		var originY = canvasCenterY() + panY;
		var position = (screenY - originY) / scale - guideOffsetY;
		var nearest = Math.rint(position / spacing) * spacing + guideOffsetY;
		return Math.abs(originY + nearest * scale - screenY);
	}

	private void beginGuideDrag(double mouseX, double mouseY) {
		var onVerticalLine = guideVerticalVisible && distanceToVerticalGuide(mouseX) <= GUIDE_DRAG_TOLERANCE;
		var onHorizontalLine = guideHorizontalVisible && distanceToHorizontalGuide(mouseY) <= GUIDE_DRAG_TOLERANCE;
		// Grabbing a single line moves only that axis; grabbing empty space moves the whole pattern.
		guideDragAxisX = guideVerticalVisible && (onVerticalLine || !onHorizontalLine);
		guideDragAxisY = guideHorizontalVisible && (onHorizontalLine || !onVerticalLine);
		draggingGuides = true;
		lastMouseX = mouseX;
		lastMouseY = mouseY;
		status = "拖动以移动参考线，松开完成";
	}

	private void endGuideDrag() {
		draggingGuides = false;
		guideDragAxisX = false;
		guideDragAxisY = false;
		status = "参考线位置：X " + Math.round(guideOffsetX) + "，Y " + Math.round(guideOffsetY);
	}

	private void drawConnections(DrawContext context) {
		var started = EditorRenderDiagnostics.start(EditorRenderDiagnostics.CONNECTIONS);
		connectionRenderer.clear();
		var connections = document.getConnectionsSnapshot();
		var profiling = EditorRenderDiagnostics.isEnabled();
		var visibleConnections = 0;
		for (var connection : connections) {
			if (!document.getSkills().has(connection.a()) || !document.getSkills().has(connection.b())) {
				continue;
			}
			var x1 = document.getSkillX(connection.a());
			var y1 = document.getSkillY(connection.a());
			var x2 = document.getSkillX(connection.b());
			var y2 = document.getSkillY(connection.b());
			var segment = clipConnection(x1, y1, x2, y2);
			if (segment == null) {
				continue;
			}
			if (profiling) visibleConnections++;
			var fillColor = connection.exclusive() ? 0xffff0000 : 0xffffffff;
			connectionRenderer.emitConnection(context, segment.startX(), segment.startY(), segment.endX(), segment.endY(),
					x1, y1, x2, y2, segment.arrowVisible(), connection.bidirectional(), fillColor, 0xff000000);
		}
		connectionRenderer.draw(context, (float) scale);
		if (profiling) {
			EditorRenderDiagnostics.setCounter("connections_total", connections.size());
			EditorRenderDiagnostics.setCounter("connections_visible", visibleConnections);
		}
		EditorRenderDiagnostics.record(EditorRenderDiagnostics.CONNECTIONS, started);
	}

	private void drawLine(DrawContext context, int x1, int y1, int x2, int y2, int thickness, int color) {
		var steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
		var radius = Math.max(0, thickness / 2);
		if (steps == 0) {
			context.fill(x1 - radius, y1 - radius, x1 + radius + 1, y1 + radius + 1, color);
			return;
		}
		for (int i = 0; i <= steps; i++) {
			var t = (double) i / steps;
			var x = (int) Math.round(x1 + (x2 - x1) * t);
			var y = (int) Math.round(y1 + (y2 - y1) * t);
			context.fill(x - radius, y - radius, x + radius + 1, y + radius + 1, color);
		}
	}

	private void drawSkills(DrawContext context, int mouseX, int mouseY) {
		var started = EditorRenderDiagnostics.start(EditorRenderDiagnostics.NODES);
		var skillIds = document.getSkillIdsSnapshot();
		var profiling = EditorRenderDiagnostics.isEnabled();
		var visibleSkills = 0;
		// Hover has to follow the same pick as clicking, otherwise the highlight and the click disagree.
		hoveredSkill = !inCanvas(mouseX, mouseY) ? null
				: SkillHitBoxSettings.editorEnabled() ? skillAt(mouseX, mouseY) : lastSkillBoxAt(mouseX, mouseY);
		for (var skillId : skillIds) {
			var pointX = document.getSkillX(skillId);
			var pointY = document.getSkillY(skillId);
			var size = definitionSize(skillId);
			var screen = toScreen(pointX, pointY);
			var hitSize = Math.round(13f * size * (float) scale);
			if (screen[0] + hitSize < canvasViewportLeft || screen[0] - hitSize > canvasViewportRight
					|| screen[1] + hitSize < canvasViewportTop || screen[1] - hitSize > canvasViewportBottom) {
				continue;
			}
			if (profiling) visibleSkills++;
			drawScaledFrame(context, skillId, pointX, pointY, size);
			drawScaledIcon(context, skillId, pointX, pointY, size);
		}
		if (profiling) {
			EditorRenderDiagnostics.setCounter("skills_total", skillIds.size());
			EditorRenderDiagnostics.setCounter("skills_visible", visibleSkills);
		}
		EditorRenderDiagnostics.record(EditorRenderDiagnostics.NODES, started);
	}

	private void updateSelectionBox(double mouseX, double mouseY) {
		selectionCurrentX = clamp(mouseX, canvasViewportLeft, canvasViewportRight);
		selectionCurrentY = clamp(mouseY, canvasViewportTop, canvasViewportBottom);
		if (Math.hypot(selectionCurrentX - selectionStartX, selectionCurrentY - selectionStartY) >= 4.0) {
			selectionDragMoved = true;
		}
		if (!selectionDragMoved) {
			return;
		}

		var left = Math.min(selectionStartX, selectionCurrentX);
		var right = Math.max(selectionStartX, selectionCurrentX);
		var top = Math.min(selectionStartY, selectionCurrentY);
		var bottom = Math.max(selectionStartY, selectionCurrentY);
		selectedSkills.clear();
		selectedSkills.addAll(selectionBaseSkills);
		for (var skillId : document.getSkillIdsSnapshot()) {
			var point = toScreen(document.getSkillX(skillId), document.getSkillY(skillId));
			if (point[0] >= left && point[0] <= right && point[1] >= top && point[1] <= bottom) {
				selectedSkills.add(skillId);
			}
		}
		syncSelectionHistory();
		status = "框选中 " + selectedSkills.size() + " 个技能实例；拖动其中任意节点可整体移动";
	}

	private void copySelectedSkills() {
		var copies = new java.util.ArrayList<ClipboardSkill>();
		var selectedIds = new LinkedHashSet<String>();
		for (var skillId : document.getSkillIdsSnapshot()) {
			if (!selectedSkills.contains(skillId)) {
				continue;
			}
			var skill = document.getSkills().getAsJsonObject(skillId);
			if (skill != null) {
				var definitionId = document.getSkillDefinitionId(skillId);
				var definition = document.getDefinitions().getAsJsonObject(definitionId);
				copies.add(new ClipboardSkill(skillId, skill.deepCopy(), definitionId,
						definition == null ? null : definition.deepCopy()));
				selectedIds.add(skillId);
			}
		}
		if (copies.isEmpty()) {
			status = "请先点选或框选要复制的技能实例";
			return;
		}
		copiedSkills = List.copyOf(copies);
		copiedConnections = document.getConnectionsSnapshot().stream()
				.filter(connection -> selectedIds.contains(connection.a()) && selectedIds.contains(connection.b()))
				.toList();
		pasteSequence = 0;
		status = "已复制 " + copiedSkills.size() + " 个技能实例";
	}

	private void pasteCopiedSkills() {
		if (copiedSkills.isEmpty()) {
			status = "剪贴板中没有技能实例；先选中技能并按 Ctrl+C";
			return;
		}

		var available = new java.util.ArrayList<PreparedClipboardSkill>();
		var minX = Integer.MAX_VALUE;
		var minY = Integer.MAX_VALUE;
		var maxX = Integer.MIN_VALUE;
		var maxY = Integer.MIN_VALUE;
		for (var copied : copiedSkills) {
			var definitionId = document.getSkills().has(copied.sourceId())
					? document.getSkillDefinitionId(copied.sourceId()) : copied.definitionId();
			if (!document.getDefinitions().has(definitionId) && copied.definition() == null) {
				continue;
			}
			available.add(new PreparedClipboardSkill(copied, definitionId));
			var x = copied.data().has("x") ? copied.data().get("x").getAsInt() : 0;
			var y = copied.data().has("y") ? copied.data().get("y").getAsInt() : 0;
			minX = Math.min(minX, x);
			minY = Math.min(minY, y);
			maxX = Math.max(maxX, x);
			maxY = Math.max(maxY, y);
		}
		if (available.isEmpty()) {
			status = "无法粘贴：技能定义已不存在";
			return;
		}

		var spread = 32 * pasteSequence;
		var deltaX = spread;
		var deltaY = spread;
		if (cursorOverCanvas) {
			var target = toWorld(cursorMouseX, cursorMouseY);
			var centerX = (minX + maxX) / 2.0;
			var centerY = (minY + maxY) / 2.0;
			deltaX = snap(target[0]) + spread - (int) Math.round(centerX);
			deltaY = snap(target[1]) + spread - (int) Math.round(centerY);
		} else {
			deltaX += 32;
			deltaY += 32;
		}

		document.beginUndoableEdit();
		try {
			var idMap = new LinkedHashMap<String, String>();
			var definitionMap = new LinkedHashMap<String, String>();
			for (var prepared : available) {
				var copied = prepared.skill();
				var definitionId = definitionMap.get(prepared.definitionId());
				if (definitionId == null) {
					definitionId = document.getDefinitions().has(prepared.definitionId())
							? prepared.definitionId()
							: document.addDefinitionFromSnapshot(prepared.definitionId(), copied.definition());
					if (definitionId != null) definitionMap.put(prepared.definitionId(), definitionId);
				}
				if (definitionId == null) continue;

				var sourceX = copied.data().has("x") ? copied.data().get("x").getAsInt() : 0;
				var sourceY = copied.data().has("y") ? copied.data().get("y").getAsInt() : 0;
				var copiedData = copied.data().deepCopy();
				copiedData.addProperty("definition", definitionId);
				var newId = document.duplicateSkillFromSnapshot(copied.sourceId(), copiedData,
						sourceX + deltaX, sourceY + deltaY);
				if (newId != null) {
					idMap.put(copied.sourceId(), newId);
				}
			}
			var restoredConnections = 0;
			for (var connection : copiedConnections) {
				var a = idMap.get(connection.a());
				var b = idMap.get(connection.b());
				if (a != null && b != null) {
					document.addConnection(a, b, connection.exclusive(), connection.bidirectional());
					restoredConnections++;
				}
			}
			selectedSkills.clear();
			selectedSkills.addAll(idMap.values());
			selectionBaseSkills.clear();
			groupDragStartPositions.clear();
			syncSelectionHistory();
			pasteSequence++;
			status = "已粘贴 " + idMap.size() + " 个技能实例及 " + restoredConnections + " 条组内连线";
		} finally {
			document.endUndoableEdit();
		}
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	private void drawFrame(DrawContext context, String skillId, int x, int y) {
		drawFrame(context, document.getFrame(skillId), x, y);
	}

	private void drawDefinitionFrame(DrawContext context, String definitionId, int x, int y) {
		drawFrame(context, document.getFrameByDefinitionId(definitionId), x, y);
	}

	private void drawScaledFrame(DrawContext context, String skillId, int x, int y, float nodeScale) {
		drawAtNodeScale(context, x, y, nodeScale, () -> drawFrame(context, skillId, x, y));
	}

	private void drawScaledDefinitionFrame(DrawContext context, String definitionId, int x, int y, float nodeScale) {
		drawAtNodeScale(context, x, y, nodeScale, () -> drawDefinitionFrame(context, definitionId, x, y));
	}

	private void drawScaledIcon(DrawContext context, String skillId, int x, int y, float nodeScale) {
		drawAtNodeScale(context, x, y, nodeScale, () -> drawIcon(context, skillId, x, y));
	}

	private void drawScaledDefinitionIcon(DrawContext context, String definitionId, int x, int y, float nodeScale) {
		drawAtNodeScale(context, x, y, nodeScale, () -> drawDefinitionIcon(context, definitionId, x, y));
	}

	/** Uses the same node-centered transform for frames and icons to avoid fractional edge misalignment. */
	private void drawAtNodeScale(DrawContext context, int x, int y, float nodeScale, Runnable render) {
		var matrices = context.getMatrices();
		matrices.push();
		try {
			matrices.translate(x * (1.0f - nodeScale), y * (1.0f - nodeScale), 0.0f);
			matrices.scale(nodeScale, nodeScale, 1.0f);
			render.run();
		} finally {
			matrices.pop();
		}
	}

	private void drawFrame(DrawContext context, JsonObject frame, int x, int y) {
		var halfSize = ADVANCEMENT_FRAME_SIZE / 2;
		var size = ADVANCEMENT_FRAME_SIZE;
		var type = stringAt(frame, "type", "advancement");
		var data = frameData(frame);
		var darkenFallbackState = previewState == 0 || previewState == 4;
		if (type.equals("advancement")) {
			// Keep Minecraft's original advancement widget material and state frames.
			var v = previewState == 3 ? 128 : 154;
			context.drawTexture(WIDGETS_TEXTURE, x - halfSize, y - halfSize, size, size,
					advancementU(stringAt(data, "frame", "task")), v, size, size,
					ADVANCEMENT_SHEET_SIZE, ADVANCEMENT_SHEET_SIZE);
		} else if (type.equals("texture")) {
			var key = frameStateKey(previewState);
			var texture = frameTexture(data, key);
			if (!texture.isBlank()) {
				darkenFallbackState = false;
			}
			var textureId = identifier(texture);
			if (textureId == null) {
				context.fill(x - halfSize, y - halfSize, x + halfSize, y + halfSize, 0xff4b2630);
				context.drawCenteredTextWithShadow(textRenderer, EditorLanguage.text("?"), x, y - 4, 0xffffaaaa);
			} else {
				context.drawTexture(textureId, x - halfSize, y - halfSize, 0, 0, size, size, size, size);
			}
		} else {
			context.drawTexture(WIDGETS_TEXTURE, x - halfSize, y - halfSize, size, size,
					0, 128, size, size, ADVANCEMENT_SHEET_SIZE, ADVANCEMENT_SHEET_SIZE);
		}
		if (darkenFallbackState) {
			context.fill(x - halfSize, y - halfSize, x + halfSize, y + halfSize, 0x66000000);
		}
	}

	private static JsonObject frameData(JsonObject frame) {
		return frame.has("data") && frame.get("data").isJsonObject() ? frame.getAsJsonObject("data") : new JsonObject();
	}

	private static int advancementU(String frameName) {
		return switch (frameName) {
			case "goal" -> 52;
			case "challenge" -> 26;
			default -> 0;
		};
	}

	private static String frameStateKey(int state) {
		return switch (state) {
			case 0 -> "locked";
			case 2 -> "affordable";
			case 3 -> "unlocked";
			case 4 -> "excluded";
			default -> "available";
		};
	}

	/** Mirrors Pufferfish's rule: a state without its own texture falls back to the available one. */
	private static String frameTexture(JsonObject data, String key) {
		var texture = stringAt(data, key, "");
		if (texture.isBlank() && !key.equals("available") && !key.equals("unlocked")) {
			texture = stringAt(data, "available", "");
		}
		return texture;
	}

	/** A texture region plus its half extent in node units before the node's own scale is applied. */
	private record NodeLayer(NodeHitMaskCache.TextureLayer layer, float nodeHalf) { }

	/** The single frame texture painted for the editor's current preview state. */
	private java.util.List<NodeLayer> frameLayers(JsonObject frame) {
		var type = stringAt(frame, "type", "advancement");
		if (type.equals("texture")) {
			var textureId = identifier(frameTexture(frameData(frame), frameStateKey(previewState)));
			return textureId == null ? List.of()
					: List.of(new NodeLayer(NodeHitMaskCache.TextureLayer.wholeImage(textureId), 13f));
		}
		var data = frameData(frame);
		var u = type.equals("advancement") ? advancementU(stringAt(data, "frame", "task")) : 0;
		var v = type.equals("advancement") ? (previewState == 3 ? 128 : 154) : 128;
		return List.of(new NodeLayer(NodeHitMaskCache.TextureLayer.sheet(WIDGETS_TEXTURE, u, v,
				ADVANCEMENT_FRAME_SIZE, ADVANCEMENT_FRAME_SIZE,
				ADVANCEMENT_SHEET_SIZE, ADVANCEMENT_SHEET_SIZE), 13f));
	}

	private java.util.List<NodeLayer> iconLayers(String type, String iconValue) {
		if (!type.equals("texture")) {
			// Item and effect icons are painted by Minecraft's renderers, so their pixels are not readable here.
			return List.of();
		}
		var iconId = identifier(iconValue);
		if (iconId == null) {
			return List.of();
		}
		return List.of(new NodeLayer(NodeHitMaskCache.TextureLayer.wholeImage(iconId), ICON_SIZE / 2f));
	}

	private java.util.List<NodeLayer> nodeLayers(String skillId) {
		var layers = new java.util.ArrayList<>(frameLayers(document.getFrame(skillId)));
		layers.addAll(iconLayers(document.getIconType(skillId), document.getIconValue(skillId)));
		return layers;
	}

	/** Configurable overlay: each node shows its rectangular bounds; the hovered node also shows its pixel mask. */
	private void drawHitMaskOverlay(DrawContext context) {
		var skillIds = document.getSkillIdsSnapshot();
		var drawn = 0;
		for (var skillId : skillIds) {
			var screen = toScreen(document.getSkillX(skillId), document.getSkillY(skillId));
			var nodeSize = definitionSize(skillId);
			var halfSize = Math.round(13f * nodeSize * (float) scale);
			if (halfSize <= 0 || screen[0] + halfSize < canvasViewportLeft || screen[0] - halfSize > canvasViewportRight
					|| screen[1] + halfSize < canvasViewportTop || screen[1] - halfSize > canvasViewportBottom) {
				continue;
			}
			var hovered = skillId.equals(hoveredSkill);
			drawHitMaskBox(context, screen[0], screen[1], halfSize, hovered ? 0xff3dd17a : HIT_MASK_BOX);
			if (hovered) {
				drawHitMaskShape(context, skillId, screen[0], screen[1], nodeSize);
			}
			if (++drawn >= HIT_MASK_NODE_LIMIT) {
				break;
			}
		}
	}

	private void drawHitMaskBox(DrawContext context, int centerX, int centerY, int halfSize, int color) {
		var left = centerX - halfSize;
		var top = centerY - halfSize;
		var right = centerX + halfSize;
		var bottom = centerY + halfSize;
		context.fill(left, top, right + 1, top + 1, color);
		context.fill(left, bottom, right + 1, bottom + 1, color);
		context.fill(left, top, left + 1, bottom + 1, color);
		context.fill(right, top, right + 1, bottom + 1, color);
	}

	private void drawHitMaskShape(DrawContext context, String skillId, int centerX, int centerY, float nodeSize) {
		var layers = nodeLayers(skillId);
		for (var entry : layers) {
			var halfSize = Math.round(entry.nodeHalf() * nodeSize * (float) scale);
			if (halfSize <= 0) {
				continue;
			}
			var grid = hitMasks.grid(client, entry.layer().texture());
			if (grid == null) {
				continue;
			}
			var left = centerX - halfSize;
			var top = centerY - halfSize;
			var side = halfSize * 2;
			for (int cellY = 0; cellY < grid.height(); cellY++) {
				for (int cellX = 0; cellX < grid.width(); cellX++) {
					if (!grid.opaqueAt(cellX, cellY)) {
						continue;
					}
					var bounds = hitMasks.cellBounds(entry.layer(), grid, cellX, cellY);
					var x1 = (int) Math.floor(left + bounds[0] * side);
					var y1 = (int) Math.floor(top + bounds[1] * side);
					var x2 = (int) Math.ceil(left + bounds[2] * side);
					var y2 = (int) Math.ceil(top + bounds[3] * side);
					if (x2 <= x1 || y2 <= y1) {
						continue;
					}
					var edge = !grid.opaqueAt(cellX - 1, cellY) || !grid.opaqueAt(cellX + 1, cellY)
							|| !grid.opaqueAt(cellX, cellY - 1) || !grid.opaqueAt(cellX, cellY + 1);
					context.fill(x1, y1, x2, y2, edge ? HIT_MASK_BOUNDARY : HIT_MASK_FILL);
				}
			}
		}
	}

	private void drawRoundedFrame(DrawContext context, int centerX, int centerY, int halfSize, int border, int fill) {
		var size = halfSize * 2;
		var left = centerX - halfSize;
		var top = centerY - halfSize;
		var radius = Math.max(2, Math.round(4f * halfSize / 13f));
		drawRoundedRect(context, left, top, size, size, radius, border);
		if (size > 2) {
			drawRoundedRect(context, left + 1, top + 1, size - 2, size - 2, Math.max(1, radius - 1), fill);
		}
	}

	private void drawRoundedRect(DrawContext context, int left, int top, int width, int height, int radius, int color) {
		radius = Math.min(radius, Math.min(width, height) / 2);
		for (int row = 0; row < height; row++) {
			var edgeDepth = Math.min(row, height - 1 - row);
			var distance = Math.max(0.0, radius - edgeDepth - 0.5);
			var inset = edgeDepth >= radius ? 0.0
					: radius - Math.sqrt(Math.max(0.0, radius * radius - distance * distance));
			drawAntialiasedSpan(context, left + inset, left + width - inset, top + row, color);
		}
	}

	private void drawAntialiasedSpan(DrawContext context, double start, double end, int y, int color) {
		if (end <= start) return;
		var first = (int) Math.floor(start);
		var last = (int) Math.ceil(end) - 1;
		if (first == last) {
			context.fill(first, y, first + 1, y + 1, withCoverage(color, end - start));
			return;
		}
		context.fill(first, y, first + 1, y + 1, withCoverage(color, first + 1 - start));
		if (first + 1 < last) {
			context.fill(first + 1, y, last, y + 1, color);
		}
		context.fill(last, y, last + 1, y + 1, withCoverage(color, end - last));
	}

	private int withCoverage(int color, double coverage) {
		var alpha = Math.max(0, Math.min(255, (int) Math.round(((color >>> 24) & 0xff) * coverage)));
		return (color & 0x00ffffff) | (alpha << 24);
	}

	private void drawIcon(DrawContext context, String skillId, int x, int y) {
		drawResolvedIcon(context, document.getIconType(skillId), document.getIconValue(skillId), x, y);
	}

	private void drawDefinitionIcon(DrawContext context, String definitionId, int x, int y) {
		drawResolvedIcon(context, document.getIconTypeByDefinitionId(definitionId),
				document.getIconValueByDefinitionId(definitionId), x, y);
	}

	private void drawResolvedIcon(DrawContext context, String type, String iconValue, int x, int y) {
		if (client == null) {
			return;
		}
		var iconId = identifier(iconValue);
		if (iconId == null) {
			iconId = Identifier.of("minecraft", "book");
		}
		if (type.equals("item")) {
			var item = Registries.ITEM.getOrEmpty(iconId).orElse(Items.BARRIER);
			var matrices = context.getMatrices();
			matrices.push();
			try {
				matrices.translate(0.0, 0.0, 1.0);
				context.drawItem(new ItemStack(item), x - 8, y - 8);
			} finally {
				matrices.pop();
			}
		} else if (type.equals("effect")) {
			var effect = Registries.STATUS_EFFECT.getOrEmpty(iconId);
			effect.ifPresent(statusEffect -> {
				var sprite = client.getStatusEffectSpriteManager().getSprite(statusEffect);
				context.drawSprite(x - 9, y - 9, 1, 18, 18, sprite);
			});
		} else if (type.equals("texture")) {
			context.drawTexture(iconId, x - 8, y - 8, 0, 0, 16, 16, 16, 16);
		}
	}

	private int[] toScreen(int x, int y) {
		var centerX = canvasCenterX() + panX;
		var centerY = canvasCenterY() + panY;
		return new int[]{(int) Math.round(centerX + x * scale), (int) Math.round(centerY + y * scale)};
	}

	private double[] toWorld(double screenX, double screenY) {
		var centerX = canvasCenterX() + panX;
		var centerY = canvasCenterY() + panY;
		return new double[]{(screenX - centerX) / scale, (screenY - centerY) / scale};
	}

	/**
	 * Picks the topmost node whose painted pixels contain the cursor. A known transparent pixel is a genuine miss;
	 * only an unreadable mask keeps the rectangular fallback so a broken resource cannot make a node unusable.
	 */
	private String skillAt(double x, double y) {
		var skillIds = document.getSkillIdsSnapshot();
		if (!SkillHitBoxSettings.editorEnabled()) {
			for (var skillId : skillIds) {
				if (nodeBoxAt(skillId, x, y)) {
					return skillId;
				}
			}
			return null;
		}
		String unreadableFallback = null;
		for (var index = skillIds.size() - 1; index >= 0; index--) {
			var skillId = skillIds.get(index);
			var result = nodePixelsAt(skillId, x, y);
			if (result == NodeHitMaskCache.Result.HIT) {
				return skillId;
			}
			if (result == NodeHitMaskCache.Result.UNKNOWN && unreadableFallback == null
					&& nodeSafeBoxAt(skillId, x, y)) {
				unreadableFallback = skillId;
			}
		}
		return unreadableFallback;
	}

	/** The hover pick that matches the disabled path: forward order, so the last (topmost) rectangle wins. */
	private String lastSkillBoxAt(double x, double y) {
		String found = null;
		for (var skillId : document.getSkillIdsSnapshot()) {
			if (nodeBoxAt(skillId, x, y)) {
				found = skillId;
			}
		}
		return found;
	}

	private boolean nodeBoxAt(String skillId, double x, double y) {
		var point = toScreen(document.getSkillX(skillId), document.getSkillY(skillId));
		var halfSize = Math.round(13f * definitionSize(skillId) * (float) scale);
		return Math.abs(x - point[0]) < halfSize && Math.abs(y - point[1]) < halfSize;
	}

	private boolean nodeSafeBoxAt(String skillId, double x, double y) {
		var point = toScreen(document.getSkillX(skillId), document.getSkillY(skillId));
		var halfSize = Math.max(1, Math.round(8f * definitionSize(skillId) * (float) scale));
		return Math.abs(x - point[0]) < halfSize && Math.abs(y - point[1]) < halfSize;
	}

	/** Whether the cursor lands on a pixel this node actually paints, or whether no mask can be read. */
	private NodeHitMaskCache.Result nodePixelsAt(String skillId, double x, double y) {
		var point = toScreen(document.getSkillX(skillId), document.getSkillY(skillId));
		var nodeSize = definitionSize(skillId);
		// Coarse rectangular reject first: resolving a node's texture layers copies its frame JSON, and this
		// runs for every node on every frame the cursor moves. The icon always sits inside the frame box.
		var frameHalf = Math.round(13f * nodeSize * (float) scale);
		if (Math.abs(x - point[0]) >= frameHalf || Math.abs(y - point[1]) >= frameHalf) {
			return NodeHitMaskCache.Result.MISS;
		}
		if (!document.getIconType(skillId).equals("texture") && nodeSafeBoxAt(skillId, x, y)) {
			return NodeHitMaskCache.Result.HIT;
		}
		var layers = nodeLayers(skillId);
		if (layers.isEmpty()) {
			return NodeHitMaskCache.Result.UNKNOWN;
		}
		var pixelX = (int) Math.floor(x);
		var pixelY = (int) Math.floor(y);
		var hasReadableMask = false;
		for (var entry : layers) {
			var halfSize = Math.round(entry.nodeHalf() * nodeSize * (float) scale);
			var outcome = hitMasks.contains(client, entry.layer(), point[0], point[1], halfSize, pixelX, pixelY);
			if (outcome == NodeHitMaskCache.Result.HIT) {
				return NodeHitMaskCache.Result.HIT;
			}
			if (outcome == NodeHitMaskCache.Result.MISS) {
				hasReadableMask = true;
			}
		}
		return hasReadableMask ? NodeHitMaskCache.Result.MISS : NodeHitMaskCache.Result.UNKNOWN;
	}

	private void endSkillDragHistory() {
		if (skillDragHistoryActive) {
			skillDragHistoryActive = false;
			document.endUndoableEdit();
		}
		pendingShiftClickSkill = null;
		pendingShiftClickMoved = false;
		endSelectionHistory();
	}

	public void finishActiveCanvasGesture() {
		if (draggingGuides) {
			endGuideDrag();
		}
		if (pendingShiftClickSkill != null) {
			draggingSkill = null;
			draggingSelectedGroup = false;
			groupDragStartPositions.clear();
		}
		endSkillDragHistory();
	}

	private float definitionSize(String skillId) {
		var size = document.getDefinitionFloat(skillId, "size", 1f);
		return Float.isFinite(size) && size >= 0 ? size : 1f;
	}

	public boolean isContextMenuOpen() {
		return contextMenu != null;
	}

	public boolean dismissContextMenu() {
		if (contextMenu == null) return false;
		contextMenu = null;
		return true;
	}

	private void openDefinitionContextMenu(String definitionId, double mouseX, double mouseY) {
		contextMenu = new ContextMenu(ContextMenuTarget.DEFINITION, definitionId, null, List.of(), mouseX, mouseY);
	}

	private void openSkillContextMenu(String skillId, double mouseX, double mouseY) {
		var selected = getSelectedSkillIdsSnapshot();
		if (selected.isEmpty()) selected = List.of(skillId);
		contextMenu = new ContextMenu(ContextMenuTarget.SKILLS, null, skillId, List.copyOf(selected), mouseX, mouseY);
	}

	private int contextMenuLeft() {
		var maxLeft = Math.max(4, width - CONTEXT_MENU_WIDTH - 4);
		return (int) Math.max(4, Math.min(Math.round(contextMenu.x()), maxLeft));
	}

	private int contextMenuTop() {
		var maxTop = Math.max(4, height - CONTEXT_MENU_HEIGHT - 4);
		return (int) Math.max(4, Math.min(Math.round(contextMenu.y()), maxTop));
	}

	private int contextMenuActionAt(double mouseX, double mouseY) {
		if (contextMenu == null) return -1;
		var left = contextMenuLeft();
		var top = contextMenuTop();
		if (mouseX < left || mouseX >= left + CONTEXT_MENU_WIDTH
				|| mouseY < top + CONTEXT_MENU_PADDING
				|| mouseY >= top + CONTEXT_MENU_PADDING + CONTEXT_MENU_ROW_HEIGHT * 3) {
			return -1;
		}
		return (int) (mouseY - top - CONTEXT_MENU_PADDING) / CONTEXT_MENU_ROW_HEIGHT;
	}

	private void drawContextMenu(DrawContext context, int mouseX, int mouseY) {
		var left = contextMenuLeft();
		var top = contextMenuTop();
		var right = left + CONTEXT_MENU_WIDTH;
		var bottom = top + CONTEXT_MENU_HEIGHT;
		var theme = EditorTheme.current();
		context.fill(left + 2, top + 3, right + 2, bottom + 3, 0x99000000);
		context.fill(left, top, right, bottom, 0xff171b1e);
		context.fill(left, top, right, top + 1, theme.brightArgb());
		context.fill(left, top, left + 1, bottom, theme.brightArgb());
		context.fill(right - 1, top, right, bottom, theme.brightArgb());
		context.fill(left, bottom - 1, right, bottom, 0xff0d1012);
		var labels = List.of("编辑", "复制", "删除");
		for (int index = 0; index < labels.size(); index++) {
			var rowTop = top + CONTEXT_MENU_PADDING + index * CONTEXT_MENU_ROW_HEIGHT;
			var hovered = contextMenuActionAt(mouseX, mouseY) == index;
			context.fill(left + 3, rowTop, right - 3, rowTop + CONTEXT_MENU_ROW_HEIGHT - 1,
					hovered ? theme.selectedArgb(0xff) : 0xff252b34);
			context.drawTextWithShadow(textRenderer, EditorLanguage.text(labels.get(index)), left + 10, rowTop + 6,
					hovered ? theme.lightArgb() : 0xffeeeeee);
		}
	}

	private void executeContextMenuAction(int action, double mouseX, double mouseY) {
		var menu = contextMenu;
		dismissContextMenu();
		if (menu == null || action < 0 || action > 2) return;
		if (menu.target() == ContextMenuTarget.DEFINITION) {
			switch (action) {
				case 0 -> editDefinition(menu.definitionId());
				case 1 -> copyDefinition(menu.definitionId());
				case 2 -> deleteDefinition(menu.definitionId());
				default -> { }
			}
			return;
		}

		switch (action) {
			case 0 -> openSkillProperties(menu.skillId());
			case 1 -> {
				cursorMouseX = mouseX;
				cursorMouseY = mouseY;
				cursorOverCanvas = inCanvas(mouseX, mouseY);
				copySelectedSkills();
				if (!copiedSkills.isEmpty()) pasteCopiedSkills();
			}
			case 2 -> {
				if (menu.skillIds().size() == 1) {
					deleteSkillInstance(menu.skillIds().get(0));
				} else {
					deleteSelectedSkills();
				}
			}
			default -> { }
		}
	}

	private void copyDefinition(String definitionId) {
		var definition = document.getDefinitions().getAsJsonObject(definitionId);
		if (definition == null) {
			status = "技能定义已不存在：" + definitionId;
			return;
		}
		var copyId = (String) null;
		document.beginUndoableEdit();
		try {
			copyId = document.addDefinitionFromSnapshot(definitionId + "_copy", definition);
		} finally {
			document.endUndoableEdit();
		}
		if (copyId != null) {
			selectedPaletteDefinition = copyId;
			status = "已复制技能定义 " + definitionId + " → " + copyId;
		}
	}

	private void deleteDefinition(String definitionId) {
		if (!document.getDefinitions().has(definitionId)) {
			status = "技能定义已不存在：" + definitionId;
			return;
		}
		var removedInstances = 0;
		document.beginUndoableEdit();
		try {
			removedInstances = document.removeDefinition(definitionId);
			reconcileSelectionWithDocument();
		} finally {
			document.endUndoableEdit();
		}
		if (definitionId.equals(selectedPaletteDefinition)) selectedPaletteDefinition = null;
		if (definitionId.equals(highlightedDefinition)) highlightedDefinition = null;
		if (definitionId.equals(draggingPaletteDefinition)) draggingPaletteDefinition = null;
		status = "已删除技能定义 " + definitionId + "，同时删除了 " + removedInstances + " 个实例及相关连线";
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (contextMenu != null) {
			if (button == GLFW.GLFW_MOUSE_BUTTON_1) {
				var action = contextMenuActionAt(mouseX, mouseY);
				if (action >= 0) {
					executeContextMenuAction(action, mouseX, mouseY);
				} else {
					dismissContextMenu();
				}
			} else {
				dismissContextMenu();
			}
			return true;
		}
		if (super.mouseClicked(mouseX, mouseY, button)) {
			return true;
		}
		if (mouseX < SIDEBAR_WIDTH && mouseY >= canvasViewportTop && mouseY < canvasViewportBottom) {
			var rowIndex = paletteRowAt(mouseY);
			if (rowIndex < 0) {
				return true;
			}
			var definitionId = document.getDefinitionIds().get(rowIndex);
			var rowY = SIDEBAR_LIST_TOP + (int) (mouseY - SIDEBAR_LIST_TOP) / SIDEBAR_ROW_HEIGHT * SIDEBAR_ROW_HEIGHT;
			if (button == GLFW.GLFW_MOUSE_BUTTON_2) {
				selectedPaletteDefinition = definitionId;
				draggingPaletteDefinition = null;
				paletteDragMoved = false;
				lastPaletteClickDefinition = null;
				openDefinitionContextMenu(definitionId, mouseX, mouseY);
				return true;
			}
			var onEditButton = mouseX >= SIDEBAR_WIDTH - 32 && mouseX < SIDEBAR_WIDTH - 10
					&& mouseY >= rowY + 9 && mouseY < rowY + 31;
			if (!externalChrome && button == GLFW.GLFW_MOUSE_BUTTON_1 && onEditButton) {
				editPaletteDefinition(definitionId);
				return true;
			}
			if (button == GLFW.GLFW_MOUSE_BUTTON_1) {
				var now = System.nanoTime();
				if (definitionId.equals(lastPaletteClickDefinition)
						&& now - lastPaletteClickNanos <= 500_000_000L) {
					highlightedDefinition = definitionId;
					highlightStartedNanos = now;
					highlightUntilNanos = now + HIGHLIGHT_FADE_IN_NANOS
							+ HIGHLIGHT_HOLD_NANOS + HIGHLIGHT_FADE_OUT_NANOS;
					lastPaletteClickDefinition = null;
					draggingPaletteDefinition = null;
					paletteDragMoved = false;
					status = "已高亮显示所有使用定义 " + definitionId + " 的技能实例";
					return true;
				}
				lastPaletteClickDefinition = definitionId;
				lastPaletteClickNanos = now;
				selectedPaletteDefinition = definitionId;
				draggingPaletteDefinition = definitionId;
				paletteDragStartX = mouseX;
				paletteDragStartY = mouseY;
				paletteDragMoved = false;
				return true;
			}
			return true;
		}
		if (!inCanvas(mouseX, mouseY)) {
			return false;
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_1 && Screen.hasAltDown() && isGuideVisible()) {
			beginGuideDrag(mouseX, mouseY);
			return true;
		}
		var skillId = skillAt(mouseX, mouseY);
		if (button == GLFW.GLFW_MOUSE_BUTTON_1) {
			if (connectionMode) {
				if (skillId == null) {
					firstConnectionSkill = null;
				} else if (firstConnectionSkill == null) {
					firstConnectionSkill = skillId;
					status = "已选 " + skillId + "；点击第二个技能完成连线";
				} else {
					document.beginUndoableEdit();
					try {
						document.addConnection(firstConnectionSkill, skillId, exclusiveConnection, bidirectional);
					} finally {
						document.endUndoableEdit();
					}
					status = "已连接 " + firstConnectionSkill + " → " + skillId;
					firstConnectionSkill = null;
				}
				return true;
			}
			if (skillId != null && Screen.hasShiftDown()) {
				endSkillDragHistory();
				document.beginUndoableEdit();
				skillDragHistoryActive = true;
				pendingShiftClickSkill = skillId;
				pendingShiftClickStartX = mouseX;
				pendingShiftClickStartY = mouseY;
				pendingShiftClickMoved = false;
				draggingSkill = skillId;
				var world = toWorld(mouseX, mouseY);
				dragOffsetX = world[0] - document.getSkillX(skillId);
				dragOffsetY = world[1] - document.getSkillY(skillId);
				draggingSelectedGroup = selectedSkills.contains(skillId);
				groupDragStartPositions.clear();
				if (draggingSelectedGroup) {
					for (var selectedSkill : selectedSkills) {
						if (document.getSkills().has(selectedSkill)) {
							groupDragStartPositions.put(selectedSkill,
									new int[]{document.getSkillX(selectedSkill), document.getSkillY(selectedSkill)});
						}
					}
				}
				lastMouseX = mouseX;
				lastMouseY = mouseY;
				return true;
			}
			if (skillId == null && Screen.hasShiftDown()) {
				endSkillDragHistory();
				beginSelectionHistory();
				selectionBaseSkills.clear();
				selectionBaseSkills.addAll(selectedSkills);
				groupDragStartPositions.clear();
				draggingSkill = null;
				draggingSelectedGroup = false;
				draggingCanvas = false;
				selectingSkills = true;
				selectionDragMoved = false;
				selectionAdditive = true;
				selectionStartX = selectionCurrentX = mouseX;
				selectionStartY = selectionCurrentY = mouseY;
				status = "拖动鼠标框选技能实例";
				return true;
			}
			if (skillId == null) {
				if (!selectedSkills.isEmpty()) {
					document.beginUndoableEdit();
					try {
						selectedSkills.clear();
						selectionBaseSkills.clear();
						syncSelectionHistory();
					} finally {
						document.endUndoableEdit();
					}
				} else {
					selectionBaseSkills.clear();
				}
				selectionAdditive = false;
				var now = System.nanoTime();
				if (lastBackgroundClickNanos != 0L
						&& now - lastBackgroundClickNanos <= 500_000_000L
						&& Math.hypot(mouseX - lastBackgroundClickX, mouseY - lastBackgroundClickY) <= 5.0) {
					centerCanvasView();
					lastBackgroundClickNanos = 0L;
					draggingCanvas = false;
					return true;
				}
				lastBackgroundClickNanos = now;
				lastBackgroundClickX = mouseX;
				lastBackgroundClickY = mouseY;
				draggingCanvas = true;
				canvasPanStartX = mouseX;
				canvasPanStartY = mouseY;
			} else {
				endSkillDragHistory();
				document.beginUndoableEdit();
				skillDragHistoryActive = true;
				if (!selectedSkills.contains(skillId)) {
					selectedSkills.clear();
					selectedSkills.add(skillId);
					syncSelectionHistory();
				}
				draggingSkill = skillId;
				var world = toWorld(mouseX, mouseY);
				dragOffsetX = world[0] - document.getSkillX(skillId);
				dragOffsetY = world[1] - document.getSkillY(skillId);
				draggingSelectedGroup = true;
				groupDragStartPositions.clear();
				if (draggingSelectedGroup) {
					for (var selectedSkill : selectedSkills) {
						if (document.getSkills().has(selectedSkill)) {
							groupDragStartPositions.put(selectedSkill,
									new int[]{document.getSkillX(selectedSkill), document.getSkillY(selectedSkill)});
						}
					}
				}
			}
			lastMouseX = mouseX;
			lastMouseY = mouseY;
			return true;
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_2) {
			if (connectionMode && skillId == null) {
				var world = toWorld(mouseX, mouseY);
				document.beginUndoableEdit();
				boolean removed;
				try {
					removed = document.removeConnectionAt((int) world[0], (int) world[1], 7);
				} finally {
					document.endUndoableEdit();
				}
				if (removed) {
					status = "已删除所选连线";
					return true;
				}
			}
			if (skillId != null) {
				if (!selectedSkills.contains(skillId)) {
					endSkillDragHistory();
					document.beginUndoableEdit();
					try {
						selectedSkills.clear();
						selectedSkills.add(skillId);
						syncSelectionHistory();
					} finally {
						document.endUndoableEdit();
					}
				}
				openSkillContextMenu(skillId, mouseX, mouseY);
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (button == GLFW.GLFW_MOUSE_BUTTON_1 && draggingGuides) {
			endGuideDrag();
			return true;
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_1 && draggingPaletteDefinition != null) {
			var definitionId = draggingPaletteDefinition;
			if (paletteDragMoved && inCanvas(mouseX, mouseY)) {
				var targetSkillId = skillAt(mouseX, mouseY);
				if (!document.getDefinitions().has(definitionId)) {
					status = "无法放置技能：定义已不存在";
				} else if (targetSkillId != null) {
					var previousDefinitionId = document.getSkillDefinitionId(targetSkillId);
					if (previousDefinitionId.equals(definitionId)) {
						status = "技能实例 " + targetSkillId + " 已使用定义 " + definitionId;
					} else {
						document.beginUndoableEdit();
						try {
							document.setSkillDefinition(targetSkillId, definitionId);
						} finally {
							document.endUndoableEdit();
						}
						status = "已将技能实例 " + targetSkillId + " 的定义从 " + previousDefinitionId
								+ " 替换为 " + definitionId + "（位置与连线保留）";
					}
				} else {
					var world = toWorld(mouseX, mouseY);
					document.beginUndoableEdit();
					String placedId;
					try {
						placedId = document.addSkillInstance(definitionId, snap(world[0]), snap(world[1]));
					} finally {
						document.endUndoableEdit();
					}
					status = placedId == null ? "无法放置技能：定义已不存在"
							: "已放置技能 " + placedId + "（共用定义 " + definitionId + "）";
				}
			}
			if (paletteDragMoved) {
				lastPaletteClickDefinition = null;
			}
			draggingPaletteDefinition = null;
			paletteDragMoved = false;
			super.mouseReleased(mouseX, mouseY, button);
			return true;
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_1 && selectingSkills) {
			updateSelectionBox(mouseX, mouseY);
			selectingSkills = false;
			if (!selectionDragMoved && !selectionAdditive) {
				selectedSkills.clear();
				status = "已清除技能选择";
			}
			selectionDragMoved = false;
			selectionAdditive = false;
			selectionBaseSkills.clear();
			syncSelectionHistory();
			endSelectionHistory();
			return true;
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_1 && pendingShiftClickSkill != null) {
			if (pendingShiftClickMoved
					|| Math.hypot(mouseX - pendingShiftClickStartX, mouseY - pendingShiftClickStartY) >= 4.0) {
				mouseDragged(mouseX, mouseY, button, mouseX - lastMouseX, mouseY - lastMouseY);
			}
			var skillId = pendingShiftClickSkill;
			if (!pendingShiftClickMoved && document.getSkills().has(skillId)) {
				if (selectedSkills.remove(skillId)) {
					status = "已将技能实例 " + skillId + " 从当前选择中移除";
				} else {
					selectedSkills.add(skillId);
					status = "已将技能实例 " + skillId + " 加入当前选择";
				}
				syncSelectionHistory();
			}
			pendingShiftClickSkill = null;
			pendingShiftClickMoved = false;
			draggingSkill = null;
			draggingSelectedGroup = false;
			groupDragStartPositions.clear();
			draggingCanvas = false;
			endSkillDragHistory();
			return true;
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_1) {
			draggingSkill = null;
			draggingSelectedGroup = false;
			groupDragStartPositions.clear();
			draggingCanvas = false;
			endSkillDragHistory();
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (button == GLFW.GLFW_MOUSE_BUTTON_1 && draggingGuides) {
			if (guideDragAxisX) guideOffsetX += (mouseX - lastMouseX) / scale;
			if (guideDragAxisY) guideOffsetY += (mouseY - lastMouseY) / scale;
			lastMouseX = mouseX;
			lastMouseY = mouseY;
			status = "参考线位置：X " + Math.round(guideOffsetX) + "，Y " + Math.round(guideOffsetY);
			return true;
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_1 && draggingPaletteDefinition != null) {
			if (Math.hypot(mouseX - paletteDragStartX, mouseY - paletteDragStartY) >= 4.0) {
				paletteDragMoved = true;
			}
			return true;
		}
		if (button != GLFW.GLFW_MOUSE_BUTTON_1) {
			return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
		}
		if (pendingShiftClickSkill != null && !pendingShiftClickMoved) {
			if (Math.hypot(mouseX - pendingShiftClickStartX, mouseY - pendingShiftClickStartY) < 4.0) {
				return true;
			}
			pendingShiftClickMoved = true;
		}
		if (selectingSkills) {
			updateSelectionBox(mouseX, mouseY);
			return true;
		}
		if (draggingSkill != null) {
			var world = toWorld(mouseX, mouseY);
			var targetX = world[0] - dragOffsetX;
			var targetY = world[1] - dragOffsetY;
			var fineMovement = Screen.hasShiftDown() || pendingShiftClickMoved;
			var x = fineMovement ? (int) Math.round(targetX) : snap(targetX);
			var y = fineMovement ? (int) Math.round(targetY) : snap(targetY);
			if (draggingSelectedGroup && groupDragStartPositions.containsKey(draggingSkill)) {
				var anchorStart = groupDragStartPositions.get(draggingSkill);
				var groupDeltaX = x - anchorStart[0];
				var groupDeltaY = y - anchorStart[1];
				for (var entry : groupDragStartPositions.entrySet()) {
					var start = entry.getValue();
					document.moveSkill(entry.getKey(), start[0] + groupDeltaX, start[1] + groupDeltaY);
				}
				status = "正在整体移动 " + groupDragStartPositions.size() + " 个技能实例";
			} else {
				document.moveSkill(draggingSkill, x, y);
			}
			return true;
		}
		if (draggingCanvas) {
			if (Math.hypot(mouseX - canvasPanStartX, mouseY - canvasPanStartY) >= 4.0) {
				lastBackgroundClickNanos = 0L;
			}
			panX += mouseX - lastMouseX;
			panY += mouseY - lastMouseY;
			lastMouseX = mouseX;
			lastMouseY = mouseY;
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (mouseX < SIDEBAR_WIDTH) {
			if (mouseY >= SIDEBAR_LIST_TOP && mouseY < height - CANVAS_BOTTOM) {
				var visibleRows = Math.max(1, (height - CANVAS_BOTTOM - 8 - SIDEBAR_LIST_TOP) / SIDEBAR_ROW_HEIGHT);
				var maxScroll = Math.max(0, document.getDefinitionIds().size() - visibleRows);
				sidebarScroll = Math.max(0, Math.min(maxScroll, sidebarScroll - (int) Math.signum(amount)));
				return true;
			}
			return false;
		}
		if (!inCanvas(mouseX, mouseY)) {
			return false;
		}
		var previousScale = scale;
		scale = Math.max(0.35, Math.min(3.0, scale * Math.pow(1.15, amount)));
		var factor = scale / previousScale;
		var centerX = canvasCenterX();
		var centerY = canvasCenterY();
		panX = mouseX - centerX - (mouseX - centerX - panX) * factor;
		panY = mouseY - centerY - (mouseY - centerY - panY) * factor;
		return true;
	}

	private boolean nudgeSelectedSkills(int deltaX, int deltaY) {
		if (selectedSkills.isEmpty() || connectionMode || draggingSkill != null || skillDragHistoryActive
				|| pendingShiftClickSkill != null || selectingSkills || selectionHistoryActive || draggingCanvas) {
			return false;
		}
		var skillIds = getSelectedSkillIdsSnapshot();
		if (skillIds.isEmpty()) {
			return false;
		}
		document.beginUndoableEdit();
		try {
			for (var skillId : skillIds) {
				document.moveSkill(skillId, document.getSkillX(skillId) + deltaX,
						document.getSkillY(skillId) + deltaY);
			}
		} finally {
			document.endUndoableEdit();
		}
		status = "已移动选中技能实例";
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_F8) {
			EditorRenderDiagnostics.toggle();
			return true;
		}
		if (contextMenu != null) {
			if (keyCode == GLFW.GLFW_KEY_ESCAPE) dismissContextMenu();
			return true;
		}
		if (EditorHistoryShortcuts.hasControlModifier(modifiers)) {
			if (keyCode == GLFW.GLFW_KEY_S) {
				saveOnlyFromExternalUi();
				return true;
			}
			if (keyCode == GLFW.GLFW_KEY_C) {
				copySelectedSkills();
				return true;
			}
			if (keyCode == GLFW.GLFW_KEY_V) {
				pasteCopiedSkills();
				return true;
			}
		}
		var historyCommand = EditorHistoryShortcuts.commandFor(keyCode, modifiers);
		if (historyCommand != EditorHistoryShortcuts.Command.NONE) {
			applyHistoryCommand(historyCommand);
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			close();
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
			confirmDeleteSelectedSkills();
			return true;
		}
		if (!EditorHistoryShortcuts.hasControlModifier(modifiers)) {
			var moved = switch (keyCode) {
				case GLFW.GLFW_KEY_LEFT -> nudgeSelectedSkills(-1, 0);
				case GLFW.GLFW_KEY_RIGHT -> nudgeSelectedSkills(1, 0);
				case GLFW.GLFW_KEY_UP -> nudgeSelectedSkills(0, -1);
				case GLFW.GLFW_KEY_DOWN -> nudgeSelectedSkills(0, 1);
				default -> false;
			};
			if (moved) return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	private record ClipboardSkill(String sourceId, JsonObject data, String definitionId, JsonObject definition) { }
	private record PreparedClipboardSkill(ClipboardSkill skill, String definitionId) { }
	private enum ContextMenuTarget { DEFINITION, SKILLS }
	private record ContextMenu(ContextMenuTarget target, String definitionId, String skillId,
			List<String> skillIds, double x, double y) { }

	private static Identifier identifier(String value) {
		try {
			return Identifier.tryParse(value);
		} catch (RuntimeException ignored) {
			return null;
		}
	}

	private static String stringAt(JsonObject object, String key, String fallback) {
		return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : fallback;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
