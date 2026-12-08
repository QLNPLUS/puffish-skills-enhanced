package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.puffish.skillsenhanced.editor.EditorDocument;
import org.lwjgl.glfw.GLFW;

/** Edits a placed skill instance or a reusable skill definition from the library. */
public final class SkillPropertiesScreen extends Screen implements EditorHistoryContext {
	private enum Tab { INSTANCE, DEFINITION }

	private final EditorDocument document;
	private final SkillsEditorScreen parent;
	private final Screen returnScreen;
	private final boolean nodeMode;
	private String skillId;
	private String definitionId;
	private Tab activeTab;
	private TextFieldWidget skillIdField;
	private TextFieldWidget xField;
	private TextFieldWidget yField;
	private String skillDefinitionSelection;
	private TextFieldWidget definitionIdField;
	private TextFieldWidget titleField;
	private TextFieldWidget descriptionField;
	private TextFieldWidget iconField;
	private TextFieldWidget sizeField;
	private TextFieldWidget costField;
	private TextFieldWidget requiredSkillsField;
	private TextFieldWidget requiredPointsField;
	private TextFieldWidget requiredSpentPointsField;
	private TextFieldWidget requiredExclusionsField;
	private String iconType;
	private boolean isRoot;
	private boolean deleteDefinitionArmed;
	private String error = "";

	public SkillPropertiesScreen(EditorDocument document, String skillId, SkillsEditorScreen parent) {
		this(document, skillId, document.getSkillDefinitionId(skillId), parent, parent, true, Tab.INSTANCE);
	}

	public SkillPropertiesScreen(EditorDocument document, String skillId, SkillsEditorScreen parent, Screen returnScreen) {
		this(document, skillId, document.getSkillDefinitionId(skillId), parent, returnScreen, true, Tab.INSTANCE);
	}

	private SkillPropertiesScreen(EditorDocument document, String skillId, String definitionId,
			SkillsEditorScreen parent, Screen returnScreen, boolean nodeMode, Tab initialTab) {
		super(EditorLanguage.text("技能属性"));
		this.document = document;
		this.skillId = skillId;
		this.definitionId = definitionId;
		this.parent = parent;
		this.returnScreen = returnScreen;
		this.nodeMode = nodeMode;
		this.activeTab = initialTab;
		this.iconType = document.getIconTypeByDefinitionId(definitionId);
		this.isRoot = nodeMode && document.isRootSkill(skillId);
	}

	public static SkillPropertiesScreen forDefinition(EditorDocument document, String definitionId, SkillsEditorScreen parent) {
		return forDefinition(document, definitionId, parent, parent);
	}

	public static SkillPropertiesScreen forDefinition(EditorDocument document, String definitionId,
			SkillsEditorScreen parent, Screen returnScreen) {
		return new SkillPropertiesScreen(document, null, definitionId, parent, returnScreen, false, Tab.DEFINITION);
	}

	@Override
	protected void init() {
		clearChildren();
		var left = width / 2 - 150;
		var fieldX = left + 112;
		if (nodeMode) {
			addDrawableChild(ButtonWidget.builder(EditorLanguage.text(activeTab == Tab.INSTANCE ? "实例设置 ·" : "实例设置"),
					button -> switchTab(Tab.INSTANCE)).dimensions(left, 48, 120, 20).build());
			addDrawableChild(ButtonWidget.builder(EditorLanguage.text(activeTab == Tab.DEFINITION ? "定义设置 ·" : "定义设置"),
					button -> switchTab(Tab.DEFINITION)).dimensions(left + 130, 48, 120, 20).build());
		}
		if (activeTab == Tab.INSTANCE && nodeMode) {
			initInstanceTab(left, fieldX);
		} else {
			initDefinitionTab(left, fieldX);
		}
	}

