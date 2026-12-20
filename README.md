# 可视化技能树编辑器

独立 NeoForge 附属 mod，为 Pufferfish's Skills 提供游戏内技能树编辑器。它以当前世界的数据包为保存目标，不修改或复制原 mod 的代码。

## 当前支持

- Minecraft 26.1.2 / NeoForge 26.1.2.x / Java 25
- 依赖 Pufferfish's Skills 0.19.2 或更高版本
- 必需客户端前置 ApricityUI 1.3.2 或更高版本：技能树主界面和分类、技能、边框、奖励表单使用 AUI；画布沿用 Minecraft 原生绘制以匹配 Pufferfish 样式
- 管理员指令创建和打开分类
- 画布使用 Pufferfish's Skills 风格的 advancement 边框、真实物品/效果/纹理图标、分类背景和带箭头连线
- 画布支持预览锁定、可用、可购买、已解锁和排斥状态
- 画布对齐参考线：横竖开关、4–256px 间距、Alt 拖动定位与复位
- 可选像素级命中：编辑器画布与 Pufferfish 原技能树界面按纹理实际不透明像素响应，并提供命中区可视化
- 右键技能编辑标题、说明、图标、原生 `size`、边框、花费和技能门槛
- 独立奖励窗口可管理顺序、增删内置奖励，并以 JSON 编辑其他模组的自定义奖励
- 奖励编辑可从注册表插入任意属性（`data.attribute`）
- 分类面板编辑图标、原版平铺背景或自定义背景及其缩放方式
- 分类经验设置支持等级上限、死亡时重置、每级经验表达式或数值列表，以及可扩展的经验来源 JSON
- 保存后写入当前存档 `datapacks/puffish_skills_enhanced`，自动启用数据包并触发重载

## 奖励示例

Pufferfish's Skills 使用命令奖励发放物品，例如在技能解锁时给予玩家一颗钻石：

```json
{
  "type": "puffish_skills:command",
  "data": {
    "command": "give @s minecraft:diamond"
  }
}
```

新增命令奖励时，编辑器会自动填入这个可直接修改的示例。

## 指令

```text
/puffish_skills_enhanced editor
/puffish_skills_enhanced editor open
/puffish_skills_enhanced editor category create <id>
/puffish_skills_enhanced editor category open <id>
/puffish_skills_enhanced editor category create <namespace> <id>
/puffish_skills_enhanced editor category open <namespace> <id>
```

直接打开指令会载入首个可用分类；如果没有分类，会打开临时草稿，可从编辑器内新建或导入分类。草稿不会自动写入数据包。不带 namespace 时默认使用 `puffish_skills_enhanced`。编辑指令要求管理员权限；category ID 支持由 `/` 分隔的路径。

## 构建

需要 JDK 25。NeoForge 模组产物位于 `NeoForge/build/libs/`，文件名形如
`puffish-skills-enhanced-neoforge-26.1.2-0.9.3.jar`。Minecraft 26.1.2 已不再混淆，
构建使用 Architectury Loom 的 `loom-no-remap` 模式，无需 Yarn 映射。
