package net.puffish.skillsenhanced.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.List;
import java.util.Comparator;
import java.util.regex.Pattern;

/** Small runtime dictionary for the editor UI, following the active Minecraft language. */
public final class EditorLanguage {
	private static final Map<String, String> ENGLISH = translations();
	private static final List<Map.Entry<String, String>> ORDERED_TRANSLATIONS = ENGLISH.entrySet().stream()
			.sorted(Comparator.comparingInt((Map.Entry<String, String> entry) -> entry.getKey().length()).reversed())
			.toList();
	private static final Pattern HTML_TOKEN = Pattern.compile("(<[^>]+>|[^<]+)");

	private EditorLanguage() { }

	public static boolean isEnglish() {
		return MinecraftClient.getInstance().getLanguageManager().getLanguage().toLowerCase(Locale.ROOT).startsWith("en");
	}

	public static MutableText text(String text) {
		return Text.literal(translate(text));
	}

	public static String translate(String text) {
		if (text == null || text.isEmpty() || !isEnglish()) return text;
		var exact = ENGLISH.get(text);
		if (exact != null) return exact;
		var translated = text;
		for (var entry : ORDERED_TRANSLATIONS) {
			if (translated.contains(entry.getKey())) {
				translated = translated.replace(entry.getKey(), entry.getValue());
			}
		}
		return translated;
	}

	/** Translates HTML text nodes only, leaving user-entered values and element IDs untouched. */
	public static String translateHtml(String html) {
		if (html == null || html.isEmpty() || !isEnglish()) return html;
		var matcher = HTML_TOKEN.matcher(html);
		var result = new StringBuffer();
		while (matcher.find()) {
			var token = matcher.group();
			matcher.appendReplacement(result, MatcherQuote.quoteReplacement(token.startsWith("<") ? token : translate(token)));
		}
		matcher.appendTail(result);
		return result.toString();
	}

