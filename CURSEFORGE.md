# 可视化技能树编辑器

An in-game visual skill tree editor add-on for Pufferfish's Skills. Create and edit categories without hand-editing every data pack JSON file.

为 Pufferfish's Skills 提供游戏内技能树编辑器。你可以创建或导入分类，在画布上摆放技能、调整连线，并编辑技能定义、奖励和分类设置。

## Features

- Create a new skill category or import an existing one from supported data packs.
- Edit skill definitions, rewards, frames, icons, costs, requirements, and descriptions.
- Place skill instances on the canvas, adjust node coordinates, connect nodes, and move groups of selected skills together.
- Toggle vertical/horizontal alignment guides with adjustable spacing and Alt-drag positioning.
- Optionally use pixel-accurate node hitboxes in the editor and Pufferfish's own skill screen.
- Edit category backgrounds and experience settings, then save the result to the current world data pack.
- Uses ApricityUI for the redesigned interface; ApricityUI is required on clients.

## Requirements

- Minecraft 26.1.2
- NeoForge 26.1.2.x for Minecraft 26.1.2
- Pufferfish's Skills 0.19.2 or newer
- ApricityUI 1.3.2 or newer is required on clients

## Opening the editor

Run this command as an operator:

```text
/puffish_skills_enhanced editor
```

This opens the first available category. If none are available, it opens a draft so you can create or import a category from the editor. You can also open a specific category:

```text
/puffish_skills_enhanced editor category open <id>
```

## Saving

The editor writes categories to the current world's `datapacks/puffish_skills_enhanced` data pack. Use **Save and Reload** to save the edits and reload data packs. Category edits are not written until you use the save button.

## Compatibility notes

This is an add-on for Pufferfish's Skills. It does not include or replace Pufferfish's Skills. ApricityUI provides the editor interface and is required on clients.
