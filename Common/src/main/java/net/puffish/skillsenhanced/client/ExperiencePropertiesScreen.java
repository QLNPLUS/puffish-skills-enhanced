package net.puffish.skillsenhanced.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.puffish.skillsenhanced.editor.EditorDocument;

/** Edits the optional experience.json configuration for a category. */
public final class ExperiencePropertiesScreen extends Screen implements EditorHistoryContext {
	private final EditorDocument document;
	private final Screen returnScreen;
	private EditBox levelLimitField;
	private EditBox curveField;
	private EditBox sourcesField;
	private boolean resetOnDeath;
	private String curveType;
	private String error = "";

	public ExperiencePropertiesScreen(EditorDocument document, Screen returnScreen) {
		super(EditorLanguage.text("经验设置"));
		this.document = document;
		this.returnScreen = returnScreen;
		var config = document.getExperienceConfig();
		resetOnDeath = booleanAt(config, "reset_on_death", false);
		curveType = config.has("experience_per_level") && config.get("experience_per_level").isJsonArray()
				? "values" : stringAt(objectAt(config, "experience_per_level"), "type", "expression");
		if (!curveType.equals("values")) curveType = "expression";
	}

	@Override
	protected void init() {
		var left = width / 2 - 230;
		var config = document.getExperienceConfig();
		var curve = objectAt(config, "experience_per_level");
		var data = objectAt(curve, "data");
		var curveValue = curveType.equals("values") ? valuesString(config, data) : stringAt(data, "expression", "level + 10");
		var sources = config.has("sources") && config.get("sources").isJsonArray()
				? config.getAsJsonArray("sources") : new JsonArray();
		levelLimitField = addRenderableWidget(field(left + 124, 66, 100, integerString(config, "level_limit", "")));
		curveField = addRenderableWidget(field(left + 212, 112, 250, curveValue));
		curveField.setMaxLength(8192);
		sourcesField = addRenderableWidget(field(left + 12, 187, 450, sources.toString()));
		sourcesField.setMaxLength(32767);
		addRenderableWidget(Button.builder(EditorLanguage.text("死亡时重置经验: " + yesNo(resetOnDeath)), button -> {
			resetOnDeath = !resetOnDeath;
			button.setMessage(EditorLanguage.text("死亡时重置经验: " + yesNo(resetOnDeath)));
		}).bounds(left + 244, 66, 180, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("每级经验类型: " + curveType), button -> {
			curveType = curveType.equals("expression") ? "values" : "expression";
			button.setMessage(EditorLanguage.text("每级经验类型: " + curveType));
		}).bounds(left + 12, 92, 194, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("保存经验设置"), button -> save())
				.bounds(left + 226, height - 36, 122, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("返回"), button -> returnToParent())
				.bounds(left + 356, height - 36, 106, 20).build());
	}

	private EditBox field(int x, int y, int width, String value) {
		var field = new EditBox(font, x, y, width, 20, EditorLanguage.text(""));
		field.setMaxLength(8192);
		field.setValue(value);
		return field;
	}

