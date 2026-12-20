package net.puffish.skillsenhanced.client;

import com.google.gson.JsonObject;
import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.gui.screens.Screen;
import net.puffish.skillsenhanced.editor.EditorDocument;

/** AUI editor for Pufferfish advancement and custom texture frames. */
final class AuiSkillFrameScreen extends AuiEditorFormScreen {
	private static final String[] FRAME_NAMES = {"task", "goal", "challenge"};
	private final EditorDocument editor;
	private final String definitionId;
	private final Screen returnScreen;
	private boolean customFrame;
	private int frameIndex;

	AuiSkillFrameScreen(EditorDocument editor, String definitionId, Screen returnScreen) {
		this.editor = editor;
		this.definitionId = definitionId;
		this.returnScreen = returnScreen;
		setOverlayParent(returnScreen);
		var frame = editor.getFrameByDefinitionId(definitionId);
		customFrame = "texture".equals(stringAt(frame, "type", "advancement"));
		var data = data(frame);
		var name = stringAt(data, "frame", "task");
		for (int i = 0; i < FRAME_NAMES.length; i++) if (FRAME_NAMES[i].equals(name)) frameIndex = i;
	}

	@Override protected String title() { return "边框与状态纹理 · " + definitionId; }
	@Override protected int panelWidth() { return 900; }

	@Override
	protected void buildForm(Document page) {
		var frame = editor.getFrameByDefinitionId(definitionId);
		var data = data(frame);
		var content = new StringBuilder("<div class=\"form-columns\"><div class=\"form-column\">");
		content.append("<div class=\"button-row\">")
				.append(button("toggle-type", "类型: " + (customFrame ? "自定义纹理" : "原版 advancement"), "", "frame-type"))
				.append(button("cycle-frame", "原版边框: " + FRAME_NAMES[frameIndex], "", "frame-name"))
				.append("</div><div class=\"section-title\">常用状态纹理</div>")
				.append(field("frame-available", "可用", stringAt(data, "available", ""), "namespace:textures/gui/skill_available.png"))
				.append(field("frame-affordable", "可购买", stringAt(data, "affordable", ""), "namespace:textures/gui/skill_affordable.png"))
				.append("</div><div class=\"form-column\"><div class=\"section-title\">其他状态纹理</div>")
				.append(field("frame-unlocked", "已解锁", stringAt(data, "unlocked", ""), "namespace:textures/gui/skill_unlocked.png"))
				.append(field("frame-locked", "已锁定", stringAt(data, "locked", ""), "namespace:textures/gui/skill_locked.png"))
				.append(field("frame-excluded", "已排斥", stringAt(data, "excluded", ""), "namespace:textures/gui/skill_excluded.png"))
				.append("<p class=\"hint\">advancement 使用 task、goal 或 challenge 边框。纹理模式至少需要填写可用和已解锁纹理；其余状态可留空并沿用原版回退规则。</p></div></div>");
		setContent(page, content.toString());
	}

	private String button(String action, String label, String style, String id) {
		return "<button id=\"" + id + "\" type=\"button\" data-action=\"" + action + "\" class=\"" + style
				+ "\">" + escapeHtml(label) + "</button>";
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		switch (action) {
			case "toggle-type" -> {
				customFrame = !customFrame;
				setText(page, "frame-type", "类型: " + (customFrame ? "自定义纹理" : "原版 advancement"));
			}
			case "cycle-frame" -> {
				frameIndex = (frameIndex + 1) % FRAME_NAMES.length;
				setText(page, "frame-name", "原版边框: " + FRAME_NAMES[frameIndex]);
			}
			case "save" -> save(page);
			case "back" -> back();
			default -> { }
		}
	}

	private void save(Document page) {
		var frame = editor.getFrameByDefinitionId(definitionId);
		var data = data(frame);
		if (!customFrame) {
			frame.addProperty("type", "advancement");
			for (var key : new String[]{"available", "affordable", "unlocked", "locked", "excluded"}) data.remove(key);
			data.addProperty("frame", FRAME_NAMES[frameIndex]);
			frame.add("data", data);
			editor.setFrameByDefinitionId(definitionId, frame);
			back();
			return;
		}
		var available = value(page, "frame-available", "").trim();
		var unlocked = value(page, "frame-unlocked", "").trim();
		if (available.isBlank() || unlocked.isBlank()) {
			setError(page, "自定义边框必须提供可用和已解锁状态纹理。");
			return;
		}
		frame.addProperty("type", "texture");
		data.remove("frame");
		putTexture(data, "available", available);
		putTexture(data, "affordable", value(page, "frame-affordable", "").trim());
		putTexture(data, "unlocked", unlocked);
		putTexture(data, "locked", value(page, "frame-locked", "").trim());
		putTexture(data, "excluded", value(page, "frame-excluded", "").trim());
		frame.add("data", data);
		editor.setFrameByDefinitionId(definitionId, frame);
		back();
	}

	private static JsonObject data(JsonObject frame) {
		return frame.has("data") && frame.get("data").isJsonObject() ? frame.getAsJsonObject("data").deepCopy() : new JsonObject();
	}
	private static void putTexture(JsonObject data, String key, String value) {
		if (value.isBlank()) data.remove(key); else data.addProperty(key, value);
	}
	private static String stringAt(JsonObject object, String key, String fallback) {
		return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : fallback;
	}
	@Override protected void back() { returnTo(returnScreen); }
}
