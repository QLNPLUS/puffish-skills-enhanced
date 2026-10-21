package net.puffish.skillsenhanced.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.GsonBuilder;
import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.puffish.skillsenhanced.editor.EditorDocument;
import net.puffish.skillsenhanced.editor.RewardDefaults;

import java.util.ArrayList;
import java.util.Comparator;

/** List and JSON detail editor for built-in or extension-provided skill rewards. */
final class AuiSkillRewardsScreen extends AuiEditorFormScreen {
	private static final com.google.gson.Gson PRETTY_JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final String[][] QUICK_TYPES = {
			{"puffish_skills:attribute", "属性"},
			{"puffish_skills:command", "命令"},
			{"puffish_skills:points", "点数"},
			{"puffish_skills:scoreboard", "记分板"},
			{"puffish_skills:tag", "标签"}
	};
	private static final String ATTRIBUTE_REWARD_TYPE = "puffish_skills:attribute";
	private final EditorDocument editor;
	private final String definitionId;
	private final Screen returnScreen;
	private int selectedIndex;
	private boolean attributeMenuOpen;

	AuiSkillRewardsScreen(EditorDocument editor, String definitionId, Screen returnScreen) {
		this.editor = editor;
		this.definitionId = definitionId;
		this.returnScreen = returnScreen;
		setOverlayParent(returnScreen);
	}

	@Override protected String title() { return "奖励编辑 · " + definitionId; }
	@Override protected int panelWidth() { return 1100; }

	@Override
	protected void buildForm(Document page) {
		var rewards = editor.getRewardsByDefinitionId(definitionId);
		selectedIndex = rewards.isEmpty() ? 0 : Math.max(0, Math.min(selectedIndex, rewards.size() - 1));
		var html = new StringBuilder("<div class=\"reward-layout\"><nav class=\"reward-list\"><div class=\"section-title\">奖励列表</div>");
		for (int i = 0; i < rewards.size(); i++) {
			var reward = rewards.get(i);
			var type = stringAt(reward, "type", "未知奖励");
			html.append("<button type=\"button\" class=\"reward-entry")
					.append(i == selectedIndex ? " selected" : "")
					.append("\" data-action=\"select-reward\" data-index=\"").append(i).append("\">")
					.append(String.format("%02d · %s", i + 1, escapeHtml(type))).append("</button>");
		}
		html.append("<div class=\"button-row\">").append(rewardButton("add-reward", "添加", ""));
		if (!rewards.isEmpty()) {
			html.append(rewardButton("move-up", "上移", "")).append(rewardButton("move-down", "下移", ""))
					.append(rewardButton("remove-reward", "删除", "danger"));
		}
		html.append("</div></nav><section class=\"reward-detail\">");
		if (rewards.isEmpty()) {
			html.append("<p class=\"hint\">尚无奖励。点击左侧“添加”创建奖励。</p>");
		} else {
			var reward = rewards.get(selectedIndex);
			var currentType = stringAt(reward, "type", "");
			html.append("<div class=\"section-title\">快速选择原生类型</div><div class=\"button-row reward-type-row\">");
			for (var quickType : QUICK_TYPES) {
				html.append(rewardTypeButton(quickType[0], quickType[1], currentType.equals(quickType[0])));
			}
			html.append("</div><p class=\"hint reward-type-hint\" id=\"reward-type-hint\">选择类型会填入一份可保存、可直接修改的默认 JSON。当前类型：")
					.append(escapeHtml(currentType.isBlank() ? "未设置" : currentType))
					.append("。第三方类型可直接编辑 JSON 的 type 字段。</p>")
				.append("<div class=\"section-title\">插入属性</div>")
				.append("<div class=\"attribute-insert-wrap\">")
				.append("<div class=\"button-row attribute-row\">")
				.append("<button type=\"button\" class=\"attribute-toggle\" id=\"attribute-menu-toggle\" data-action=\"toggle-attribute-menu\">插入属性 ▾</button>")
				.append("<span class=\"hint attribute-hint\">展开游戏内全部已注册属性，选择后写入奖励 JSON 的 data.attribute。</span>")
				.append("</div>")
				.append("<div class=\"attribute-menu\" id=\"attribute-menu\">").append(attributeOptions()).append("</div>")
				.append("</div>")
				.append(textArea("reward-json", "当前奖励 JSON", PRETTY_JSON.toJson(reward), "code"))
					.append("<p class=\"hint\">完整编辑奖励对象，支持 Pufferfish 原生奖励和其他模组提供的奖励类型。保留 type、data、required 及扩展字段。</p>")
					.append("<p class=\"hint\" id=\"attribute-status\"></p>");
			if (currentType.equals("puffish_skills:command")) {
				html.append("<p class=\"hint\">给予物品示例：命令设置为 give @s minecraft:diamond。</p>");
			}
		}
		html.append("</section></div>");
		setContent(page, html.toString());
		setAttributeMenuOpen(attributeMenuOpen, page);
	}

