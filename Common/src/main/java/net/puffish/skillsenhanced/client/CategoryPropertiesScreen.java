package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.puffish.skillsenhanced.editor.EditorDocument;
import org.lwjgl.glfw.GLFW;

public final class CategoryPropertiesScreen extends Screen implements EditorHistoryContext {
	private final EditorDocument document;
	private final SkillsEditorScreen parent;
	private final Screen returnScreen;
	private EditBox titleField;
	private EditBox descriptionField;
	private EditBox iconField;
	private EditBox backgroundField;
	private EditBox backgroundWidthField;
	private EditBox backgroundHeightField;
	private EditBox pointsField;
	private EditBox pointLimitField;
	private String iconType;
	private String backgroundPosition;
	private boolean customBackground;
	private boolean unlockedByDefault;
	private boolean exclusiveRoot;
	private boolean eraseOnDeath;
	private boolean deleteArmed;

	public CategoryPropertiesScreen(EditorDocument document, SkillsEditorScreen parent) {
		this(document, parent, parent);
	}

	public CategoryPropertiesScreen(EditorDocument document, SkillsEditorScreen parent, Screen returnScreen) {
		super(EditorLanguage.text("分类设置"));
		this.document = document;
		this.parent = parent;
		this.returnScreen = returnScreen;
		this.iconType = document.getCategoryIconType();
		this.customBackground = document.isCustomBackground();
		this.backgroundPosition = document.getCategoryBackgroundPosition();
		this.unlockedByDefault = document.getCategoryBoolean("unlocked_by_default", true);
		this.exclusiveRoot = document.getCategoryBoolean("exclusive_root", false);
		this.eraseOnDeath = document.getCategoryBoolean("erase_on_death", false);
	}

	@Override
	protected void init() {
		var left = width / 2 - 130;
		var fieldX = left + 108;
		titleField = addRenderableWidget(field(fieldX, 52, 152, document.getCategoryString("title", document.getCategoryId())));
		descriptionField = addRenderableWidget(field(fieldX, 78, 152, document.getCategoryString("description", "")));
		iconField = addRenderableWidget(field(fieldX, 104, 152, document.getCategoryIconValue()));
		updateIconSuggestion();
		backgroundField = addRenderableWidget(field(fieldX, 156, 152,
				document.getCategoryBackgroundTexture("minecraft:textures/gui/advancements/backgrounds/stone.png")));
		backgroundField.setSuggestion("namespace:textures/gui/category_background.png");
		backgroundWidthField = addRenderableWidget(field(fieldX, 212, 68, Integer.toString(document.getCategoryBackgroundWidth())));
		backgroundHeightField = addRenderableWidget(field(fieldX + 78, 212, 68, Integer.toString(document.getCategoryBackgroundHeight())));
		pointsField = addRenderableWidget(field(fieldX, 238, 152, Integer.toString(document.getCategoryInt("starting_points", 0))));
		pointLimitField = addRenderableWidget(field(fieldX, 264, 152, document.getCategoryString("spent_points_limit", "")));
		backgroundWidthField.setEditable(customBackground);
		backgroundHeightField.setEditable(customBackground);

		addRenderableWidget(Button.builder(EditorLanguage.text("图标类型: " + iconType), button -> {
			iconType = switch (iconType) {
				case "item" -> "effect";
				case "effect" -> "texture";
				default -> "item";
			};
			button.setMessage(EditorLanguage.text("图标类型: " + iconType));
			updateIconSuggestion();
		}).bounds(left, 104, 102, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text(customBackground ? "背景格式: 自定义" : "背景格式: 原版平铺"), button -> {
			customBackground = !customBackground;
			backgroundWidthField.setEditable(customBackground);
			backgroundHeightField.setEditable(customBackground);
			button.setMessage(EditorLanguage.text(customBackground ? "背景格式: 自定义" : "背景格式: 原版平铺"));
		}).bounds(left, 130, 102, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("背景定位: " + positionLabel(backgroundPosition)), button -> {
			backgroundPosition = switch (backgroundPosition) {
				case "none" -> "tile";
				case "tile" -> "fill";
				case "fill" -> "fill_width";
				case "fill_width" -> "fill_height";
				default -> "none";
			};
			button.setMessage(EditorLanguage.text("背景定位: " + positionLabel(backgroundPosition)));
		}).bounds(left, 178, 194, 20).build());
		addToggle(left, 290, "默认解锁", unlockedByDefault, value -> unlockedByDefault = value);
		addToggle(left, 316, "根技能互斥", exclusiveRoot, value -> exclusiveRoot = value);
		addToggle(left, 342, "死亡时清空", eraseOnDeath, value -> eraseOnDeath = value);
		addRenderableWidget(Button.builder(EditorLanguage.text(experienceButtonLabel()), button -> openExperience())
				.bounds(left, 368, 194, 20).build());
		if (!document.isDraft()) {
			addRenderableWidget(Button.builder(EditorLanguage.text(deleteArmed ? "确认删除" : "删除分类"), button -> {
				if (!deleteArmed) {
					deleteArmed = true;
					button.setMessage(EditorLanguage.text("确认删除"));
				} else {
					deleteCategory();
				}
			}).bounds(left, 398, 92, 20).build());
		}
		addRenderableWidget(Button.builder(EditorLanguage.text("保存设置"), button -> save())
				.bounds(left + 98, 398, 74, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("返回"), button -> returnToParent())
				.bounds(left + 178, 398, 58, 20).build());
	}

