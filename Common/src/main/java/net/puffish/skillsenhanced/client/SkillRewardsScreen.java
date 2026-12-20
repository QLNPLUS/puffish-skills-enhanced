package net.puffish.skillsenhanced.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.puffish.skillsenhanced.editor.EditorDocument;
import net.puffish.skillsenhanced.editor.RewardDefaults;

import java.util.ArrayList;
import java.util.List;

/** Detailed editor for built-in and add-on rewards in a skill definition. */
public final class SkillRewardsScreen extends Screen implements EditorHistoryContext {
	private static final String[] TYPES = {
			"puffish_skills:attribute",
			"puffish_skills:command",
			"puffish_skills:points",
			"puffish_skills:scoreboard",
			"puffish_skills:tag"
	};
	private final EditorDocument document;
	private final String skillId;
	private final Screen parent;
	private final List<EditBox> dataFields = new ArrayList<>();
	private final List<String> dataKeys = new ArrayList<>();
	private final List<String> dataLabels = new ArrayList<>();
	private int selectedIndex;
	private int scrollOffset;
	private String selectedType = "puffish_skills:command";
	private boolean rawMode;
	private boolean forceRawEditor;
	private boolean required = true;
	private EditBox rawRewardField;
	private String error = "";

	public SkillRewardsScreen(EditorDocument document, String skillId, Screen parent) {
		super(EditorLanguage.text("技能奖励"));
		this.document = document;
		this.skillId = skillId;
		this.parent = parent;
		if (!document.getRewardsByDefinitionId(skillId).isEmpty()) {
			var first = document.getRewardsByDefinitionId(skillId).get(0);
			selectedType = stringAt(first, "type", "");
			rawMode = forceRawEditor || !isBuiltIn(selectedType);
			required = !first.has("required") || getBoolean(first, "required", true);
		}
	}

	@Override
	protected void init() {
		clearWidgets();
		dataFields.clear();
		dataKeys.clear();
		dataLabels.clear();
		var rewards = document.getRewardsByDefinitionId(skillId);
		if (rewards.isEmpty()) {
			selectedIndex = 0;
		} else {
			selectedIndex = Math.max(0, Math.min(selectedIndex, rewards.size() - 1));
			var current = rewards.get(selectedIndex);
			selectedType = stringAt(current, "type", "");
			rawMode = forceRawEditor || !isBuiltIn(selectedType);
			required = !current.has("required") || getBoolean(current, "required", true);
		}

		addRenderableWidget(Button.builder(EditorLanguage.text("返回"), button -> returnToParent())
				.bounds(width - 74, 8, 64, 20).build());
		var visibleRows = Math.max(1, Math.min(9, (height - 116) / 23));
		var end = Math.min(rewards.size(), scrollOffset + visibleRows);
		for (int index = scrollOffset; index < end; index++) {
			var rowIndex = index;
			var rewardType = stringAt(rewards.get(index), "type", "未知奖励");
			var label = String.format("%02d  %s", index + 1, displayType(rewardType));
			addRenderableWidget(Button.builder(EditorLanguage.text(label), button -> {
				if (rowIndex == selectedIndex || !saveCurrent()) {
					return;
				}
				selectedIndex = rowIndex;
				forceRawEditor = false;
				error = "";
				init();
			}).bounds(12, 48 + (index - scrollOffset) * 23, 146, 20).build());
		}
		addRenderableWidget(Button.builder(EditorLanguage.text("添加奖励"), button -> addReward())
				.bounds(12, height - 58, 68, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("删除"), button -> removeReward())
				.bounds(84, height - 58, 74, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("上移"), button -> moveReward(-1))
				.bounds(12, height - 32, 68, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("下移"), button -> moveReward(1))
				.bounds(84, height - 32, 74, 20).build());

		if (rewards.isEmpty()) {
			return;
		}
		var current = rewards.get(selectedIndex);
		var formX = 174;
		addRenderableWidget(Button.builder(EditorLanguage.text(rawMode ? "类型: 自定义 JSON" : "类型: " + displayType(selectedType)), button -> cycleType())
				.bounds(formX, 48, 204, 20).build());
		if (rawMode) {
			rawRewardField = addRenderableWidget(field(formX, 104, width - formX - 20, current.toString()));
		} else {
			addRenderableWidget(Button.builder(EditorLanguage.text(required ? "加载失败: 报错" : "加载失败: 警告"), button -> {
				required = !required;
				button.setMessage(EditorLanguage.text(required ? "加载失败: 报错" : "加载失败: 警告"));
			}).bounds(formX + 212, 48, 150, 20).build());
			buildDataFields(current, formX);
		}
		addRenderableWidget(Button.builder(EditorLanguage.text("应用当前奖励"), button -> {
			if (saveCurrent()) {
				error = "已更新当前奖励";
				init();
			}
		}).bounds(formX, height - 32, 138, 20).build());
	}

