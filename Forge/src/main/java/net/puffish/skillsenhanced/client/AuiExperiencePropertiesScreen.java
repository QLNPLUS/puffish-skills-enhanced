package net.puffish.skillsenhanced.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.puffish.skillsenhanced.editor.EditorDocument;

/** AUI editor for all fields in the optional experience.json file. */
final class AuiExperiencePropertiesScreen extends AuiEditorFormScreen {
	private static final GsonBuilder PRETTY_JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping();
	private final EditorDocument editor;
	private final AuiEditorFormScreen returnScreen;
	private boolean resetOnDeath;
	private String curveType;

	AuiExperiencePropertiesScreen(EditorDocument editor, AuiEditorFormScreen returnScreen) {
		this.editor = editor;
		this.returnScreen = returnScreen;
		setOverlayParent(returnScreen);
		var config = editor.getExperienceConfig();
		resetOnDeath = booleanAt(config, "reset_on_death", false);
		curveType = config.has("experience_per_level") && config.get("experience_per_level").isJsonArray()
				? "values" : stringAt(curve(config), "type", "expression");
		if (!curveType.equals("values")) curveType = "expression";
	}

	@Override protected String title() { return "经验设置 · " + editor.getNamespace() + ":" + editor.getCategoryId(); }
	@Override protected int panelWidth() { return 1050; }

	@Override
	protected void buildForm(Document page) {
		var config = editor.getExperienceConfig();
		var curve = curve(config);
		var data = objectAt(curve, "data");
		var curveValue = curveType.equals("values") ? valuesString(config, data) : stringAt(data, "expression", "level + 10");
		var sources = config.has("sources") && config.get("sources").isJsonArray()
				? config.getAsJsonArray("sources") : new JsonArray();
		var sourceJson = PRETTY_JSON.create().toJson(sources);
		var content = new StringBuilder("<div class=\"form-columns\"><div class=\"form-column\">");
		content.append(field("experience-level-limit", "等级上限（留空不限）", integerString(config, "level_limit", "")))
				.append("<div class=\"button-row\">")
				.append(button("toggle-reset", "死亡时重置经验: " + yesNo(resetOnDeath), "", "reset-toggle"))
				.append(button("cycle-curve", "每级经验类型: " + curveType, "", "curve-type"))
				.append("</div>")
				.append(field("experience-curve", curveType.equals("values") ? "每级经验值（逗号分隔）" : "每级经验表达式", curveValue))
				.append("<div class=\"section-title\">经验来源预设（点击后追加到 JSON）</div><div class=\"button-row\">")
				.append(presetButton("kill", "击杀生物 (+5)"))
				.append(presetButton("fish", "钓鱼 (+5)"))
				.append(presetButton("craft", "合成铁剑 (+5)"))
				.append("</div></div><div class=\"form-column\"><div class=\"section-title\">经验来源</div><div class=\"experience-source-editor\">")
				.append(textArea("experience-sources", "经验来源 JSON 数组", sourceJson, "code"))
				.append("</div><p class=\"hint\">来源数组支持 Pufferfish 原生格式和其他模组提供的来源类型。</p></div></div>")
				.append("<p class=\"hint\">表达式可使用 level 变量。每级经验值模式使用逗号分隔的正整数。</p>");
		if (editor.hasExchangeConfig()) {
			content.append("<p class=\"hint\">检测到 exchange.json。Pufferfish 不允许经验与兑换配置同时启用；保存需要先移除该兑换配置。</p>");
		}
		setContent(page, content.toString());
	}

	private String button(String action, String label, String style, String id) {
		return "<button id=\"" + escapeHtml(id) + "\" type=\"button\" data-action=\"" + escapeHtml(action)
				+ "\" class=\"" + escapeHtml(style) + "\">" + escapeHtml(label) + "</button>";
	}

	private String presetButton(String preset, String label) {
		return "<button type=\"button\" data-action=\"add-preset\" data-preset=\"" + escapeHtml(preset)
				+ "\">" + escapeHtml(label) + "</button>";
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		switch (action) {
			case "toggle-reset" -> {
				resetOnDeath = !resetOnDeath;
				setText(page, "reset-toggle", "死亡时重置经验: " + yesNo(resetOnDeath));
			}
			case "cycle-curve" -> {
				curveType = curveType.equals("expression") ? "values" : "expression";
				setText(page, "curve-type", "每级经验类型: " + curveType);
				setText(page, "form-error", curveType.equals("values")
						? "每级经验值请输入逗号分隔的正整数。" : "表达式支持使用 level 变量。");
			}
			case "add-preset" -> addPreset(target.getAttribute("data-preset"), page);
			case "save" -> save(page);
			case "back" -> back();
			default -> { }
		}
	}

	private void addPreset(String preset, Document page) {
		try {
			var parsed = JsonParser.parseString(value(page, "experience-sources", "[]"));
			if (!parsed.isJsonArray()) throw new IllegalArgumentException("经验来源必须是 JSON 数组。");
			parsed.getAsJsonArray().add(createPreset(preset));
			setValue(page, "experience-sources", PRETTY_JSON.create().toJson(parsed.getAsJsonArray()));
			setError(page, "已添加预设；你可以继续编辑来源 JSON。");
		} catch (RuntimeException exception) {
			setError(page, "请先修复经验来源 JSON，再添加预设：" + exception.getMessage());
		}
	}