	/** Lists every attribute registered by the game and its mods, sorted by id. */
	private String attributeOptions() {
		var ids = new ArrayList<>(Registries.ATTRIBUTE.getIds());
		ids.sort(Comparator.comparing(Identifier::toString));
		var markup = new StringBuilder();
		for (var id : ids) {
			var attribute = Registries.ATTRIBUTE.get(id);
			var name = attribute == null ? id.toString() : Text.translatable(attribute.getTranslationKey()).getString();
			markup.append("<button type=\"button\" class=\"attribute-option\" data-action=\"insert-attribute\" data-attribute=\"")
					.append(escapeHtml(id.toString())).append("\" title=\"").append(escapeHtml(id.toString()))
					.append("\"><span class=\"attribute-name\">").append(escapeHtml(name))
					.append("</span><span class=\"attribute-id\">").append(escapeHtml(id.toString()))
					.append("</span></button>");
		}
		if (markup.isEmpty()) {
			markup.append("<p class=\"hint\">未找到已注册的属性。</p>");
		}
		return markup.toString();
	}

	private void setAttributeMenuOpen(boolean open, Document page) {
		attributeMenuOpen = open;
		if (page == null) {
			return;
		}
		var menu = page.getElementById("attribute-menu");
		if (menu != null) {
			menu.setInlineStyleProperty("display", open ? "block" : "none");
		}
		var toggle = page.getElementById("attribute-menu-toggle");
		if (toggle != null) {
			toggle.setAttribute("class", open ? "attribute-toggle active" : "attribute-toggle");
		}
	}

	/** Writes the chosen attribute into data.attribute, converting the reward to an attribute reward if needed. */
	private void insertAttribute(String attributeId, Document page) {
		if (attributeId == null || attributeId.isBlank()) {
			return;
		}
		var rewards = editor.getRewardsByDefinitionId(definitionId);
		if (selectedIndex < 0 || selectedIndex >= rewards.size()) {
			return;
		}
		JsonObject reward;
		try {
			var parsed = JsonParser.parseString(value(page, "reward-json", "{}"));
			reward = parsed.isJsonObject() ? parsed.getAsJsonObject().deepCopy() : new JsonObject();
		} catch (RuntimeException exception) {
			reward = new JsonObject();
		}
		if (!ATTRIBUTE_REWARD_TYPE.equals(stringAt(reward, "type", ""))
				|| !(reward.get("data") instanceof JsonObject)) {
			reward = RewardDefaults.withType(reward, ATTRIBUTE_REWARD_TYPE, editor.getNamespace(), editor.getCategoryId());
		}
		var data = reward.getAsJsonObject("data");
		data.addProperty("attribute", attributeId);
		if (!data.has("value")) {
			data.addProperty("value", 0.01);
		}
		if (!data.has("operation")) {
			data.addProperty("operation", "addition");
		}
		// Persist straight into the model; rebuilding the page then shows the merged JSON in the editor.
		editor.setRewardByDefinitionId(definitionId, selectedIndex, reward);
		setError(page, "");
		attributeMenuOpen = false;
		populatePage(page);
		setText(page, "attribute-status", "已插入属性 " + attributeId + "，保存后写入数据包。");
	}

	private String rewardButton(String action, String label, String style) {
		return "<button type=\"button\" data-action=\"" + action + "\" class=\"" + style + "\">" + escapeHtml(label) + "</button>";
	}

