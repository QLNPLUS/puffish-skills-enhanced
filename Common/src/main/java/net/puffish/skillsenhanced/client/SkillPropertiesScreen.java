package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.puffish.skillsenhanced.editor.EditorDocument;

/** Form editor opened from a node's right-click action. */
public final class SkillPropertiesScreen extends Screen {
	private final EditorDocument document;
	private final String skillId;
	private final SkillsEditorScreen parent;
	private TextFieldWidget titleField;
	private TextFieldWidget descriptionField;
	private TextFieldWidget iconField;
	private TextFieldWidget costField;
	private TextFieldWidget requiredSkillsField;
	private TextFieldWidget requiredPointsField;
	private TextFieldWidget unlockCommandField;
	private TextFieldWidget lockCommandField;
	private String iconType;
	private String frame;
	private boolean isRoot;
	private boolean deleteArmed;

	public SkillPropertiesScreen(EditorDocument document, String skillId, SkillsEditorScreen parent) {
		super(Text.literal("技能属性"));
		this.document = document;
		this.skillId = skillId;
		this.parent = parent;
		this.iconType = document.getIconType(skillId);
		this.frame = document.getDefinitionString(skillId, "frame", "task");
		this.isRoot = document.isRootSkill(skillId);
	}

	@Override
	protected void init() {
		var left = width / 2 - 130;
		var fieldX = left + 108;
		titleField = addDrawableChild(field("标题", fieldX, 50, 152, document.getDefinitionString(skillId, "title", skillId)));
		descriptionField = addDrawableChild(field("说明", fieldX, 76, 152, document.getDefinitionString(skillId, "description", "")));
		iconField = addDrawableChild(field("图标 ID", fieldX, 102, 152, document.getIconValue(skillId)));
		costField = addDrawableChild(field("点数花费", fieldX, 154, 152, Integer.toString(document.getDefinitionInt(skillId, "cost", 1))));
		requiredSkillsField = addDrawableChild(field("需要连线技能", fieldX, 180, 152, Integer.toString(document.getDefinitionInt(skillId, "required_skills", 1))));
		requiredPointsField = addDrawableChild(field("需要已获点数", fieldX, 206, 152, Integer.toString(document.getDefinitionInt(skillId, "required_points", 0))));
		unlockCommandField = addDrawableChild(field("解锁命令", fieldX, 258, 152, document.getRewardCommand(skillId, "unlock_command")));
		lockCommandField = addDrawableChild(field("锁定命令", fieldX, 284, 152, document.getRewardCommand(skillId, "lock_command")));

		addDrawableChild(ButtonWidget.builder(Text.literal("图标类型: " + iconType), button -> {
			iconType = switch (iconType) {
				case "item" -> "effect";
				case "effect" -> "texture";
				default -> "item";
			};
			button.setMessage(Text.literal("图标类型: " + iconType));
		}).dimensions(left, 102, 102, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("边框: " + frame), button -> {
			frame = switch (frame) {
				case "task" -> "goal";
				case "goal" -> "challenge";
				default -> "task";
			};
			button.setMessage(Text.literal("边框: " + frame));
		}).dimensions(left, 128, 260, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal(isRoot ? "根技能: 是" : "根技能: 否"), button -> {
			isRoot = !isRoot;
			button.setMessage(Text.literal(isRoot ? "根技能: 是" : "根技能: 否"));
		}).dimensions(left, 232, 260, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("保存属性"), button -> save())
				.dimensions(left, 318, 122, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("返回"), button -> returnToParent())
				.dimensions(left + 132, 318, 62, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal(deleteArmed ? "再次点击确认删除" : "删除技能"), button -> {
			if (!deleteArmed) {
				deleteArmed = true;
				button.setMessage(Text.literal("再次点击确认删除"));
			} else {
				document.removeSkill(skillId);
				parent.setStatus("已删除技能 " + skillId);
				returnToParent();
			}
		}).dimensions(left, 344, 194, 20).build());
	}

	private TextFieldWidget field(String label, int x, int y, int width, String value) {
		var field = new TextFieldWidget(textRenderer, x, y, width, 20, Text.literal(label));
		field.setMaxLength(2048);
		field.setText(value);
		return field;
	}

	private void save() {
		try {
			var cost = Integer.parseInt(costField.getText());
			var requiredSkills = Integer.parseInt(requiredSkillsField.getText());
			var requiredPoints = Integer.parseInt(requiredPointsField.getText());
			if (cost < 0 || requiredSkills < 0 || requiredPoints < 0) {
				throw new NumberFormatException("negative");
			}
			document.setDefinitionProperties(
					skillId,
					titleField.getText(),
					descriptionField.getText(),
					iconType,
					iconField.getText(),
					frame,
					cost,
					requiredSkills,
					requiredPoints,
					unlockCommandField.getText(),
					lockCommandField.getText()
			);
			document.setRoot(skillId, isRoot);
			parent.setStatus("已更新技能 " + skillId);
			returnToParent();
		} catch (NumberFormatException exception) {
			parent.setStatus("花费和门槛必须为非负整数");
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
		context.fill(width / 2 - 142, 30, width / 2 + 142, 372, 0xff202630);
		context.drawCenteredTextWithShadow(textRenderer, Text.literal("技能属性：" + skillId), width / 2, 36, 0xffffffff);
		drawLabel(context, "标题", 0, 55);
		drawLabel(context, "说明", 0, 81);
		drawLabel(context, "图标 ID", 0, 107);
		drawLabel(context, iconType.equals("item") ? "物品" : iconType.equals("effect") ? "效果" : "纹理", 0, 107);
		drawLabel(context, "边框", 0, 133);
		drawLabel(context, "花费", 0, 159);
		drawLabel(context, "需要技能数", 0, 185);
		drawLabel(context, "需要点数", 0, 211);
		drawLabel(context, "根技能", 0, 237);
		drawLabel(context, "解锁奖励命令", 0, 263);
		drawLabel(context, "锁定奖励命令", 0, 289);
		super.render(context, mouseX, mouseY, delta);
	}

	private void drawLabel(DrawContext context, String label, int ignoredX, int y) {
		context.drawTextWithShadow(textRenderer, Text.literal(label), width / 2 - 130, y, 0xffe2e6ea);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