	private void buildDataFields(JsonObject reward, int formX) {
		var data = reward.has("data") && reward.get("data").isJsonObject() ? reward.getAsJsonObject("data") : new JsonObject();
		List<String> keys = switch (selectedType) {
			case "puffish_skills:attribute" -> List.of("attribute", "value", "operation");
			case "puffish_skills:command" -> List.of("command", "unlock_command", "lock_command");
			case "puffish_skills:points" -> List.of("category", "points");
			case "puffish_skills:scoreboard" -> List.of("objective");
			case "puffish_skills:tag" -> List.of("tag");
			default -> List.of();
		};
		List<String> labels = switch (selectedType) {
			case "puffish_skills:attribute" -> List.of("属性 ID", "数值", "操作方式");
			case "puffish_skills:command" -> List.of("解锁后命令", "解锁命令", "锁定命令");
			case "puffish_skills:points" -> List.of("目标分类 ID", "给予点数");
			case "puffish_skills:scoreboard" -> List.of("记分板目标");
			case "puffish_skills:tag" -> List.of("玩家标签");
			default -> List.of();
		};
		var inputX = formX + 126;
		var inputWidth = Math.max(80, width - inputX - 22);
		for (int i = 0; i < keys.size(); i++) {
			var key = keys.get(i);
			var y = 116 + i * 42;
			dataKeys.add(key);
			dataLabels.add(labels.get(i));
			dataFields.add(addRenderableWidget(field(inputX, y, inputWidth, stringAt(data, key, ""))));
		}
	}

	private EditBox field(int x, int y, int width, String value) {
		var field = new EditBox(font, x, y, width, 20, EditorLanguage.text(""));
		field.setMaxLength(8192);
		field.setValue(value);
		return field;
	}

	private void addReward() {
		if (!saveCurrent()) {
			return;
		}
		var reward = RewardDefaults.create("puffish_skills:command", document.getNamespace(), document.getCategoryId());
		document.addRewardByDefinitionId(skillId, reward);
		selectedIndex = document.getRewardsByDefinitionId(skillId).size() - 1;
		forceRawEditor = false;
		scrollOffset = Math.max(0, selectedIndex - 8);
		error = "已创建可直接修改的命令奖励模板";
		init();
	}

	private void removeReward() {
		if (document.getRewardsByDefinitionId(skillId).isEmpty()) {
			return;
		}
		document.removeRewardByDefinitionId(skillId, selectedIndex);
		selectedIndex = Math.max(0, selectedIndex - 1);
		forceRawEditor = false;
		scrollOffset = Math.min(scrollOffset, selectedIndex);
		error = "已删除奖励";
		init();
	}

	private void moveReward(int offset) {
		var destination = selectedIndex + offset;
		if (destination < 0 || destination >= document.getRewardsByDefinitionId(skillId).size() || !saveCurrent()) {
			return;
		}
		document.moveRewardByDefinitionId(skillId, selectedIndex, destination);
		selectedIndex = destination;
		if (selectedIndex < scrollOffset) {
			scrollOffset = selectedIndex;
		}
		if (selectedIndex >= scrollOffset + 9) {
			scrollOffset = selectedIndex - 8;
		}
		init();
	}

