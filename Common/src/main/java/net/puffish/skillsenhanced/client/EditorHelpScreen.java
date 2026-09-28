package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Quick reference for the editor's mouse and keyboard controls. */
final class EditorHelpScreen extends Screen {
	private final Screen parent;
	private static final List<String> HELP = List.of(
			"从技能库拖动技能到画布，可创建该定义的实例。",
			"拖动画布空白处可平移；滚动鼠标滚轮可缩放。",
			"按住 Shift 并在画布空白处拖动，可框选多个实例；拖动选中实例可整体移动。",
			"右键技能节点可编辑实例；点击技能库条目的 … 可编辑技能定义。",
			"开启连线模式后依次点击两个节点创建连线；右键连线可删除。",
			"点击“保存并重载”后才会写入数据包并重载；关闭编辑器不会自动保存。"
	);

	EditorHelpScreen(Screen parent) {
		super(EditorLanguage.text("编辑器操作说明"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("关闭"), button -> back())
				.dimensions(width / 2 - 42, height / 2 + 88, 84, 20).build());
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(parent, context, mouseX, mouseY, delta, width, height);
		var left = width / 2 - 176;
		var top = height / 2 - 112;
		var right = width / 2 + 176;
		var bottom = height / 2 + 120;
		context.fill(left - 4, top - 4, right + 4, bottom + 4, 0x99000000);
		context.fill(left, top, right, bottom, 0xff202428);
		context.fill(left, top, right, top + 3, EditorTheme.current().primaryArgb());
		context.fill(left + 12, top + 34, right - 12, top + 35, 0xff41494e);
		context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top + 12, 0xffffffff);
		var y = top + 48;
		for (var line : HELP) {
			context.drawTextWithShadow(textRenderer, EditorLanguage.text("• " + line), left + 16, y, 0xffe2e6ea);
			y += 20;
		}
		super.render(context, mouseX, mouseY, delta);
	}

	private void back() {
		if (client != null) client.setScreen(parent);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			back();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean shouldPause() { return false; }
}