	private JsonObject createPreset(String preset) {
		var json = switch (preset) {
			case "kill" -> """
					{"type":"puffish_skills:kill_entity","data":{"experience":"5"}}
					""";
			case "fish" -> """
					{"type":"puffish_skills:fish_item","data":{"variables":{"is_fish":{"operations":[{"type":"get_fished_item_stack"},{"type":"puffish_skills:test","data":{"item":"#fishes"}}]}},"experience":[{"condition":"is_fish","expression":"5"}]}}
					""";
			case "craft" -> """
					{"type":"puffish_skills:craft_item","data":{"variables":{"is_iron_sword":{"operations":[{"type":"get_crafted_item_stack"},{"type":"puffish_skills:test","data":{"item":"minecraft:iron_sword"}}]}},"experience":[{"condition":"is_iron_sword","expression":"5"}]}}
					""";
			default -> throw new IllegalArgumentException("未知经验来源预设");
		};
		return JsonParser.parseString(json).getAsJsonObject();
	}

	private void save(Document page) {
		if (editor.hasExchangeConfig()) {
			setError(page, "此分类已有 exchange.json；Pufferfish 不允许同时启用经验和兑换配置。");
			return;
		}
		try {
			var current = editor.getExperienceConfig();
			var limitText = value(page, "experience-level-limit", "").trim();
			var limit = limitText.isBlank() ? null : Integer.parseInt(limitText);
			if (limit != null && limit <= 0) throw new NumberFormatException("level_limit");
			var rawCurve = value(page, "experience-curve", "").trim();
			if (rawCurve.isBlank()) throw new IllegalArgumentException("经验曲线不能为空。");
			var sourcesElement = JsonParser.parseString(value(page, "experience-sources", "[]"));
			if (!sourcesElement.isJsonArray()) throw new IllegalArgumentException("经验来源必须是 JSON 数组。");
			validateSources(sourcesElement.getAsJsonArray());

			var experiencePerLevel = curve(current).deepCopy();
			experiencePerLevel.addProperty("type", curveType);
			var curveData = objectAt(experiencePerLevel, "data").deepCopy();
			curveData.remove("values");
			curveData.remove("expression");
			if (curveType.equals("values")) {
				var parsedValues = parseValues(rawCurve);
				curveData.add("values", parsedValues);
			} else {
				curveData.addProperty("expression", rawCurve);
			}
			experiencePerLevel.add("data", curveData);

			if (limit == null) current.remove("level_limit"); else current.addProperty("level_limit", limit);
			if (resetOnDeath) current.addProperty("reset_on_death", true); else current.remove("reset_on_death");
			current.add("experience_per_level", experiencePerLevel);
			current.add("sources", sourcesElement.getAsJsonArray());
			editor.setExperienceConfig(current);
			if (returnScreen instanceof AuiCategoryPropertiesScreen categoryScreen) {
				categoryScreen.refreshExperienceButton();
			}
			back();
		} catch (NumberFormatException exception) {
			setError(page, "等级上限须为正整数；每级经验值须为正整数列表。");
		} catch (IllegalArgumentException exception) {
			setError(page, exception.getMessage());
		} catch (RuntimeException exception) {
			setError(page, "经验设置 JSON 无效：" + exception.getMessage());
		}
	}

	private JsonArray parseValues(String input) {
		var result = new JsonArray();
		for (var item : input.split(",", -1)) {
			var value = Integer.parseInt(item.trim());
			if (value <= 0) throw new NumberFormatException("experience_per_level.values");
			result.add(value);
		}
		if (result.isEmpty()) throw new NumberFormatException("experience_per_level.values");
		return result;
	}

	private void validateSources(JsonArray sources) {
		for (int i = 0; i < sources.size(); i++) {
			var entry = sources.get(i);
			if (!entry.isJsonObject()) throw new IllegalArgumentException("第 " + (i + 1) + " 个经验来源必须是对象。");
			var source = entry.getAsJsonObject();
			if (stringAt(source, "type", "").isBlank()) throw new IllegalArgumentException("第 " + (i + 1) + " 个经验来源缺少 type。");
		}
	}

	private static JsonObject curve(JsonObject config) {
		return objectAt(config, "experience_per_level");
	}
	private static JsonObject objectAt(JsonObject object, String key) {
		return object.has(key) && object.get(key).isJsonObject() ? object.getAsJsonObject(key) : new JsonObject();
	}
	private static String stringAt(JsonObject object, String key, String fallback) {
		return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : fallback;
	}
	private static boolean booleanAt(JsonObject object, String key, boolean fallback) {
		try { return object.has(key) ? object.get(key).getAsBoolean() : fallback; }
		catch (RuntimeException exception) { return fallback; }
	}
	private static String integerString(JsonObject object, String key, String fallback) {
		return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : fallback;
	}
	private static String valuesString(JsonObject config, JsonObject data) {
		if (config.has("experience_per_level") && config.get("experience_per_level").isJsonArray()) {
			return arrayString(config.getAsJsonArray("experience_per_level"));
		}
		if (!data.has("values") || !data.get("values").isJsonArray()) return "10, 11, 12";
		return arrayString(data.getAsJsonArray("values"));
	}
	private static String arrayString(JsonArray array) {
		var values = new StringBuilder();
		for (var value : array) {
			if (values.length() > 0) values.append(", ");
			values.append(value.getAsString());
		}
		return values.toString();
	}
	private static String yesNo(boolean value) { return value ? "是" : "否"; }
	@Override protected void back() { returnTo(returnScreen); }
}
