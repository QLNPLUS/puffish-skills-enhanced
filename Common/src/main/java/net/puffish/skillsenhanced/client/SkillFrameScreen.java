package net.puffish.skillsenhanced.client;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.puffish.skillsenhanced.editor.EditorDocument;

/** Editor for the native advancement/custom texture frame schema. */
public final class SkillFrameScreen extends Screen implements EditorHistoryContext {
	private static final String[] FRAME_NAMES = {"task", "goal", "challenge"};
	private final EditorDocument document;
	private final String skillId;
	private final Screen parent;
	private boolean customFrame;
	private int advancementFrameIndex;
	private EditBox availableField;
	private EditBox affordableField;
	private EditBox unlockedField;
	private EditBox lockedField;
	private EditBox excludedField;
	private String error = "";

	public SkillFrameScreen(EditorDocument document, String skillId, Screen parent) {
		super(EditorLanguage.text("技能边框"));
		this.document = document;
		this.skillId = skillId;
		this.parent = parent;
		var frame = document.getFrameByDefinitionId(skillId);
		customFrame = stringAt(frame, "type", "advancement").equals("texture");
		var data = frame.has("data") && frame.get("data").isJsonObject() ? frame.getAsJsonObject("data") : new JsonObject();
		var name = stringAt(data, "frame", "task");
		for (int i = 0; i < FRAME_NAMES.length; i++) {
			if (FRAME_NAMES[i].equals(name)) {
				advancementFrameIndex = i;
			}
		}
	}

	@Override
	protected void init() {
		var left = width / 2 - 136;
		var x = left + 110;
		var oldData = document.getFrameByDefinitionId(skillId).has("data") && document.getFrameByDefinitionId(skillId).get("data").isJsonObject()
				? document.getFrameByDefinitionId(skillId).getAsJsonObject("data") : new JsonObject();
		availableField = addRenderableWidget(field(x, 130, 154, stringAt(oldData, "available", "")));
		affordableField = addRenderableWidget(field(x, 156, 154, stringAt(oldData, "affordable", "")));
		unlockedField = addRenderableWidget(field(x, 182, 154, stringAt(oldData, "unlocked", "")));
		lockedField = addRenderableWidget(field(x, 208, 154, stringAt(oldData, "locked", "")));
		excludedField = addRenderableWidget(field(x, 234, 154, stringAt(oldData, "excluded", "")));
		availableField.setSuggestion("namespace:textures/gui/skill_available.png");
		affordableField.setSuggestion("namespace:textures/gui/skill_affordable.png");
		unlockedField.setSuggestion("namespace:textures/gui/skill_unlocked.png");
		lockedField.setSuggestion("namespace:textures/gui/skill_locked.png");
		excludedField.setSuggestion("namespace:textures/gui/skill_excluded.png");
		setCustomFieldsActive();
		addRenderableWidget(Button.builder(EditorLanguage.text(customFrame ? "类型: 自定义纹理" : "类型: 原版 advancement"), button -> {
			customFrame = !customFrame;
			setCustomFieldsActive();
			button.setMessage(EditorLanguage.text(customFrame ? "类型: 自定义纹理" : "类型: 原版 advancement"));
		}).bounds(left, 66, 224, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("原版边框: " + FRAME_NAMES[advancementFrameIndex]), button -> {
			advancementFrameIndex = (advancementFrameIndex + 1) % FRAME_NAMES.length;
			button.setMessage(EditorLanguage.text("原版边框: " + FRAME_NAMES[advancementFrameIndex]));
		}).bounds(left, 92, 224, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("保存边框"), button -> save())
				.bounds(left, 282, 106, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("返回"), button -> returnToParent())
				.bounds(left + 118, 282, 106, 20).build());
	}

	private void setCustomFieldsActive() {
		availableField.setEditable(customFrame);
		affordableField.setEditable(customFrame);
		unlockedField.setEditable(customFrame);
		lockedField.setEditable(customFrame);
		excludedField.setEditable(customFrame);
	}

	private EditBox field(int x, int y, int width, String value) {
		var field = new EditBox(font, x, y, width, 20, EditorLanguage.text(""));
		field.setMaxLength(2048);
		field.setValue(value);
		return field;
	}

	private void save() {
		var current = document.getFrameByDefinitionId(skillId);
		if (!customFrame) {
			var frame = current.deepCopy();
			frame.addProperty("type", "advancement");
			var data = frame.has("data") && frame.get("data").isJsonObject() ? frame.getAsJsonObject("data") : new JsonObject();
			for (var key : new String[]{"available", "affordable", "unlocked", "locked", "excluded"}) {
				data.remove(key);
			}
			data.addProperty("frame", FRAME_NAMES[advancementFrameIndex]);
			frame.add("data", data);
			document.setFrameByDefinitionId(skillId, frame);
			returnToParent();
			return;
		}
		if (availableField.getValue().isBlank() || unlockedField.getValue().isBlank()) {
			error = "自定义边框必须提供可用和已解锁状态纹理";
			return;
		}
		var frame = current.deepCopy();
		frame.addProperty("type", "texture");
		var data = frame.has("data") && frame.get("data").isJsonObject() ? frame.getAsJsonObject("data") : new JsonObject();
		data.remove("frame");
		setTexture(data, "available", availableField.getValue());
		setTexture(data, "affordable", affordableField.getValue());
		setTexture(data, "unlocked", unlockedField.getValue());
		setTexture(data, "locked", lockedField.getValue());
		setTexture(data, "excluded", excludedField.getValue());
		frame.add("data", data);
		document.setFrameByDefinitionId(skillId, frame);
		returnToParent();
	}

	private void setTexture(JsonObject data, String key, String value) {
		if (value.isBlank()) {
			data.remove(key);
		} else {
			data.addProperty(key, value.trim());
		}
	}

	private void returnToParent() {
		if (minecraft != null) {
			minecraft.setScreen(parent);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(parent, context, mouseX, mouseY, delta, width, height);
		context.fill(width / 2 - 148, 30, width / 2 + 148, 324, 0xff202630);
		UiDraw.centeredText(context, font, EditorLanguage.text("边框与状态纹理：" + skillId), width / 2, 38, 0xffffffff);
		label(context, "可用状态纹理", 135);
		label(context, "可购买纹理", 161);
		label(context, "已解锁纹理", 187);
		label(context, "锁定状态纹理", 213);
		label(context, "排斥状态纹理", 239);
		UiDraw.text(context, font, EditorLanguage.text("留空状态会沿用 Pufferfish 的回退规则"), width / 2 - 136, 260, 0xffaeb7c2);
		if (!error.isBlank()) {
			UiDraw.text(context, font, EditorLanguage.text(error), width / 2 - 136, 308, 0xffffb0a6);
		}
		super.extractRenderState(context, mouseX, mouseY, delta);
	}

	private void label(GuiGraphicsExtractor context, String text, int y) {
		UiDraw.text(context, font, EditorLanguage.text(text), width / 2 - 136, y, 0xffe2e6ea);
	}

	private static String stringAt(JsonObject object, String key, String fallback) {
		return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : fallback;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private EditorHistoryContext parentHistoryContext() {
		if (parent instanceof EditorHistoryContext context) return context;
		throw new IllegalStateException("Frame editor has no history context");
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
