# Pufferfish's Skills Enhanced

独立 Forge 附属 mod，为 Pufferfish's Skills 提供游戏内技能树编辑器。它以当前世界的数据包为保存目标，不修改或复制原 mod 的代码。

## 当前支持

- Minecraft 1.20.1 / Forge 47.x / Java 17
- 依赖 Pufferfish's Skills 0.19.1 或更高版本
- 管理员指令创建和打开分类
- 画布拖动技能、缩放、平移与创建/删除普通或排斥连线
- 右键技能编辑标题、说明、图标、边框、花费、门槛和命令奖励
- 分类面板编辑标题、图标、背景、起始点数和分类规则
- 保存后写入当前存档 `datapacks/puffish_skills_enhanced`，自动启用数据包并触发重载

## 指令

```text
/puffish_skills_enhanced editor category create <id>
/puffish_skills_enhanced editor category open <id>
/puffish_skills_enhanced editor category create <namespace> <id>
/puffish_skills_enhanced editor category open <namespace> <id>
```

不带 namespace 时默认使用 `puffish_skills_enhanced`。编辑指令要求管理员权限；category ID 支持由 `/` 分隔的路径。

## 构建

需要 JDK 17。Forge 模组产物位于 `Forge/build/libs/`。
