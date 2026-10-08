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
			"已有选中实例时，按住 Shift 再框选会把新实例加入当前选择。",
			"选中技能实例后按方向键，可将所有选中实例的 X 或 Y 坐标每次调整 1。",
			"Ctrl+S 仅保存数据包，不会重载资源包。",
			"Ctrl+Z 撤销上一步编辑；Ctrl+Y 或 Ctrl+Shift+Z 重做。",
			"按 Ctrl+C 复制选中实例，Ctrl+V 粘贴；仅复制选中实例之间的连线。",
			"右键技能节点可编辑实例；点击技能库条目的 … 可编辑技能定义。",
			"开启连线模式后依次点击两个节点创建连线；右键连线可删除。",
			"双击画布空白处会将技能树居中到坐标 0,0，并重置为 100%。",
			"开启像素命中后，节点只在当前边框或贴图图标的不透明像素上响应；纹理可读但像素透明时不会退回方框，重叠节点也能点到后方节点。命中区可视化与两项开关都在客户端配置里。",
			"该像素命中默认关闭，需在客户端配置中分别开启编辑器与原技能树界面两项开关。",
			"鼠标位于画布时，右下角显示坐标；顶部 + / - 调整并记住编辑器界面缩放，独立于游戏缩放。",
			"技能设置可搜索物品和状态效果图标；经验设置提供击杀、钓鱼和合成预设。",
			"分类设置可从当前世界编辑器数据包配置中移除分类引用；相关文件会保留，便于恢复。",
			"“保存”只写入数据包；“保存并重载”写入后立即重载资源包；“资源包重载”不会保存当前编辑。关闭编辑器不会自动保存。"
	);

	EditorHelpScreen(Screen parent) {
		super(EditorLanguage.text("编辑器操作说明"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		var panelHeight = panelHeight();
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("关闭"), button -> back())
				.dimensions(width / 2 - 42, height / 2 + panelHeight / 2 - 29, 84, 20).build());
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(parent, context, mouseX, mouseY, delta, width, height);
		var left = width / 2 - 176;
		var panelHeight = panelHeight();
		var top = height / 2 - panelHeight / 2;
		var right = width / 2 + 176;
		var bottom = top + panelHeight;
		context.fill(left - 4, top - 4, right + 4, bottom + 4, 0x99000000);
		context.fill(left, top, right, bottom, 0xff202428);
		context.fill(left, top, right, top + 3, EditorTheme.current().primaryArgb());
		context.fill(left + 12, top + 34, right - 12, top + 35, 0xff41494e);
		context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top + 12, 0xffffffff);
		var y = top + 38;
		for (var line : HELP) {
			var wrapped = textRenderer.wrapLines(EditorLanguage.text("• " + line), 336);
			for (var text : wrapped) {
				context.drawTextWithShadow(textRenderer, text, left + 16, y, 0xffe2e6ea);
				y += 11;
			}
		}
		super.render(context, mouseX, mouseY, delta);
	}

	private int panelHeight() {
		var lines = 0;
		for (var line : HELP) {
			lines += Math.max(1, textRenderer.wrapLines(EditorLanguage.text("• " + line), 336).size());
		}
		return Math.min(Math.max(150, 58 + lines * 11 + 35), Math.max(160, height - 24));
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
