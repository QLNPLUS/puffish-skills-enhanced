package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import org.lwjgl.glfw.GLFW;

/** Native fallback confirmation for edits that must be saved or discarded. */
final class EditorUnsavedChangesScreen extends Screen {
	private static final int PANEL_WIDTH = 390;
	private final Screen parent;
	private final SkillsEditorScreen canvas;
	private final Runnable continueAction;
	private String error;

	EditorUnsavedChangesScreen(Screen parent, SkillsEditorScreen canvas, Runnable continueAction) {
		super(EditorLanguage.text("有未保存的数据"));
		this.parent = parent;
		this.canvas = canvas;
		this.continueAction = continueAction;
	}

	@Override
	protected void init() {
		clearWidgets();
		var panelWidth = Math.min(PANEL_WIDTH, width - 24);
		var left = (width - panelWidth) / 2;
		var top = (height - 112) / 2;
		var actionWidth = Math.min(104, (panelWidth - 40) / 3);
		var discardWidth = Math.min(126, (panelWidth - 40) / 3);
		var backWidth = Math.min(68, (panelWidth - 40) / 3);
		var gap = 6;
		var rowWidth = actionWidth + discardWidth + backWidth + gap * 2;
		var x = left + (panelWidth - rowWidth) / 2;
		var y = top + 78;
		addRenderableWidget(Button.builder(EditorLanguage.text("保存并继续"), button -> {
			if (canvas.saveForContinue()) {
				continueNow();
			} else {
				error = canvas.getStatus();
			}
		}).bounds(x, y, actionWidth, 20).build());
		x += actionWidth + gap;
		addRenderableWidget(Button.builder(EditorLanguage.text("不保存并继续"), button -> {
			canvas.discardUnsavedChanges();
			continueNow();
		})
				.bounds(x, y, discardWidth, 20).build());
		x += discardWidth + gap;
		addRenderableWidget(Button.builder(EditorLanguage.text("返回"), button -> back())
				.bounds(x, y, backWidth, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(parent, context, mouseX, mouseY, delta, width, height);
		var panelWidth = Math.min(PANEL_WIDTH, width - 24);
		var left = (width - panelWidth) / 2;
		var top = (height - 112) / 2;
		context.fill(left, top, left + panelWidth, top + 112, 0xff202428);
		context.fill(left, top, left + panelWidth, top + 3, EditorTheme.current().primaryArgb());
		context.fill(left + 12, top + 34, left + panelWidth - 12, top + 35, 0xff41494e);
		UiDraw.centeredText(context, font, title, width / 2, top + 13, 0xffffffff);
		UiDraw.centeredText(context, font,
				EditorLanguage.text("检测到尚未保存的修改。选择如何继续。"), width / 2, top + 48, 0xffd5dbde);
		if (error != null) {
			UiDraw.centeredText(context, font, EditorLanguage.text(error), width / 2, top + 63,
					EditorTheme.current().brightArgb());
		}
		super.extractRenderState(context, mouseX, mouseY, delta);
	}

	private void continueNow() {
		if (minecraft != null) {
			minecraft.setScreen(parent);
			continueAction.run();
		}
	}

	private void back() {
		if (minecraft != null) {
			minecraft.setScreen(parent);
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		int keyCode = event.key();
		int scanCode = event.scancode();
		int modifiers = event.modifiers();
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			back();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() { return false; }
}