	private void initInstanceTab(int left, int fieldX) {
		skillIdField = addDrawableChild(field(fieldX, 76, 164, skillId));
		xField = addDrawableChild(field(fieldX, 102, 164, Integer.toString(document.getSkillX(skillId))));
		yField = addDrawableChild(field(fieldX, 128, 164, Integer.toString(document.getSkillY(skillId))));
		var definitionIds = document.getDefinitionIds();
		skillDefinitionSelection = document.getSkillDefinitionId(skillId);
		var definitionSelector = ButtonWidget.builder(
				EditorLanguage.text("引用定义: " + skillDefinitionSelection), button -> {
					if (definitionIds.isEmpty()) return;
					var selectedIndex = definitionIds.indexOf(skillDefinitionSelection);
					skillDefinitionSelection = definitionIds.get((selectedIndex + 1) % definitionIds.size());
					button.setMessage(EditorLanguage.text("引用定义: " + skillDefinitionSelection));
				}).dimensions(fieldX, 154, 164, 20).build();
		if (definitionIds.isEmpty()) definitionSelector.active = false;
		addDrawableChild(definitionSelector);
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text(isRoot ? "根技能: 是" : "根技能: 否"), button -> {
			isRoot = !isRoot;
			button.setMessage(EditorLanguage.text(isRoot ? "根技能: 是" : "根技能: 否"));
		}).dimensions(left, 182, 250, 20).build());
		if (parent.getSelectedSkillCount() > 1) {
			var selectedCount = parent.getSelectedSkillCount();
			addDrawableChild(ButtonWidget.builder(EditorLanguage.text("将定义应用到选中 " + selectedCount + " 个实例"), button -> {
				if (parent.applyDefinitionToSelectedSkills(skillDefinitionSelection)) error = "";
			}).dimensions(left, 208, 250, 20).build());
		}
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("复制技能实例"), button -> duplicateSkill())
				.dimensions(left, 238, 120, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("删除实例"), button -> parent.requestDeleteSkillInstance(skillId, this))
				.dimensions(left + 130, 238, 120, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("保存实例设置"), button -> save())
				.dimensions(left, 270, 120, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("返回技能树"), button -> returnToParent())
				.dimensions(left + 130, 270, 120, 20).build());
	}

	private void initDefinitionTab(int left, int fieldX) {
		definitionIdField = addDrawableChild(field(fieldX, 76, 164, definitionId));
		titleField = addDrawableChild(field(fieldX, 102, 164,
				document.getDefinitionStringById(definitionId, "title", definitionId)));
		descriptionField = addDrawableChild(field(fieldX, 128, 164,
				document.getDefinitionStringById(definitionId, "description", "")));
		iconField = addDrawableChild(field(fieldX, 154, 164, document.getIconValueByDefinitionId(definitionId)));
		updateIconSuggestion();
		sizeField = addDrawableChild(field(fieldX, 206, 164,
				Float.toString(document.getDefinitionFloatById(definitionId, "size", 1f))));
		costField = addDrawableChild(field(fieldX, 232, 164,
				Integer.toString(document.getDefinitionIntById(definitionId, "cost", 1))));
		requiredSkillsField = addDrawableChild(field(fieldX, 258, 164,
				Integer.toString(document.getDefinitionIntById(definitionId, "required_skills", 1))));
		requiredPointsField = addDrawableChild(field(fieldX, 284, 164,
				Integer.toString(document.getDefinitionIntById(definitionId, "required_points", 0))));
		requiredSpentPointsField = addDrawableChild(field(fieldX, 310, 164,
				Integer.toString(document.getDefinitionIntById(definitionId, "required_spent_points", 0))));
		requiredExclusionsField = addDrawableChild(field(fieldX, 336, 164,
				Integer.toString(document.getDefinitionIntById(definitionId, "required_exclusions", 0))));

		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("图标类型: " + iconType), button -> {
			iconType = switch (iconType) {
				case "item" -> "effect";
				case "effect" -> "texture";
				default -> "item";
			};
			button.setMessage(EditorLanguage.text("图标类型: " + iconType));
			updateIconSuggestion();
		}).dimensions(left, 154, 106, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("边框与状态纹理…"), button -> {
			if (client != null && applyDefinitionProperties()) {
				EditorOverlayNavigation.open(client, this, new SkillFrameScreen(document, definitionId, this));
			}
		}).dimensions(left, 180, 250, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("奖励编辑… (" + document.getRewardsByDefinitionId(definitionId).size() + ")"), button -> {
			if (client != null && applyDefinitionProperties()) {
				EditorOverlayNavigation.open(client, this, new SkillRewardsScreen(document, definitionId, this));
			}
		}).dimensions(left, 362, 250, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("保存定义设置"), button -> save())
				.dimensions(left, 390, 80, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("返回技能树"), button -> returnToParent())
				.dimensions(left + 85, 390, 80, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text(deleteDefinitionArmed ? "确认删除" : "删除定义"), button -> {
			if (!deleteDefinitionArmed) {
				deleteDefinitionArmed = true;
				button.setMessage(EditorLanguage.text("确认删除"));
				parent.setStatus("再次点击将删除定义及其 " + document.getDefinitionUseCount(definitionId) + " 个技能实例");
			} else {
				var removedInstances = 0;
				document.beginUndoableEdit();
				try {
					removedInstances = document.removeDefinition(definitionId);
					parent.reconcileSelectionWithDocument();
				} finally {
					document.endUndoableEdit();
				}
				parent.setStatus("已删除技能定义 " + definitionId + "，同时删除了 " + removedInstances + " 个技能实例");
				returnToParent();
			}
		}).dimensions(left + 170, 390, 80, 20).build());
	}

	private void updateIconSuggestion() {
		iconField.setSuggestion(iconType.equals("texture") ? "namespace:textures/gui/skill_icon.png" : "");
	}

	private TextFieldWidget field(int x, int y, int width, String value) {
		var field = new TextFieldWidget(textRenderer, x, y, width, 20, EditorLanguage.text(""));
		field.setMaxLength(2048);
		field.setText(value);
		return field;
	}

	private void save() {
		if (applyCurrentTab()) {
			parent.setStatus(activeTab == Tab.INSTANCE ? "已更新技能实例 " + skillId : "已更新技能定义 " + definitionId);
			returnToParent();
		}
	}

	private void switchTab(Tab target) {
		if (activeTab == target || !applyCurrentTab()) {
			return;
		}
		activeTab = target;
		error = "";
		init();
	}

	private boolean applyCurrentTab() {
		return activeTab == Tab.INSTANCE && nodeMode ? applyInstanceProperties() : applyDefinitionProperties();
	}

	private boolean applyInstanceProperties() {
		try {
			var x = Integer.parseInt(xField.getText().trim());
			var y = Integer.parseInt(yField.getText().trim());
			var targetDefinition = skillDefinitionSelection;
			if (!document.getDefinitions().has(targetDefinition)) {
				throw new IllegalArgumentException("技能定义不存在：" + targetDefinition);
			}
			var previousId = skillId;
			document.beginUndoableEdit();
			try {
				skillId = document.renameSkill(previousId, skillIdField.getText());
				parent.onSkillRenamed(previousId, skillId);
				document.moveSkill(skillId, x, y);
				document.setRoot(skillId, isRoot);
				document.setSkillDefinition(skillId, targetDefinition);
			} finally {
				document.endUndoableEdit();
			}
			definitionId = targetDefinition;
			iconType = document.getIconTypeByDefinitionId(definitionId);
			skillIdField.setText(skillId);
			error = "";
			return true;
		} catch (NumberFormatException exception) {
			error = "X 和 Y 坐标必须是整数";
			parent.setStatus(error);
			return false;
		} catch (IllegalArgumentException exception) {
			error = exception.getMessage();
			parent.setStatus(error);
			return false;
		}
	}

	private boolean applyDefinitionProperties() {
		try {
			var size = Float.parseFloat(sizeField.getText());
			var cost = Integer.parseInt(costField.getText());
			var requiredSkills = Integer.parseInt(requiredSkillsField.getText());
			var requiredPoints = Integer.parseInt(requiredPointsField.getText());
			var requiredPointsSpent = Integer.parseInt(requiredSpentPointsField.getText());
			var requiredExclusions = Integer.parseInt(requiredExclusionsField.getText());
			if (!Float.isFinite(size) || size < 0 || cost < 0 || requiredSkills < 0
					|| requiredPoints < 0 || requiredPointsSpent < 0 || requiredExclusions < 0) {
				throw new NumberFormatException("out of range");
			}
			var previousId = definitionId;
			definitionId = document.renameDefinition(previousId, definitionIdField.getText());
			parent.onDefinitionRenamed(previousId, definitionId);
			definitionIdField.setText(definitionId);
			document.setDefinitionPropertiesById(
					definitionId,
					titleField.getText(),
					descriptionField.getText(),
					iconType,
					iconField.getText(),
					document.getFrameByDefinitionId(definitionId),
					size,
					cost,
					requiredSkills,
					requiredPoints,
					requiredPointsSpent,
					requiredExclusions
			);
			error = "";
			return true;
		} catch (NumberFormatException exception) {
			error = "size 须为有限的非负数；技能门槛和花费须为非负整数";
			parent.setStatus(error);
			return false;
		} catch (IllegalArgumentException exception) {
			error = exception.getMessage();
			parent.setStatus(error);
			return false;
		}
	}

	private void duplicateSkill() {
		if (!applyInstanceProperties()) {
			return;
		}
		var duplicateId = document.duplicateSkill(skillId,
				document.getSkillX(skillId) + 32, document.getSkillY(skillId) + 32);
		if (duplicateId == null) {
			parent.setStatus("复制失败：找不到技能定义");
		} else {
			parent.setStatus("已复制技能实例 " + skillId + " → " + duplicateId + "（共用定义）");
		}
		returnToParent();
	}

	private void returnToParent() {
		if (client != null) {
			client.setScreen(returnScreen);
		}
	}

	@Override public EditorDocument historyDocument() { return document; }
	@Override public SkillsEditorScreen historyCanvas() { return parent; }
	@Override public Screen historyRootScreen() { return returnScreen; }

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		document.beginUndoableEdit();
		try {
			return super.mouseClicked(mouseX, mouseY, button);
		} finally {
			document.endUndoableEdit();
		}
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (EditorHistoryShortcuts.handleKeyPress(this, keyCode, modifiers)) return true;
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			returnToParent();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(returnScreen, context, mouseX, mouseY, delta, width, height);
		var left = width / 2 - 162;
		context.fill(left, 24, left + 324, 454, 0xff202630);
		context.drawCenteredTextWithShadow(textRenderer,
				EditorLanguage.text(activeTab == Tab.INSTANCE && nodeMode
						? "技能实例设置：" + skillId : "技能定义设置：" + definitionId), width / 2, 31, 0xffffffff);
		if (activeTab == Tab.INSTANCE && nodeMode) {
			label(context, "实例 ID", 83);
			label(context, "X 坐标", 109);
			label(context, "Y 坐标", 135);
			label(context, "引用定义 ID", 161);
			context.drawTextWithShadow(textRenderer, EditorLanguage.text("点击引用定义按钮切换已有定义；批选时可应用到所有选中实例"),
					width / 2 - 150, 300, 0xffaeb7c2);
			context.drawTextWithShadow(textRenderer, EditorLanguage.text("坐标为整数；按住 Shift 拖动可取消 16 格吸附"),
					width / 2 - 150, 310, 0xffaeb7c2);
		} else {
			label(context, "定义 ID", 83);
			label(context, "标题", 109);
			label(context, "说明", 135);
			label(context, iconType.equals("item") ? "物品" : iconType.equals("effect") ? "效果" : "纹理", 161);
			label(context, "原生 size", 213);
			label(context, "花费", 239);
			label(context, "需要技能数", 265);
			label(context, "需要点数", 291);
			label(context, "需要已花点数", 317);
			label(context, "需要排斥数", 343);
			context.drawTextWithShadow(textRenderer, EditorLanguage.text("定义改名会同步更新所有技能实例的 definition 引用"),
					width / 2 - 150, 426, 0xffaeb7c2);
		}
		if (!error.isBlank()) {
			context.drawTextWithShadow(textRenderer, EditorLanguage.text(error), left + 12, 444, 0xffff7777);
		} else if (activeTab == Tab.DEFINITION) {
			context.drawTextWithShadow(textRenderer, EditorLanguage.text("Pufferfish 原生 size 同时缩放边框与图标"), left + 12, 442, 0xffaeb7c2);
		}
		super.render(context, mouseX, mouseY, delta);
	}

	private void label(DrawContext context, String label, int y) {
		context.drawTextWithShadow(textRenderer, EditorLanguage.text(label), width / 2 - 150, y, 0xffe2e6ea);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
