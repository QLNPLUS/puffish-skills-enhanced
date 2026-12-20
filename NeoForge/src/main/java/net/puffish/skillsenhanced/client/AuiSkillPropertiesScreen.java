package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.gui.screens.Screen;
import net.puffish.skillsenhanced.editor.EditorDocument;

/** AUI editor for a placed skill instance and its reusable definition. */
final class AuiSkillPropertiesScreen extends AuiEditorFormScreen {
	private final EditorDocument editor;
	private final SkillsEditorScreen canvas;
	private final Screen returnScreen;
	private final boolean nodeMode;
	private String skillId;
	private String definitionId;
	private boolean instanceTab = true;
	private String iconType;
	private boolean root;
	private boolean deleteDefinitionArmed;

	AuiSkillPropertiesScreen(EditorDocument editor, String skillId, SkillsEditorScreen canvas, Screen returnScreen, boolean nodeMode) {
		this.editor = editor;
		this.skillId = skillId;
		this.canvas = canvas;
		this.returnScreen = returnScreen;
		setOverlayParent(returnScreen);
		this.nodeMode = nodeMode;
		this.definitionId = nodeMode ? editor.getSkillDefinitionId(skillId) : skillId;
		this.instanceTab = nodeMode;
		this.iconType = editor.getIconTypeByDefinitionId(definitionId);
		this.root = nodeMode && editor.isRootSkill(skillId);
	}

	@Override protected String title() { return nodeMode ? "技能设置 · " + skillId : "技能定义 · " + definitionId; }
	@Override protected int panelWidth() { return nodeMode && instanceTab ? 600 : 1080; }

	@Override
	protected void buildForm(Document page) {
		var content = new StringBuilder();
		if (nodeMode) {
			content.append("<div class=\"button-row\">")
					.append(tabButton("tab-instance", "实例设置", instanceTab))
					.append(tabButton("tab-definition", "定义设置", !instanceTab))
					.append("</div>");
		}
		if (nodeMode && instanceTab) {
			content.append("<div class=\"section-title\">技能实例 · 画布上的节点</div>")
					.append(field("instance-id", "实例 ID", skillId))
					.append(field("instance-x", "X 坐标", Integer.toString(editor.getSkillX(skillId))))
					.append(field("instance-y", "Y 坐标", Integer.toString(editor.getSkillY(skillId))))
					.append(definitionReferenceField())
					.append("<div class=\"button-row\">")
					.append(button("toggle-root", "根技能: " + yesNo(root), "", "root-toggle"))
					.append(button("duplicate", "复制实例", "", ""))
					.append(button("delete", "删除实例", "danger", "delete-skill"))
					.append("</div>");
			if (canvas.getSelectedSkillCount() > 1) {
				content.append("<div class=\"button-row\">")
						.append(button("apply-selected-definition", "将定义应用到选中 "
								+ canvas.getSelectedSkillCount() + " 个实例", "", ""))
						.append("</div>");
			}
			content.append("<p class=\"hint\">实例 ID 在技能树中唯一；复制会创建共用同一技能定义的新节点。输入已有定义 ID 可替换定义而保留坐标与连线。</p>");
		} else {
			content.append("<div class=\"form-columns compact-properties-form\"><div class=\"form-column\"><div class=\"section-title\">技能定义 · 标题和图标</div>")
					.append(field("definition-id", "定义 ID", definitionId))
					.append(field("definition-title", "标题", editor.getDefinitionStringById(definitionId, "title", definitionId)))
					.append(textArea("definition-description", "说明", editor.getDefinitionStringById(definitionId, "description", ""), ""))
					.append(iconField())
					.append("</div><div class=\"form-column\"><div class=\"section-title\">尺寸与解锁门槛</div>")
					.append(field("definition-size", "size", Float.toString(editor.getDefinitionFloatById(definitionId, "size", 1f))))
					.append(field("definition-cost", "花费点数", Integer.toString(editor.getDefinitionIntById(definitionId, "cost", 1))))
					.append(field("definition-required-skills", "所需技能", Integer.toString(editor.getDefinitionIntById(definitionId, "required_skills", 1))))
					.append(field("definition-required-points", "所需点数", Integer.toString(editor.getDefinitionIntById(definitionId, "required_points", 0))))
					.append(field("definition-required-spent", "已花费点数门槛", Integer.toString(editor.getDefinitionIntById(definitionId, "required_spent_points", 0))))
					.append(field("definition-required-exclusions", "排斥门槛", Integer.toString(editor.getDefinitionIntById(definitionId, "required_exclusions", 0))))
					.append("<div class=\"button-row compact\">")
					.append(button("open-frame", "边框与状态纹理…", "", ""))
					.append(button("open-rewards", "奖励编辑… (" + editor.getRewardsByDefinitionId(definitionId).size() + ")", "", ""))
					.append(button("delete-definition", deleteDefinitionArmed ? "再次确认删除定义和引用实例"
							: "删除定义及引用实例 (" + editor.getDefinitionUseCount(definitionId) + ")", "danger", "delete-definition"))
					.append("</div><p class=\"hint\">定义 ID 在本分类中唯一；同一个定义可被多个技能实例引用。删除定义会同时删除引用它的实例和连线。</p></div></div>");
		}
		setContent(page, content.toString());
	}