	private void cycleType() {
		if (!saveCurrent(false)) {
			return;
		}
		if (rawMode) {
			rawMode = false;
			forceRawEditor = false;
			selectedType = TYPES[0];
		} else {
			var index = indexOf(selectedType);
			if (index < 0 || index == TYPES.length - 1) {
				rawMode = true;
				forceRawEditor = true;
			} else {
				selectedType = TYPES[index + 1];
			}
		}
		if (!rawMode) {
			var current = document.getRewardsByDefinitionId(skillId).get(selectedIndex).deepCopy();
			current = RewardDefaults.withType(current, selectedType, document.getNamespace(), document.getCategoryId());
			document.setRewardByDefinitionId(skillId, selectedIndex, current);
		}
		init();
	}

	private int indexOf(String type) {
		for (int i = 0; i < TYPES.length; i++) {
			if (TYPES[i].equals(type)) {
				return i;
			}
		}
		return -1;
	}

	private boolean saveCurrent() {
		return saveCurrent(true);
	}

	private boolean saveCurrent(boolean validateRequiredData) {
		var rewards = document.getRewardsByDefinitionId(skillId);
		if (selectedIndex < 0 || selectedIndex >= rewards.size()) {
			return true;
		}
		var current = rewards.get(selectedIndex);
		if (rawMode) {
			try {
				var parsed = JsonParser.parseString(rawRewardField.getValue());
				if (!parsed.isJsonObject()) {
					throw new IllegalArgumentException("JSON 顶层必须是对象");
				}
				document.setRewardByDefinitionId(skillId, selectedIndex, parsed.getAsJsonObject());
				error = "";
				return true;
			} catch (RuntimeException exception) {
				error = "奖励 JSON 无效：" + exception.getMessage();
				return false;
			}
		}

		var reward = current.deepCopy();
		reward.addProperty("type", selectedType);
		var data = reward.has("data") && reward.get("data").isJsonObject() ? reward.getAsJsonObject("data") : new JsonObject();
		for (int i = 0; i < dataKeys.size(); i++) {
			var key = dataKeys.get(i);
			var value = dataFields.get(i).getValue().trim();
			if (value.isBlank()) {
				data.remove(key);
				continue;
			}
			try {
				if (selectedType.equals("puffish_skills:points") && key.equals("points")) {
					data.addProperty(key, Integer.parseInt(value));
				} else if (selectedType.equals("puffish_skills:attribute") && key.equals("value")) {
					data.addProperty(key, Double.parseDouble(value));
				} else {
					data.addProperty(key, value);
				}
			} catch (NumberFormatException exception) {
				error = "奖励数值格式无效：" + dataLabels.get(i);
				return false;
			}
		}
		reward.add("data", data);
		if (required) {
			reward.remove("required");
		} else {
			reward.addProperty("required", false);
		}
		if (validateRequiredData && !validateReward(reward)) {
			return false;
		}
		document.setRewardByDefinitionId(skillId, selectedIndex, reward);
		error = "";
		return true;
	}

	private boolean validateReward(JsonObject reward) {
		var data = reward.has("data") && reward.get("data").isJsonObject() ? reward.getAsJsonObject("data") : new JsonObject();
		var valid = switch (selectedType) {
			case "puffish_skills:attribute" -> hasText(data, "attribute") && data.has("value")
					&& List.of("addition", "multiply_base", "multiply_total").contains(stringAt(data, "operation", ""));
			case "puffish_skills:command" -> hasText(data, "command") || hasText(data, "unlock_command") || hasText(data, "lock_command");
			case "puffish_skills:points" -> hasText(data, "category") && data.has("points");
			case "puffish_skills:scoreboard" -> hasText(data, "objective");
			case "puffish_skills:tag" -> hasText(data, "tag");
			default -> true;
		};
		if (!valid) {
			error = "请填写该奖励类型必需的数据";
		}
		return valid;
	}

