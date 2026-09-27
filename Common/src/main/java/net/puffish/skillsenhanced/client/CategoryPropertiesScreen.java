package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.puffish.skillsenhanced.editor.EditorDocument;

public final class CategoryPropertiesScreen extends Screen {
	private final EditorDocument document;
	private final SkillsEditorScreen parent;
	private TextFieldWidget titleField;
	private TextFieldWidget descriptionField;
	private TextFieldWidget iconField;
	private TextFieldWidget backgroundField;
	private TextFieldWidget pointsField;
	private TextFieldWidget pointLimitField;
	private String iconType;
	private boolean unlockedByDefault;
	private boolean exclusiveRoot;
	private boolean eraseOnDeath;

	public CategoryPropertiesScreen(EditorDocument document, SkillsEditorScreen parent) {
		super(Text.literal("分类设置"));
		this.document = document;
		this.parent = parent;
		this.iconType = document.getCategoryIconType();
		this.unlockedByDefault = document.getCategoryBoolean("unlocked_by_default", true);
		this.exclusiveRoot = document.getCategoryBoolean("exclusive_root", false);
		this.eraseOnDeath = document.getCategoryBoolean("erase_on_death", false);
	}

	@Override
	protected void init() {
		var left = width / 2 - 130;
		var x = left + 108;
		titleField = addDrawableChild(field(x, 54, 152, document.getCategoryString("title", document.getCategoryId())));
		descriptionField = addDrawableChild(field(x, 80, 152, document.getCategoryString("description", "")));
		iconField = addDrawableChild(field(x, 106, 152, document.getCategoryIconValue()));
		backgroundField = addDrawableChild(field(x, 158, 152, document.getCategoryString("background", "minecraft:textures/gui/advancements/backgrounds/stone.png")));
		pointsField = addDrawableChild(field(x, 184, 152, Integer.toString(document.getCategoryInt("starting_points", 0))));
		pointLimitField = addDrawableChild(field(x, 210, 152, document.getCategoryString("spent_points_limit", "")));

		addDrawableChild(ButtonWidget.builder(Text.literal("图标类型: " + iconType), button -> {
			iconType = switch (iconType) {
				case "item" -> "effect";
				case "effect" -> "texture";
				default -> "item";
			};
			button.setMessage(Text.literal("图标类型: " + iconType));
		}).dimensions(left, 106, 102, 20).build());
		addToggle(left, 236, "默认解锁", unlockedByDefault, value -> unlockedByDefault = value);
		addToggle(left, 262, "根技能互斥", exclusiveRoot, value -> exclusiveRoot = value);
		addToggle(left, 288, "死亡时清空", eraseOnDeath, value -> eraseOnDeath = value);
		addDrawableChild(ButtonWidget.builder(Text.literal("保存设置"), button -> save())
				.dimensions(left, 324, 126, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("返回"), button -> returnToParent())
				.dimensions(left + 136, 324, 58, 20).build());
	}

	private interface BooleanSetter {
		void set(boolean value);
	}

	private void addToggle(int x, int y, String label, boolean initial, BooleanSetter setter) {
		var state = new boolean[]{initial};
		addDrawableChild(ButtonWidget.builder(Text.literal(label + ": " + onOff(initial)), button -> {
			state[0] = !state[0];
			setter.set(state[0]);
			button.setMessage(Text.literal(label + ": " + onOff(state[0])));
		}).dimensions(x, y, 194, 20).build());
	}

	private String onOff(boolean value) {
		return value ? "是" : "否";
	}

	private TextFieldWidget field(int x, int y, int width, String value) {
		var field = new TextFieldWidget(textRenderer, x, y, width, 20, Text.literal(""));
		field.setMaxLength(2048);
		field.setText(value);
		return field;
	}

	private void save() {
		try {
			var points = Integer.parseInt(pointsField.getText());
			if (points < 0) {
				throw new NumberFormatException("negative");
			}
			if (!pointLimitField.getText().isBlank() && Integer.parseInt(pointLimitField.getText()) < 0) {
				throw new NumberFormatException("negative");
			}
			document.setCategoryProperties(
					titleField.getText(),
					descriptionField.getText(),
					iconType,
					iconField.getText(),
					backgroundField.getText(),
					points,
					unlockedByDefault,
					exclusiveRoot,
					pointLimitField.getText(),
					eraseOnDeath
			);
			parent.setStatus("已更新分类设置");
			returnToParent();
		} catch (NumberFormatException exception) {
			parent.setStatus("点数必须为非负整数；上限可留空表示不限制");
		}
	}

	private void returnToParent() {
		if (client != null) {
			client.setScreen(parent);
		}
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		renderBackground(context);
		context.fill(width / 2 - 142, 30, width / 2 + 142, 354, 0xff202630);
		context.drawCenteredTextWithShadow(textRenderer, Text.literal("分类设置："
				+ document.getNamespace() + ":" + document.getCategoryId()), width / 2, 36, 0xffffffff);
		label(context, "标题", 59);
		label(context, "说明", 85);
		label(context, "图标 ID", 111);
		label(context, "背景纹理 ID", 163);
		label(context, "起始点数", 189);
		label(context, "点数上限", 215);
		super.render(context, mouseX, mouseY, delta);
	}

	private void label(DrawContext context, String label, int y) {
		context.drawTextWithShadow(textRenderer, Text.literal(label), width / 2 - 130, y, 0xffe2e6ea);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