	private static Map<String, String> translations() {
		var values = new LinkedHashMap<String, String>();
		String[][] entries = {
			{"新增技能", "Add Skill"}, {"分类设置", "Category Settings"}, {"新建分类", "New Category"}, {"选择分类 ▾", "Select Category ▾"},
			{"主题颜色", "Theme Color"}, {"绿色", "Green"}, {"黄色", "Yellow"}, {"蓝色", "Blue"}, {"青色", "Cyan"},
			{"蓝紫色", "Blue Purple"}, {"粉红色", "Pink"}, {"正在切换主题…", "Applying theme…"},
			{"放大编辑器界面", "Zoom In Editor UI"}, {"缩小编辑器界面", "Zoom Out Editor UI"},
			{"导入分类", "Import Category"}, {"保存并重载", "Save & Reload"}, {"资源包重载", "Reload Resources"},
			{"参考线 ▾", "Guides ▾"}, {"参考线设置", "Guide Settings"}, {"竖向参考线", "Vertical Guides"},
			{"横向参考线", "Horizontal Guides"}, {"间距（像素）", "Spacing (px)"}, {"复位参考线位置", "Reset Guide Position"},
			{"按住 Alt 拖动画布可移动参考线", "Hold Alt and drag the canvas to move the guides"},
			{"参考线已关闭", "Guides off"}, {"参考线：横竖", "Guides: both axes"},
			{"参考线：仅竖向", "Guides: vertical only"}, {"参考线：仅横向", "Guides: horizontal only"},
			{"参考线位置：", "Guide position: "}, {"拖动以移动参考线，松开完成", "Drag to move the guides; release to finish"},
			{"间距减 4 像素", "Decrease spacing by 4 px"}, {"间距加 4 像素", "Increase spacing by 4 px"},
			{"插入属性 ▾", "Insert Attribute ▾"}, {"插入属性", "Insert Attribute"},
			{"展开游戏内全部已注册属性，选择后写入奖励 JSON 的 data.attribute。", "Lists every registered attribute; the selection is written to data.attribute in the reward JSON."},
			{"未找到已注册的属性。", "No registered attributes found."},
			{"已插入属性 ", "Inserted attribute "}, {"，保存后写入数据包。", "; save to write it to the data pack."},
			{"顶部“参考线”可开关横竖参考线并选择间距；按住 Alt 拖动可移动参考线，抓住单条线只移动该方向。", "The toolbar's Guides menu switches horizontal and vertical guides and picks the spacing; hold Alt and drag to move them, and grabbing a single line moves only that axis."},
			{"奖励编辑里的“插入属性”可展开游戏内全部已注册属性，选择后写入奖励 JSON 的 data.attribute；非属性奖励会先转换成属性奖励。", "Insert Attribute in the reward editor lists every registered attribute and writes the choice to data.attribute; other reward types are converted to an attribute reward first."},
			{"关闭", "Close"}, {"连线模式", "Connection Mode"},
			{"普通", "Normal"}, {"排斥", "Exclusive"}, {"双向", "Bidirectional"}, {"单向", "One-way"}, {"预览: ", "Preview: "},
			{"技能库", "Skill Library"}, {"拖入画布放置 · …编辑", "Drag onto canvas · … to edit"}, {"创建技能后会显示在这里", "Skills you create will appear here"},
			{"技能树编辑器 · 新建分类草稿", "Skill Tree Editor · New Category Draft"}, {"技能树编辑器", "Skill Tree Editor"},
			{"保存请求已发送，等待服务端重载", "Save request sent; waiting for server reload"},
			{"保存请求已发送，资源包尚未重载", "Save request sent; resources have not been reloaded yet."},
			{"资源包重载请求已发送；未保存的编辑内容不会写入数据包", "Resource reload requested; unsaved editor changes will not be written to the data pack."},
			{"已移动选中技能实例", "Moved selected skill instances by one coordinate unit."},
			{"保存", "Save"}, {"返回", "Back"},
			{"有未保存的数据", "Unsaved Changes"}, {"检测到尚未保存的修改。选择如何继续。", "There are unsaved changes. Choose how to continue."},
			{"保存并继续", "Save and Continue"}, {"不保存并继续", "Discard and Continue"},
			{"已丢弃未保存的更改", "Discarded unsaved changes"},
			{"命名空间", "Namespace"}, {"分类 ID", "Category ID"}, {"命名空间和分类 ID 不能为空。", "Namespace and category ID are required."},
			{"分类 ID 支持使用 / 创建子目录，例如 combat/weapon。", "Category IDs can use / to create nested folders, for example combat/weapon."},
			{"创建并打开", "Create & Open"}, {"取消", "Cancel"}, {"选择技能分类", "Select Skill Category"}, {"没有找到可用分类", "No categories found"},
			{"尚未找到可用分类", "No available categories found"}, {"请先选择要导入的分类", "Select a category to import first"},
			{"分类管理需要连接到服务端", "Category management requires a server connection"}, {"正在读取可用分类…", "Loading available categories…"},
			{"标题", "Title"}, {"说明", "Description"}, {"分类图标值", "Category Icon Value"}, {"图标类型: ", "Icon Type: "},
			{"背景", "Background"}, {"背景纹理", "Background Texture"}, {"自定义宽度", "Custom Width"}, {"自定义高度", "Custom Height"},
			{"背景格式: ", "Background: "}, {"原版平铺", "Vanilla Tiled"}, {"背景定位: ", "Background Position: "},
			{"点数与行为", "Points & Behavior"}, {"起始点数", "Starting Points"}, {"点数上限", "Points Limit"}, {"默认解锁: ", "Unlocked by Default: "},
			{"根技能互斥: ", "Exclusive Roots: "}, {"死亡时清空: ", "Erase on Death: "}, {"是", "Yes"}, {"否", "No"},
			{"经验设置… (已启用)", "Experience Settings… (Enabled)"}, {"配置经验… (未启用)", "Configure Experience… (Disabled)"},
			{"纹理尺寸和起始点数使用非负整数；留空点数上限表示不限制。", "Texture sizes and starting points must be non-negative integers. Leave the points limit blank for no limit."},
			{"此分类已有 exchange.json；Pufferfish 的经验与兑换配置不能同时启用。", "This category already has exchange.json; Pufferfish experience and exchange settings cannot both be enabled."},
			{"此分类已有 exchange.json；Pufferfish 不允许同时启用经验和兑换配置。", "This category already has exchange.json; Pufferfish does not allow experience and exchange settings together."},
			{"点数及纹理尺寸必须是有效整数；尺寸须大于 0。", "Points and texture sizes must be valid integers; sizes must be greater than 0."},
			{"点数及背景尺寸需为有效整数；纹理尺寸需大于 0", "Points and background dimensions must be valid integers; texture sizes must be greater than 0."},
			{"平铺", "Tiled"}, {"覆盖", "Fill"}, {"填充宽度", "Fit Width"}, {"填充高度", "Fit Height"}, {"原始尺寸", "Original Size"},
			{"实例设置", "Instance Settings"}, {"定义设置", "Definition Settings"}, {"编辑", "Edit"}, {"复制", "Copy"},
			{"根技能: 是", "Root Skill: Yes"}, {"根技能: 否", "Root Skill: No"},
			{"实例 ID", "Instance ID"}, {"X 坐标", "X Position"}, {"Y 坐标", "Y Position"}, {"复制技能实例", "Duplicate Instance"},
			{"删除实例", "Delete Instance"}, {"保存实例设置", "Save Instance"}, {"返回技能树", "Back to Skill Tree"}, {"图标值", "Icon Value"},
			{"浏览", "Browse"}, {"状态效果", "Status Effects"}, {"图标浏览器 · ", "Icon Browser · "},
			{"搜索 ID 或名称", "Search ID or Name"}, {"显示 ", "Showing "}, {" 个结果", " results"},
			{"（输入关键字缩小范围）", " (enter a search term to narrow results)"}, {"没有匹配的图标。", "No matching icons."},
			{"删除分类", "Delete Category"}, {"删除当前分类", "Delete Current Category"}, {"再次确认删除分类", "Click Again to Delete Category"},
			{"删除会从当前世界的编辑器数据包中移除分类；原始模组或数据包文件会保留。", "This removes the category from this world's editor data pack; original mod or data-pack files are retained."},
			{"删除会从当前世界编辑器数据包配置中移除分类引用；相关文件会保留，便于恢复。", "This removes the category reference from this world's editor data-pack config; the files are retained for recovery."},
			{"再次点击将从当前世界的编辑器数据包中移除该分类。", "Click again to remove the category from this world's editor data pack."},
			{"画布已居中并重置为 100%", "Canvas centered and reset to 100%"},
			{"边框与状态纹理…", "Frame & State Textures…"}, {"奖励编辑… (", "Edit Rewards… ("}, {"保存定义设置", "Save Definition"},
			{"删除定义", "Delete Definition"}, {"再次确认删除", "Click Again to Confirm"}, {"确认删除", "Confirm Delete"},
			{"再次确认删除定义和引用实例", "Click again to delete the definition and its instances"}, {"定义 ID", "Definition ID"},
			{"定义 ID 在本分类中唯一；同一个定义可被多个技能实例引用。删除定义会同时删除引用它的实例和连线。", "Definition IDs are unique in this category and can be shared by multiple instances. Deleting a definition also deletes its instances and connections."},
			{"边框与状态纹理", "Frame & State Textures"}, {"边框与状态纹理：", "Frame & State Textures: "}, {"边框与状态纹理 · ", "Frame & State Textures · "},
			{"可用", "Available"}, {"可购买", "Affordable"}, {"已解锁", "Unlocked"}, {"已锁定", "Locked"}, {"已排斥", "Excluded"},
			{"类型: ", "Type: "}, {"自定义纹理", "Custom Texture"}, {"原版 advancement", "Vanilla Advancement"}, {"原版边框: ", "Vanilla Frame: "},
			{"可用状态纹理", "Available Texture"}, {"可购买纹理", "Affordable Texture"}, {"已解锁纹理", "Unlocked Texture"}, {"锁定状态纹理", "Locked Texture"},
			{"排斥状态纹理", "Excluded Texture"}, {"留空状态会沿用 Pufferfish 的回退规则", "Blank states use Pufferfish's fallback behavior"},
			{"自定义边框必须提供可用和已解锁状态纹理", "Custom frames require Available and Unlocked textures"},
			{"自定义边框必须提供可用和已解锁状态纹理。", "Custom frames require Available and Unlocked textures."},
			{"advancement 使用 task、goal 或 challenge 边框。纹理模式至少需要填写可用和已解锁纹理；其余状态可留空并沿用原版回退规则。", "Advancement frames use task, goal, or challenge. Texture frames need Available and Unlocked textures; other states may use the vanilla fallback."},
			{"技能奖励", "Skill Rewards"}, {"技能奖励：", "Skill Rewards: "}, {"奖励列表", "Rewards"}, {"当前奖励 JSON", "Current Reward JSON"},
			{"添加奖励", "Add Reward"}, {"上移", "Move Up"}, {"下移", "Move Down"}, {"删除", "Delete"}, {"应用当前奖励", "Apply Reward"},
			{"快速选择原生类型", "Quick Select Built-in Type"}, {"奖励", "Reward"}, {"未知奖励", "Unknown Reward"}, {"属性奖励", "Attribute Reward"},
			{"命令奖励", "Command Reward"}, {"技能点奖励", "Points Reward"}, {"记分板奖励", "Scoreboard Reward"}, {"标签奖励", "Tag Reward"},
			{"属性 ID", "Attribute ID"}, {"数值", "Value"}, {"操作方式", "Operation"}, {"解锁后命令", "Immediate Command"},
			{"解锁命令", "Unlock Command"}, {"锁定命令", "Lock Command"}, {"目标分类 ID", "Target Category ID"}, {"给予点数", "Points to Grant"},
			{"记分板目标", "Scoreboard Objective"}, {"玩家标签", "Player Tag"}, {"操作: addition / multiply_base / multiply_total", "Operation: addition / multiply_base / multiply_total"},
			{"加载失败: 报错", "Load Failure: Error"}, {"加载失败: 警告", "Load Failure: Warning"}, {"类型: 自定义 JSON", "Type: Custom JSON"},
			{"尚无奖励。点击左侧“添加”创建奖励。", "No rewards yet. Click Add on the left to create one."},
			{"尚无奖励；添加后可以编辑内置或自定义奖励。", "No rewards yet. Add one to edit a built-in or custom reward."},
			{"完整编辑奖励对象，支持 Pufferfish 原生奖励和其他模组提供的奖励类型。保留 type、data、required 及扩展字段。", "Edit the full reward object, including Pufferfish built-in and other mod reward types. Keep type, data, required, and extension fields."},
			{"选择类型会填入一份可保存、可直接修改的默认 JSON。当前类型：", "Selecting a type fills in editable default JSON. Current type: "},
			{"编辑完整奖励 JSON（required 也在 JSON 内）", "Edit the full reward JSON (including required)"},
			{"请填写该奖励类型必需的数据", "Fill in the required data for this reward type"}, {"奖励 JSON 无效：", "Invalid reward JSON: "},
			{"JSON 顶层必须是对象", "The JSON top level must be an object"}, {"奖励数值格式无效：", "Invalid reward number: "},
			{"已创建可直接修改的命令奖励模板", "Created an editable command reward template"}, {"已更新当前奖励", "Updated the current reward"}, {"已删除奖励", "Deleted reward"},
			{"技能定义 · 标题、图标、门槛、奖励和边框", "Skill Definition · Title, Icon, Requirements, Rewards & Frame"},
			{"技能定义 · 标题和图标", "Skill Definition · Title and Icon"}, {"尺寸与解锁门槛", "Size and Unlock Requirements"},
			{"常用状态纹理", "Common State Textures"}, {"其他状态纹理", "Other State Textures"}, {"其他操作与保存", "Other Controls and Saving"},
			{"删除技能实例", "Delete Skill Instances"}, {"确认删除", "Confirm Delete"},
			{"确认删除选中的 ", "Confirm deleting "}, {" 个技能实例及其相关连线？", " selected skill instances and their connections?"},
			{"未被其他实例引用的技能定义也会一并移除。", "Skill definitions with no remaining instances are also removed."},
			{" 个技能实例及其连线？", " selected skill instances and their connections?"},
			{"未被其他实例引用的定义也会一并移除。", "Definitions with no remaining instances are also removed."},
			{"共 ", "Total "}, {" 个结果（仅渲染视口附近的图标）", " results (only nearby icons are rendered)"},
			{"请先框选一个或多个技能实例，再按 Delete 删除", "Marquee-select one or more skill instances, then press Delete"},
			{"所选技能实例已不存在", "The selected skill instances no longer exist"},
			{"已删除 ", "Deleted "}, {" 个选中技能实例及相关连线", " selected skill instances and their connections"},
			{"技能实例 · 画布上的节点", "Skill Instance · Canvas Node"}, {"实例 ID 在技能树中唯一；复制会创建共用同一技能定义的新节点。", "Instance IDs are unique in the tree. Duplicating creates a new node that shares the same definition."},
			{"坐标为整数；按住 Shift 拖动可取消 16 格吸附", "Coordinates are integers. Hold Shift while dragging to disable 16-unit snapping."},
			{"原生 size 同时缩放边框与图标", "The native size scales the frame and icon together"},
			{"size 须为有限的非负数；技能门槛和花费须为非负整数", "Size must be a finite non-negative number; requirements and cost must be non-negative integers"},
			{"size 须为有限的非负数；花费和门槛须为非负整数。", "Size must be a finite non-negative number; cost and requirements must be non-negative integers."},
			{"技能树编辑器 · 新建分类草稿", "Skill Tree Editor · New Category Draft"},
			{"编辑器操作说明", "Editor Controls"}, {"画布操作", "Canvas Controls"}, {"保存", "Saving"},
			{"从技能库拖动技能到画布，可创建该定义的实例。", "Drag a skill from the library onto the canvas to create an instance."},
			{"拖动画布空白处可平移；滚动鼠标滚轮可缩放。", "Drag empty canvas space to pan; use the mouse wheel to zoom."},
			{"按住 Shift 并在画布空白处拖动，可框选多个实例；拖动选中实例可整体移动。", "Hold Shift and drag on empty canvas space to select multiple instances; drag a selected instance to move them together."},
			{"框选实例后按 Delete 或 Backspace，可确认后批量删除实例及相关连线。", "After marquee-selecting instances, press Delete or Backspace to confirm deletion of the instances and their connections."},
			{"右键技能实例或技能库条目打开编辑、复制和删除菜单；多选后右键可批量修改定义、复制或删除。", "Right-click a skill instance or library entry for edit, copy, and delete actions; right-click a multi-selection to batch edit definitions, copy, or delete."},
			{"开启连线模式后依次点击两个节点创建连线；右键连线可删除。", "In Connection Mode, click two nodes in sequence to connect them; right-click a connection to delete it."},
			{"已有选中实例时，按住 Shift 再框选会把新实例加入当前选择。", "Hold Shift while marquee-selecting to add instances to the current selection."},
			{"双击画布空白处会将技能树居中到坐标 0,0，并重置为 100%。", "Double-click empty canvas to center the tree at 0,0 and reset canvas zoom to 100%."},
			{"开启像素命中后，节点只在当前边框或贴图图标的不透明像素上响应；纹理可读但像素透明时不会退回方框，重叠节点也能点到后方节点。命中区可视化与两项开关都在客户端配置里。",
					"With pixel picking enabled, nodes respond only on opaque pixels of the current frame or texture icon; readable transparent pixels do not fall back to a box, keeping overlapping nodes reachable. The two switches and hit area overlay live in the client config."},
			{"该像素命中默认关闭，需在客户端配置中分别开启编辑器与原技能树界面两项开关。",
					"Pixel-accurate picking is off by default; enable the editor and skill tree switches separately in the client config."},
			{"Ctrl+Z 撤销上一步编辑；Ctrl+Y 或 Ctrl+Shift+Z 重做。", "Ctrl+Z undoes the previous edit; Ctrl+Y or Ctrl+Shift+Z redoes it."},
			{"按 Ctrl+C 复制选中实例，Ctrl+V 粘贴；仅复制选中实例之间的连线。", "Press Ctrl+C to copy selected instances and Ctrl+V to paste; only connections between selected instances are copied."},
			{"已撤销", "Undone"}, {"已重做", "Redone"},
			{"没有可撤销的操作", "Nothing to undo"}, {"没有可重做的操作", "Nothing to redo"},
			{"请先点选或框选要复制的技能实例", "Select one or more skill instances to copy first"},
			{"剪贴板中没有技能实例；先选中技能并按 Ctrl+C", "No skill instances in the editor clipboard; select skills and press Ctrl+C first"},
			{"无法粘贴：技能定义已不存在", "Cannot paste: the skill definition no longer exists"},
			{"已复制 ", "Copied "}, {"已粘贴 ", "Pasted "}, {" 个技能实例及 ", " skill instances and "}, {" 条组内连线", " internal connections"},
			{"鼠标位于画布时，右下角显示坐标；顶部 + / - 调整并记住编辑器界面缩放。", "The lower-right corner shows canvas coordinates while hovered; top + / - changes and remembers editor UI zoom."},
			{"鼠标位于画布时，右下角显示坐标；顶部 + / - 调整并记住编辑器界面缩放，独立于游戏缩放。", "The lower-right corner shows canvas coordinates while hovered; top + / - changes and remembers editor UI zoom, independently from game UI scale."},
			{"技能设置中的“浏览”可按名称或 ID 搜索物品和状态效果图标；经验设置提供击杀、钓鱼和合成预设。", "In Skill Settings, use Browse to search for item and status-effect icons by name or ID; Experience Settings include presets for kills, fishing, and crafting."},
			{"分类设置中的删除会从当前世界编辑器数据包配置中移除分类引用；相关文件会保留，便于恢复。", "Deleting from Category Settings removes the category reference from this world's editor data-pack configuration; related files are retained for recovery."},
			{"技能设置可搜索物品和状态效果图标；经验设置提供击杀、钓鱼和合成预设。", "Skill settings can search item and status-effect icons; experience settings include kill, fishing, and crafting presets."},
			{"分类设置可移除当前世界编辑器数据包中的分类，原始模组或数据包文件会保留。", "Category Settings can remove a category from this world's editor data pack while retaining the original mod or data-pack files."},
			{"分类设置可从当前世界编辑器数据包配置中移除分类引用；相关文件会保留，便于恢复。", "Category Settings removes the category reference from this world's editor data-pack config; the files are retained for recovery."},
			{"“保存”只写入数据包；“保存并重载”写入后立即重载资源包；“资源包重载”不会保存当前编辑。关闭编辑器不会自动保存。",
					"Save writes the data pack without reloading; Save & Reload writes and reloads it; Reload Resources does not save current edits. Closing the editor does not save."},
			{"从左侧拖入技能；右键节点编辑属性", "Drag skills from the left; right-click nodes to edit"}, {"拖入画布放置 · …编辑", "Drag onto canvas · … to edit"},
			{"依次点击两个技能创建连线；右键连线可删除", "Click two skills in sequence to connect them; right-click a connection to delete it"},
			{"连线模式已关闭", "Connection Mode is off"}, {"新连线类型：排斥", "New connection type: exclusive"}, {"新连线类型：普通", "New connection type: normal"},
			{"新连线方向：双向", "New connection direction: bidirectional"}, {"新连线方向：单向", "New connection direction: one-way"},
			{"选中技能实例后按方向键，可将所有选中实例的 X 或 Y 坐标每次调整 1。", "With skill instances selected, press an arrow key to move them one unit along that axis."},
			{"Ctrl+S 仅保存数据包，不会重载资源包。", "Ctrl+S saves the data pack without reloading resources."},
			{"拖动鼠标框选技能实例", "Drag to select skill instances"}, {"框选中 ", "Selected "},
			{" 个技能实例；拖动其中任意节点可整体移动", " skill instances; drag any selected node to move the group"},
			{"已选 ", "Selected "}, {"；点击第二个技能完成连线", "; click a second skill to finish the connection"},
			{"已连接 ", "Connected "}, {"已创建技能定义 ", "Created skill definition "}, {"；从左侧拖入画布可创建实例", "; drag from the library onto the canvas to create an instance"},
			{"已放置技能 ", "Placed skill "}, {"（共用定义 ", " (shared definition "}, {"）", ")"},
			{"正在整体移动 ", "Moving "}, {" 个技能实例", " skill instances"}, {"已高亮显示所有使用定义 ", "Highlighted all instances using definition "},
			{"已删除技能实例 ", "Deleted skill instance "}, {"已删除技能定义 ", "Deleted skill definition "}, {"，同时删除了 ", ", and deleted "},
			{" 的技能实例", " skill instances"}, {"已复制技能实例 ", "Duplicated skill instance "}, {"分类标识格式无效：", "Invalid category identifier: "},
			{"正在创建分类 ", "Creating category "}, {"正在导入 ", "Importing "}, {"AUI 表单无法打开，已回退到原界面：", "Could not open the AUI form; returned to the built-in screen: "},
			{"这是临时草稿；请先导入分类或使用“新建分类”创建分类，再保存", "This is a temporary draft. Import or create a category before saving."},
			{"无法保存：", "Cannot save: "}, {"新技能", "New Skill"}, {"新建技能分类", "Create Skill Category"},
			{"例如 combat/weapon", "e.g. combat/weapon"},
			{"背景格式: 自定义", "Background: Custom"}, {"背景格式: 原版平铺", "Background: Vanilla Tiled"},
			{"背景定位: 原始尺寸", "Background Position: Original Size"}, {"图标类型: item", "Icon Type: item"},
			{"图标类型: effect", "Icon Type: effect"}, {"图标类型: texture", "Icon Type: texture"},
			{"经验设置", "Experience Settings"}, {"经验设置 · ", "Experience Settings · "}, {"死亡时重置经验: ", "Reset experience on death: "},
			{"每级经验类型: ", "Experience curve: "}, {"每级经验值（逗号分隔）", "Experience values (comma-separated)"},
			{"每级经验表达式", "Experience expression per level"}, {"每级经验表达式或数值列表", "Experience expression or value list"},
			{"经验来源 JSON 数组", "Experience sources JSON array"}, {"经验来源 JSON 数组（单行）", "Experience sources JSON array (single line)"},
			{"经验来源预设（点击后追加到 JSON）", "Experience source presets (click to append to JSON)"}, {"击杀生物 (+5)", "Kill a mob (+5)"},
			{"钓鱼 (+5)", "Catch a fish (+5)"}, {"合成铁剑 (+5)", "Craft an iron sword (+5)"},
			{"已添加预设；你可以继续编辑来源 JSON。", "Preset added; you can continue editing the source JSON."},
			{"请先修复经验来源 JSON，再添加预设：", "Fix the experience source JSON before adding a preset: "},
			{"等级上限（留空不限）", "Level limit (blank for none)"}, {"表达式可用 level；sources 可配置 type、data、team_sharing，支持其他模组提供的来源。", "Expressions can use level; each source can define type, data, and team_sharing, including types from other mods."},
			{"表达式支持使用 level 变量。", "Expressions can use the level variable."}, {"经验曲线不能为空。", "Experience curve cannot be blank."},
			{"每级经验值请输入逗号分隔的正整数。", "Enter positive integers separated by commas for experience values."},
			{"每级经验值须为正整数列表。", "Experience values must be a list of positive integers."}, {"经验来源必须是 JSON 数组。", "Experience sources must be a JSON array."},
			{"经验设置 JSON 无效：", "Invalid experience settings JSON: "}, {"最高等级（留空不限）", "Maximum level (blank for none)"},
			{"经验来源必须是对象。", "Each experience source must be an object."}, {"经验来源缺少 type。", "An experience source is missing its type."},
			{"保存经验设置", "Save Experience Settings"}, {"保存边框", "Save Frame"}, {"保存设置", "Save Settings"},
			{"分类设置 · ", "Category Settings · "}, {"分类设置：", "Category Settings: "}, {"图标类型: ", "Icon Type: "},
			{"技能属性", "Skill Properties"}, {"技能设置 · ", "Skill Settings · "}, {"技能定义设置：", "Skill Definition Settings: "}, {"技能实例设置：", "Skill Instance Settings: "},
			{"定义设置 ·", "Definition Settings ·"}, {"实例设置 ·", "Instance Settings ·"}, {"实例设置 · ", "Instance Settings · "}, {"定义设置 · ", "Definition Settings · "},
			{"已更新分类设置", "Updated category settings"}, {"已更新技能定义 ", "Updated skill definition "}, {"已更新技能实例 ", "Updated skill instance "},
			{"复制实例", "Duplicate Instance"}, {"复制失败：找不到技能定义", "Could not duplicate: skill definition not found"},
			{"未设置", "Not set"}, {"锁定", "Locked"}, {"宽", "Width"}, {"高", "Height"},
			{"物品", "Item"}, {"效果", "Effect"}, {"纹理", "Texture"}, {"所需技能", "Required Skills"},
			{"所需点数", "Required Points"}, {"花费点数", "Cost"}, {"已花费点数门槛", "Spent Points Requirement"},
			{"排斥门槛", "Exclusion Requirement"}, {"已删除所选连线", "Deleted the selected connection"},
			{"已清除技能选择", "Cleared skill selection"}, {"已连接 ", "Connected "},
			{"右键技能节点可打开属性菜单并删除技能", "Right-click a skill node to edit its properties or delete it"},
			{"技能定义不存在：", "Skill definition not found: "}, {"experience.json 可设置等级曲线、上限、来源和死亡重置", "experience.json can define the level curve, limit, sources, and death reset"},
			{"注意：此分类还包含 exchange.json，经验和兑换不能同时启用。", "This category also has exchange.json; experience and exchange cannot both be enabled."},
			{"检测到 exchange.json。Pufferfish 不允许经验与兑换配置同时启用；保存需要先移除该兑换配置。", "Found exchange.json. Pufferfish cannot enable experience and exchange together; remove the exchange config before saving."},
			{"每级经验值请输入逗号分隔的正整数。", "Enter positive integers separated by commas for experience values."},
			{"经验来源必须是 JSON 数组", "Experience sources must be a JSON array"}, {"等级上限须为正整数；每级经验值须为正整数列表", "Level limit and experience values must be positive integers"},
			{"删除定义及引用实例 (", "Delete Definition and Instances ("}, {"再次点击将删除此定义及其 ", "Click again to delete this definition and its "},
			{"再次点击将删除定义及其 ", "Click again to delete the definition and its "}, {" 个技能实例和对应连线。", " instances and their connections."},
			{"引用定义: ", "Definition: "}, {"删除定义及引用实例", "Delete Definition and Instances"},
			{"从左侧拖入技能；右键节点编辑属性", "Drag a skill from the left; right-click a node to edit it"},
			{"给予物品示例：命令设置为 give @s minecraft:diamond。", "Item reward example: set the command to give @s minecraft:diamond."},
			{"选择类型会填入一份可保存、可直接修改的默认 JSON。当前类型：", "Selecting a type fills in editable default JSON. Current type: "},
			{"自定义", "Custom"}, {"自定义状态纹理", "Custom State Textures"}, {"根技能: ", "Root Skill: "},
			{"技能定义 · ", "Skill Definition · "}, {"（共用定义）", " (shared definition)"}, {"X 和 Y 坐标必须是整数。", "X and Y coordinates must be integers."},
			{"。第三方类型可直接编辑 JSON 的 type 字段。", ". For third-party types, edit the JSON type field directly."},
			{"标签", "Tag"}, {"点数", "Points"}, {"记分板", "Scoreboard"}, {"命令", "Command"}, {"属性", "Attribute"}, {"添加", "Add"},
			{"奖励编辑 · ", "Edit Rewards · "}, {"此分类已有 exchange.json；Pufferfish 的经验与兑换配置不能同时启用", "This category already has exchange.json; experience and exchange settings cannot both be enabled."},
			{"分类图标 ID", "Category Icon ID"}, {"根技能互斥", "Exclusive Root Skills"}, {"默认解锁", "Unlocked by Default"}, {"死亡时清空", "Clear on Death"},
			{" 个经验来源必须是对象。", " experience source must be an object."}, {" 个经验来源缺少 type。", " experience source is missing its type."},
			{" 个经验来源必须是对象", " experience source must be an object"}, {" 个经验来源缺少 type", " experience source is missing its type"}, {"第 ", "Entry "},
			{"表达式可使用 level 变量。来源数组中的每项可填写来源 type、data 和 team_sharing；完整 JSON 可兼容其他模组添加的来源类型。", "Expressions can use level. Each source entry can define type, data, and team_sharing; the JSON also supports source types added by other mods."},
			{"此分类已有 exchange.json；Pufferfish 不允许同时启用经验和兑换配置", "This category already has exchange.json; Pufferfish does not allow experience and exchange settings together."},
			{"每级经验曲线不能为空", "Experience curve cannot be empty"}, {"技能边框", "Skill Frame"},
			{"定义改名会同步更新所有技能实例的 definition 引用", "Renaming a definition updates the definition reference in every skill instance"},
			{"花费", "Cost"}, {"需要点数", "Required Points"}, {"需要技能数", "Required Skill Count"}, {"需要排斥数", "Required Exclusions"},
			{"需要已花点数", "Required Spent Points"}, {"原生 size", "Native size"}, {"无法打开技能编辑器：", "Could not open the skill editor: "},
			{"X 和 Y 坐标必须是整数", "X and Y coordinates must be integers"},
			{"无法放置技能：定义已不存在", "Cannot place skill: its definition no longer exists"}, {"已", "Done"}
		};
		for (var entry : entries) values.put(entry[0], entry[1]);
		return java.util.Collections.unmodifiableMap(values);
	}

	/** Isolated to avoid a dependency on regex replacement semantics at call sites. */
	private static final class MatcherQuote {
		private static String quoteReplacement(String value) {
			return java.util.regex.Matcher.quoteReplacement(value);
		}
	}
}