	private boolean hasText(JsonObject object, String key) {
		return object.has(key) && object.get(key).isJsonPrimitive() && !object.get(key).getAsString().isBlank();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(parent, context, mouseX, mouseY, delta, width, height);
		context.fill(8, 34, width - 8, height - 8, 0xff202630);
		context.fill(166, 42, 167, height - 18, 0xff4b5664);
		UiDraw.centeredText(context, font, EditorLanguage.text("技能奖励：" + skillId), width / 2, 14, 0xffffffff);
		var rewards = document.getRewardsByDefinitionId(skillId);
		if (rewards.isEmpty()) {
			UiDraw.text(context, font, EditorLanguage.text("尚无奖励；添加后可以编辑内置或自定义奖励。"), 180, 64, 0xffe2e6ea);
		} else if (rawMode) {
			UiDraw.text(context, font, EditorLanguage.text("编辑完整奖励 JSON（required 也在 JSON 内）"), 174, 88, 0xffe2e6ea);
		} else {
			for (int i = 0; i < dataLabels.size(); i++) {
				UiDraw.text(context, font, EditorLanguage.text(dataLabels.get(i)), 174, 116 + i * 42 - 12, 0xffe2e6ea);
			}
			if (selectedType.equals("puffish_skills:attribute")) {
				UiDraw.text(context, font, EditorLanguage.text("操作: addition / multiply_base / multiply_total"), 174, 250, 0xffaeb7c2);
			} else if (selectedType.equals("puffish_skills:command")) {
				UiDraw.text(context, font, EditorLanguage.text("给予物品示例：命令设置为 give @s minecraft:diamond。"), 174, 250, 0xffaeb7c2);
			}
		}
		UiDraw.text(context, font, EditorLanguage.text(error), 174, height - 54,
				error.startsWith("已") || error.isBlank() ? 0xffaeb7c2 : 0xffffb0a6);
		super.extractRenderState(context, mouseX, mouseY, delta);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		document.beginUndoableEdit();
		try {
			if (!saveCurrent(false)) {
				return true;
			}
			var visibleRows = Math.max(1, Math.min(9, (height - 116) / 23));
			var maxOffset = Math.max(0, document.getRewardsByDefinitionId(skillId).size() - visibleRows);
			scrollOffset = Math.max(0, Math.min(maxOffset, scrollOffset - (int) Math.signum(verticalAmount)));
			init();
			return true;
		} finally {
			document.endUndoableEdit();
		}
	}

	private void returnToParent() {
		document.beginUndoableEdit();
		try {
			if (!saveCurrent()) {
				return;
			}
			if (minecraft != null) {
				minecraft.setScreen(parent);
			}
		} finally {
			document.endUndoableEdit();
		}
	}

	private boolean isBuiltIn(String type) {
		return indexOf(type) >= 0;
	}

	private String displayType(String type) {
		return switch (type) {
			case "puffish_skills:attribute" -> "属性奖励";
			case "puffish_skills:command" -> "命令奖励";
			case "puffish_skills:points" -> "技能点奖励";
			case "puffish_skills:scoreboard" -> "记分板奖励";
			case "puffish_skills:tag" -> "标签奖励";
			default -> type.isBlank() ? "奖励" : type;
		};
	}

	private static String stringAt(JsonObject object, String key, String fallback) {
		return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : fallback;
	}

	private static boolean getBoolean(JsonObject object, String key, boolean fallback) {
		try {
			return object.has(key) ? object.get(key).getAsBoolean() : fallback;
		} catch (RuntimeException ignored) {
			return fallback;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private EditorHistoryContext parentHistoryContext() {
		if (parent instanceof EditorHistoryContext context) return context;
		throw new IllegalStateException("Rewards editor has no history context");
	}

	@Override public EditorDocument historyDocument() { return document; }
	@Override public SkillsEditorScreen historyCanvas() { return parentHistoryContext().historyCanvas(); }
	@Override public Screen historyRootScreen() { return parentHistoryContext().historyRootScreen(); }
	@Override public boolean applyHistoryCommand(EditorHistoryShortcuts.Command command) {
		return parentHistoryContext().applyHistoryCommand(command);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubled) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = event.button();
		document.beginUndoableEdit();
		try {
			return super.mouseClicked(event, doubled);
		} finally {
			document.endUndoableEdit();
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		int keyCode = event.key();
		int scanCode = event.scancode();
		int modifiers = event.modifiers();
		if (EditorHistoryShortcuts.handleKeyPress(this, keyCode, modifiers)) return true;
		if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
			returnToParent();
			return true;
		}
		return super.keyPressed(event);
	}
}