	private void save() {
		if (document.hasExchangeConfig()) {
			error = "此分类已有 exchange.json；Pufferfish 不允许同时启用经验和兑换配置";
			return;
		}
		try {
			var current = document.getExperienceConfig();
			var limitText = levelLimitField.getValue().trim();
			var limit = limitText.isBlank() ? null : Integer.parseInt(limitText);
			if (limit != null && limit <= 0) throw new NumberFormatException("level_limit");
			var curveValue = curveField.getValue().trim();
			if (curveValue.isBlank()) throw new IllegalArgumentException("每级经验曲线不能为空");
			var sourcesElement = JsonParser.parseString(sourcesField.getValue());
			if (!sourcesElement.isJsonArray()) throw new IllegalArgumentException("经验来源必须是 JSON 数组");
			validateSources(sourcesElement.getAsJsonArray());

			var perLevel = objectAt(current, "experience_per_level").deepCopy();
			perLevel.addProperty("type", curveType);
			var data = objectAt(perLevel, "data").deepCopy();
			data.remove("values");
			data.remove("expression");
			if (curveType.equals("values")) {
				data.add("values", parseValues(curveValue));
			} else {
				data.addProperty("expression", curveValue);
			}
			perLevel.add("data", data);
			if (limit == null) current.remove("level_limit"); else current.addProperty("level_limit", limit);
			if (resetOnDeath) current.addProperty("reset_on_death", true); else current.remove("reset_on_death");
			current.add("experience_per_level", perLevel);
			current.add("sources", sourcesElement.getAsJsonArray());
			document.setExperienceConfig(current);
			error = "";
			returnToParent();
		} catch (NumberFormatException exception) {
			error = "等级上限须为正整数；每级经验值须为正整数列表";
		} catch (IllegalArgumentException exception) {
			error = exception.getMessage();
		} catch (RuntimeException exception) {
			error = "经验设置 JSON 无效：" + exception.getMessage();
		}
	}

	private JsonArray parseValues(String input) {
		var result = new JsonArray();
		for (var item : input.split(",", -1)) {
			var value = Integer.parseInt(item.trim());
			if (value <= 0) throw new NumberFormatException("experience_per_level.values");
			result.add(value);
		}
		return result;
	}

	private void validateSources(JsonArray sources) {
		for (int i = 0; i < sources.size(); i++) {
			var entry = sources.get(i);
			if (!entry.isJsonObject()) throw new IllegalArgumentException("第 " + (i + 1) + " 个经验来源必须是对象");
			if (stringAt(entry.getAsJsonObject(), "type", "").isBlank()) {
				throw new IllegalArgumentException("第 " + (i + 1) + " 个经验来源缺少 type");
			}
		}
	}

	private void returnToParent() {
		if (minecraft != null) minecraft.setScreen(returnScreen);
	}

	private EditorHistoryContext parentHistoryContext() {
		if (returnScreen instanceof EditorHistoryContext context) return context;
		throw new IllegalStateException("Experience editor has no history context");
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
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(returnScreen, context, mouseX, mouseY, delta, width, height);
		var left = width / 2 - 242;
		context.fill(left, 30, left + 484, height - 18, 0xff202630);
		UiDraw.centeredText(context, font, EditorLanguage.text("experience.json · "
				+ document.getNamespace() + ":" + document.getCategoryId()), width / 2, 38, 0xffffffff);
		label(context, "最高等级（留空不限）", left + 12, 70);
		label(context, "每级经验表达式或数值列表", left + 12, 116);
		label(context, "经验来源 JSON 数组（单行）", left + 12, 176);
		UiDraw.text(context, font, EditorLanguage.text("表达式可用 level；sources 可配置 type、data、team_sharing，支持其他模组提供的来源。"),
				left + 12, 216, 0xffaeb7c2);
		if (document.hasExchangeConfig()) {
			UiDraw.text(context, font, EditorLanguage.text("注意：此分类还包含 exchange.json，经验和兑换不能同时启用。"),
					left + 12, 236, 0xffffb0a6);
		}
		if (!error.isBlank()) {
			UiDraw.text(context, font, EditorLanguage.text(error), left + 12, height - 57, 0xffffb0a6);
		}
		super.extractRenderState(context, mouseX, mouseY, delta);
	}

	private void label(GuiGraphicsExtractor context, String text, int x, int y) {
		UiDraw.text(context, font, EditorLanguage.text(text), x, y, 0xffe2e6ea);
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

	@Override public boolean isPauseScreen() { return false; }
	@Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		int keyCode = event.key();
		int scanCode = event.scancode();
		int modifiers = event.modifiers();
		if (EditorHistoryShortcuts.handleKeyPress(this, keyCode, modifiers)) return true;
		if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) { returnToParent(); return true; }
		return super.keyPressed(event);
	}
}
