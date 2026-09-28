package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.gui.screen.Screen;

/** AUI help sheet displayed above the editor without replacing its state. */
final class AuiEditorHelpScreen extends AuiEditorFormScreen {
	private final Screen parent;

	AuiEditorHelpScreen(Screen parent) {
		this.parent = parent;
		setOverlayParent(parent);
	}

	@Override protected String title() { return "编辑器操作说明"; }
	@Override protected int panelWidth() { return 440; }
	@Override protected String primaryActionLabel() { return "关闭"; }

	@Override
	protected void buildForm(Document page) {
		setContent(page, "<div class=\"section-title\">画布操作</div>"
				+ "<p class=\"hint\">从技能库拖动技能到画布，可创建该定义的实例。</p>"
				+ "<p class=\"hint\">拖动画布空白处可平移；滚动鼠标滚轮可缩放。</p>"
				+ "<p class=\"hint\">按住 Shift 并在画布空白处拖动，可框选多个实例；拖动选中实例可整体移动。</p>"
				+ "<p class=\"hint\">右键技能节点可编辑实例；点击技能库条目的 … 可编辑技能定义。</p>"
				+ "<p class=\"hint\">开启连线模式后依次点击两个节点创建连线；右键连线可删除。</p>"
				+ "<div class=\"section-title\">保存</div>"
				+ "<p class=\"hint\">点击“保存并重载”后才会写入数据包并重载；关闭编辑器不会自动保存。</p>");
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		if (action.equals("save") || action.equals("back")) back();
	}

	@Override protected void back() { returnTo(parent); }
}