	private void updateIconSuggestion() {
		iconField.setSuggestion(iconType.equals("texture") ? "namespace:textures/gui/category_icon.png" : "");
	}

	private String experienceButtonLabel() {
		return document.hasExperienceConfig() ? "经验设置… (已启用)" : "配置经验… (未启用)";
	}

	private void openExperience() {
		if (document.hasExchangeConfig() && !document.hasExperienceConfig()) {
			parent.setStatus("此分类已有 exchange.json；Pufferfish 的经验与兑换配置不能同时启用");
			return;
		}
		if (applyCategoryProperties() && minecraft != null) {
			EditorOverlayNavigation.open(minecraft, this, new ExperiencePropertiesScreen(document, this));
		}
	}

	private String positionLabel(String position) {
		return switch (position) {
			case "tile" -> "平铺";
			case "fill" -> "覆盖";
			case "fill_width" -> "填充宽度";
			case "fill_height" -> "填充高度";
			default -> "原始尺寸";
		};
	}

	private interface BooleanSetter {
		void set(boolean value);
	}

	private void addToggle(int x, int y, String label, boolean initial, BooleanSetter setter) {
		var state = new boolean[]{initial};
		addRenderableWidget(Button.builder(EditorLanguage.text(label + ": " + onOff(initial)), button -> {
			state[0] = !state[0];
			setter.set(state[0]);
			button.setMessage(EditorLanguage.text(label + ": " + onOff(state[0])));
		}).bounds(x, y, 194, 20).build());
	}

	private String onOff(boolean value) {
		return value ? "是" : "否";
	}

	private EditBox field(int x, int y, int width, String value) {
		var field = new EditBox(font, x, y, width, 20, EditorLanguage.text(""));
		field.setMaxLength(2048);
		field.setValue(value);
		return field;
	}

	private void save() {
		if (applyCategoryProperties()) {
			returnToParent();
		}
	}

	private void deleteCategory() {
		if (applyCategoryProperties()) {
			parent.requestBeforeLeaving(parent::deleteCurrentCategory);
		}
	}

	private boolean applyCategoryProperties() {
		try {
			var points = Integer.parseInt(pointsField.getValue());
			var backgroundWidth = Integer.parseInt(backgroundWidthField.getValue());
			var backgroundHeight = Integer.parseInt(backgroundHeightField.getValue());
			if (points < 0 || backgroundWidth <= 0 || backgroundHeight <= 0) {
				throw new NumberFormatException("out of range");
			}
			if (!pointLimitField.getValue().isBlank() && Integer.parseInt(pointLimitField.getValue()) < 0) {
				throw new NumberFormatException("negative limit");
			}
			document.setCategoryProperties(
					titleField.getValue(),
					descriptionField.getValue(),
					iconType,
					iconField.getValue(),
					customBackground,
					backgroundField.getValue(),
					backgroundPosition,
					backgroundWidth,
					backgroundHeight,
					points,
					unlockedByDefault,
					exclusiveRoot,
					pointLimitField.getValue(),
					eraseOnDeath
			);
			parent.setStatus("已更新分类设置");
			return true;
		} catch (NumberFormatException exception) {
			parent.setStatus("点数及背景尺寸需为有效整数；纹理尺寸需大于 0");
			return false;
		}
	}

	private void returnToParent() {
		if (minecraft != null) {
			minecraft.setScreen(returnScreen);
		}
	}

	@Override public EditorDocument historyDocument() { return document; }
	@Override public SkillsEditorScreen historyCanvas() { return parent; }
	@Override public Screen historyRootScreen() { return returnScreen; }

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubled) {
		document.beginUndoableEdit();
		try {
			return super.mouseClicked(event, doubled);
		} finally {
			document.endUndoableEdit();
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (EditorHistoryShortcuts.handleKeyPress(this, event.key(), event.modifiers())) return true;
		if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
			returnToParent();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(returnScreen, context, mouseX, mouseY, delta, width, height);
		context.fill(width / 2 - 142, 30, width / 2 + 142, 432, 0xff202630);
		UiDraw.centeredText(context, font, EditorLanguage.text("分类设置："
				+ document.getNamespace() + ":" + document.getCategoryId()), width / 2, 36, 0xffffffff);
		label(context, "标题", 57);
		label(context, "说明", 83);
		label(context, "分类图标 ID", 109);
		label(context, "背景纹理 ID", 161);
		UiDraw.text(context, font, EditorLanguage.text("宽"), width / 2 - 22, 201, 0xffe2e6ea);
		UiDraw.text(context, font, EditorLanguage.text("高"), width / 2 + 56, 201, 0xffe2e6ea);
		label(context, "起始点数", 243);
		label(context, "点数上限", 269);
		UiDraw.text(context, font, EditorLanguage.text("experience.json 可设置等级曲线、上限、来源和死亡重置"), width / 2 - 130, 428, 0xffaeb7c2);
		super.extractRenderState(context, mouseX, mouseY, delta);
	}

	private void label(GuiGraphicsExtractor context, String label, int y) {
		UiDraw.text(context, font, EditorLanguage.text(label), width / 2 - 130, y, 0xffe2e6ea);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