	private String tabButton(String action, String label, boolean selected) {
		return button(action, label + (selected ? " ·" : ""), selected ? "primary" : "", "");
	}

	private String definitionReferenceField() {
		var html = new StringBuilder("<div class=\"field-row\"><label class=\"field-label\" for=\"instance-definition\">引用定义 ID</label>")
				.append("<input class=\"field-input\" id=\"instance-definition\" type=\"text\" list=\"instance-definition-options\" value=\"")
				.append(escapeHtml(editor.getSkillDefinitionId(skillId))).append("\"></div>")
				.append("<datalist id=\"instance-definition-options\">");
		for (var definitionId : editor.getDefinitionIds()) {
			html.append("<option value=\"").append(escapeHtml(definitionId)).append("\"></option>");
		}
		return html.append("</datalist>").toString();
	}

	private String iconField() {
		return "<div class=\"field-row icon-value-row\"><label class=\"field-label\" for=\"definition-icon\">图标值</label>"
				+ "<input class=\"field-input\" id=\"definition-icon\" type=\"text\" value=\""
				+ escapeHtml(editor.getIconValueByDefinitionId(definitionId)) + "\" placeholder=\""
				+ (iconType.equals("texture") ? "namespace:textures/gui/skill_icon.png" : "")
				+ "\"><button id=\"icon-type\" type=\"button\" data-action=\"cycle-icon\">图标类型: "
				+ escapeHtml(iconType) + "</button><button type=\"button\" data-action=\"browse-icon\">浏览</button></div>";
	}

	private String button(String action, String label, String style, String id) {
		return "<button " + (id.isBlank() ? "" : "id=\"" + escapeHtml(id) + "\" ")
				+ "type=\"button\" data-action=\"" + escapeHtml(action) + "\" class=\"" + escapeHtml(style)
				+ "\">" + escapeHtml(label) + "</button>";
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		switch (action) {
			case "tab-instance" -> switchTab(true, page);
			case "tab-definition" -> switchTab(false, page);
			case "toggle-root" -> {
				root = !root;
				setText(page, "root-toggle", "根技能: " + yesNo(root));
			}
			case "duplicate" -> duplicate(page);
			case "delete" -> delete(page);
			case "apply-selected-definition" -> canvas.applyDefinitionToSelectedSkills(
					value(page, "instance-definition", editor.getSkillDefinitionId(skillId)));
			case "delete-definition" -> deleteDefinition(page);
			case "cycle-icon" -> {
				iconType = switch (iconType) { case "item" -> "effect"; case "effect" -> "texture"; default -> "item"; };
				setText(page, "icon-type", "图标类型: " + iconType);
				var iconField = element(page, "definition-icon");
				if (iconField != null) iconField.setAttribute("placeholder",
						iconType.equals("texture") ? "namespace:textures/gui/skill_icon.png" : "");
			}
			case "browse-icon" -> openIconBrowser(page);
			case "open-frame" -> {
				if (applyDefinition(page)) showScreen(new AuiSkillFrameScreen(editor, definitionId, this));
			}
			case "open-rewards" -> {
				if (applyDefinition(page)) showScreen(new AuiSkillRewardsScreen(editor, definitionId, this));
			}
			case "save" -> save(page);
			case "back" -> back();
			default -> { }
		}
	}

	private void openIconBrowser(Document page) {
		// The parent AUI page is rebuilt when the overlay closes. Commit the current
		// in-memory form values first, then store the chosen icon in the editor model.
		if (applyDefinition(page)) {
			showScreen(new AuiIconBrowserScreen(this, iconType, choice -> {
				iconType = choice.type();
				editor.setDefinitionIconById(definitionId, iconType, choice.value());
			}));
		}
	}

