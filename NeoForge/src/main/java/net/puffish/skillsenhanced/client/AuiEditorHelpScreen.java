package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.gui.screens.Screen;

/** AUI help sheet displayed above the editor without replacing its state. */
final class AuiEditorHelpScreen extends AuiEditorFormScreen {
	private final Screen parent;

	AuiEditorHelpScreen(Screen parent) {
		this.parent = parent;
		setOverlayParent(parent);
	}

	@Override protected String title() { return "编辑器操作说明"; }
	@Override protected int panelWidth() { return 900; }
	@Override protected String primaryActionLabel() { return "关闭"; }

	@Override
	protected void buildForm(Document page) {
		setContent(page, "<div class=\"form-columns\"><div class=\"form-column\"><div class=\"section-title\">画布操作</div>"
				+ "<p class=\"hint\">从技能库拖动技能到画布，可创建该定义的实例。</p>"
				+ "<p class=\"hint\">拖动画布空白处可平移；滚动鼠标滚轮可缩放。</p>"
				+ "<p class=\"hint\">按住 Shift 并在画布空白处拖动，可框选多个实例；拖动选中实例可整体移动。</p>"
				+ "<p class=\"hint\">已有选中实例时，按住 Shift 再框选会把新实例加入当前选择。</p>"
				+ "<p class=\"hint\">选中实例后按方向键，可将所有选中实例的 X 或 Y 坐标每次调整 1。</p>"
				+ "<p class=\"hint\">按 Ctrl+C 复制选中实例，Ctrl+V 粘贴；仅复制选中实例之间的连线。</p>"
				+ "<p class=\"hint\">框选实例后按 Delete 或 Backspace，可确认后批量删除实例及相关连线。</p>"
				+ "<p class=\"hint\">右键技能节点可编辑实例；点击技能库条目的 … 可编辑技能定义。</p>"
				+ "<p class=\"hint\">顶部“参考线”可开关横竖参考线并选择间距；按住 Alt 拖动可移动参考线，抓住单条线只移动该方向。</p>"
				+ "</div><div class=\"form-column\"><div class=\"section-title\">其他操作与保存</div>"
				+ "<p class=\"hint\">开启连线模式后依次点击两个节点创建连线；右键连线可删除。</p>"
				+ "<p class=\"hint\">Ctrl+S 仅保存数据包，不会重载资源包。</p>"
				+ "<p class=\"hint\">Ctrl+Z 撤销上一步编辑；Ctrl+Y 或 Ctrl+Shift+Z 重做。</p>"
				+ "<p class=\"hint\">双击画布空白处会将技能树居中到坐标 0,0，并重置为 100%。</p>"
				+ "<p class=\"hint\">鼠标位于画布时，右下角显示坐标；顶部 + / - 调整并记住编辑器界面缩放，独立于游戏缩放。</p>"
				+ "<p class=\"hint\">技能设置中的“浏览”可按名称或 ID 搜索物品和状态效果图标；经验设置提供击杀、钓鱼和合成预设。</p>"
				+ "<p class=\"hint\">奖励编辑里的“插入属性”可展开游戏内全部已注册属性，选择后写入奖励 JSON 的 data.attribute；非属性奖励会先转换成属性奖励。</p>"
				+ "<p class=\"hint\">分类设置中的删除会从当前世界编辑器数据包配置中移除分类引用；相关文件会保留，便于恢复。</p>"
				+ "<p class=\"hint\">“保存”只写入数据包；“保存并重载”写入后立即重载资源包；“资源包重载”不会保存当前编辑。关闭编辑器不会自动保存。</p></div></div>");
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		if (action.equals("save") || action.equals("back")) back();
	}

	@Override protected void back() { returnTo(parent); }
}