	private String rewardTypeButton(String type, String label, boolean selected) {
		return "<button type=\"button\" data-action=\"set-reward-type\" data-type=\"" + escapeHtml(type)
				+ "\" class=\"reward-type" + (selected ? " selected" : "") + "\" title=\"" + escapeHtml(type)
				+ "\">" + escapeHtml(label) + "</button>";
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		if (!"toggle-attribute-menu".equals(action) && !"insert-attribute".equals(action)) {
			attributeMenuOpen = false;
		}
		switch (action) {
			case "select-reward" -> {
				if (!saveCurrent(page)) return;
				try { selectedIndex = Integer.parseInt(target.getAttribute("data-index")); }
				catch (RuntimeException exception) { selectedIndex = 0; }
				populatePage(page);
			}
			case "add-reward" -> addReward(page);
			case "remove-reward" -> removeReward(page);
			case "move-up" -> moveReward(-1, page);
			case "move-down" -> moveReward(1, page);
			case "set-reward-type" -> setRewardType(target.getAttribute("data-type"), page);
			case "toggle-attribute-menu" -> setAttributeMenuOpen(!attributeMenuOpen, page);
			case "insert-attribute" -> insertAttribute(target.getAttribute("data-attribute"), page);
			case "save" -> {
				if (saveCurrent(page)) back();
			}
			case "back" -> {
				if (saveCurrent(page)) back();
			}
			default -> { }
		}
	}

	private boolean saveCurrent(Document page) {
		var rewards = editor.getRewardsByDefinitionId(definitionId);
		if (selectedIndex < 0 || selectedIndex >= rewards.size()) return true;
		try {
			var parsed = JsonParser.parseString(value(page, "reward-json", PRETTY_JSON.toJson(rewards.get(selectedIndex))));
			if (!parsed.isJsonObject()) throw new IllegalArgumentException("JSON 顶层必须是对象。");
			editor.setRewardByDefinitionId(definitionId, selectedIndex, parsed.getAsJsonObject());
			setError(page, "");
			return true;
		} catch (RuntimeException exception) {
			setError(page, "奖励 JSON 无效：" + exception.getMessage());
			return false;
		}
	}

	private void addReward(Document page) {
		if (!saveCurrent(page)) return;
		var reward = RewardDefaults.create("puffish_skills:command", editor.getNamespace(), editor.getCategoryId());
		editor.addRewardByDefinitionId(definitionId, reward);
		selectedIndex = editor.getRewardsByDefinitionId(definitionId).size() - 1;
		populatePage(page);
	}

	private void setRewardType(String type, Document page) {
		if (type == null || type.isBlank() || !saveCurrent(page)) {
			return;
		}
		var rewards = editor.getRewardsByDefinitionId(definitionId);
		if (selectedIndex < 0 || selectedIndex >= rewards.size()) {
			return;
		}
		var reward = rewards.get(selectedIndex);
		if (type.equals(stringAt(reward, "type", ""))) {
			populatePage(page);
			return;
		}
		reward = RewardDefaults.withType(reward, type, editor.getNamespace(), editor.getCategoryId());
		editor.setRewardByDefinitionId(definitionId, selectedIndex, reward);
		populatePage(page);
	}

	private void removeReward(Document page) {
		var rewards = editor.getRewardsByDefinitionId(definitionId);
		if (rewards.isEmpty() || !saveCurrent(page)) return;
		editor.removeRewardByDefinitionId(definitionId, selectedIndex);
		selectedIndex = Math.max(0, selectedIndex - 1);
		populatePage(page);
	}

	private void moveReward(int offset, Document page) {
		var rewards = editor.getRewardsByDefinitionId(definitionId);
		var destination = selectedIndex + offset;
		if (destination < 0 || destination >= rewards.size() || !saveCurrent(page)) return;
		editor.moveRewardByDefinitionId(definitionId, selectedIndex, destination);
		selectedIndex = destination;
		populatePage(page);
	}

	private static String stringAt(JsonObject object, String key, String fallback) {
		return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : fallback;
	}
	@Override protected void back() { returnTo(returnScreen); }
}