	private void switchTab(boolean targetInstance, Document page) {
		if (!nodeMode || targetInstance == instanceTab) return;
		if (instanceTab && !applyInstance(page)) return;
		if (!instanceTab && !applyDefinition(page)) return;
		instanceTab = targetInstance;
		setError(page, "");
		populatePage(page);
	}

	private boolean applyInstance(Document page) {
		try {
			var x = Integer.parseInt(value(page, "instance-x", "0").trim());
			var y = Integer.parseInt(value(page, "instance-y", "0").trim());
			var targetDefinition = value(page, "instance-definition", editor.getSkillDefinitionId(skillId)).trim();
			if (!editor.getDefinitions().has(targetDefinition)) {
				throw new IllegalArgumentException("技能定义不存在：" + targetDefinition);
			}
			var previousId = skillId;
			skillId = editor.renameSkill(previousId, value(page, "instance-id", previousId));
			canvas.onSkillRenamed(previousId, skillId);
			editor.moveSkill(skillId, x, y);
			editor.setRoot(skillId, root);
			editor.setSkillDefinition(skillId, targetDefinition);
			definitionId = targetDefinition;
			iconType = editor.getIconTypeByDefinitionId(definitionId);
			return true;
		} catch (NumberFormatException exception) {
			setError(page, "X 和 Y 坐标必须是整数。");
			return false;
		} catch (IllegalArgumentException exception) {
			setError(page, exception.getMessage());
			return false;
		}
	}

	private boolean applyDefinition(Document page) {
		try {
			var size = Float.parseFloat(value(page, "definition-size", "1").trim());
			var cost = parseNonNegative(page, "definition-cost", "花费点数");
			var requiredSkills = parseNonNegative(page, "definition-required-skills", "所需技能");
			var requiredPoints = parseNonNegative(page, "definition-required-points", "所需点数");
			var requiredSpent = parseNonNegative(page, "definition-required-spent", "已花费点数门槛");
			var requiredExclusions = parseNonNegative(page, "definition-required-exclusions", "排斥门槛");
			if (!Float.isFinite(size) || size < 0) throw new NumberFormatException("size");
			var previousId = definitionId;
			definitionId = editor.renameDefinition(previousId, value(page, "definition-id", previousId));
			canvas.onDefinitionRenamed(previousId, definitionId);
			editor.setDefinitionPropertiesById(definitionId,
					value(page, "definition-title", definitionId), value(page, "definition-description", ""), iconType,
					value(page, "definition-icon", ""), editor.getFrameByDefinitionId(definitionId), size,
					cost, requiredSkills, requiredPoints, requiredSpent, requiredExclusions);
			return true;
		} catch (NumberFormatException exception) {
			setError(page, "size 须为有限的非负数；花费和门槛须为非负整数。");
			return false;
		} catch (IllegalArgumentException exception) {
			setError(page, exception.getMessage());
			return false;
		}
	}

	private int parseNonNegative(Document page, String id, String label) {
		var value = Integer.parseInt(value(page, id, "0").trim());
		if (value < 0) throw new NumberFormatException(label);
		return value;
	}

	private void save(Document page) {
		var applied = instanceTab && nodeMode ? applyInstance(page) : applyDefinition(page);
		if (applied) {
			canvas.setStatus(instanceTab && nodeMode ? "已更新技能实例 " + skillId : "已更新技能定义 " + definitionId);
			back();
		}
	}

	private void duplicate(Document page) {
		if (!applyInstance(page)) return;
		var duplicateId = editor.duplicateSkill(skillId, editor.getSkillX(skillId) + 32, editor.getSkillY(skillId) + 32);
		canvas.setStatus(duplicateId == null ? "复制失败：找不到技能定义" : "已复制技能实例 " + skillId + " → " + duplicateId + "（共用定义）");
		back();
	}

	private void delete(Document page) {
		canvas.requestDeleteSkillInstance(skillId, this);
	}

	private void deleteDefinition(Document page) {
		if (!deleteDefinitionArmed) {
			deleteDefinitionArmed = true;
			setText(page, "delete-definition", "再次确认删除定义和引用实例");
			setError(page, "再次点击将删除此定义及其 " + editor.getDefinitionUseCount(definitionId) + " 个技能实例和对应连线。");
			return;
		}
		var removedInstances = editor.removeDefinition(definitionId);
		canvas.reconcileSelectionWithDocument();
		canvas.setStatus("已删除技能定义 " + definitionId + "，同时删除了 " + removedInstances + " 个技能实例");
		back();
	}

	private static String yesNo(boolean value) { return value ? "是" : "否"; }
	@Override protected void back() { returnTo(returnScreen); }
}
