# Changelog

## 1.1.0

- Improved pixel-accurate node hit testing: unreadable masks now fall back to a small icon safe box instead of the full node rectangle, item/effect icons get the same safe region, alpha thresholds are stricter, and masks use full resolution.
- Replaced hardcoded AUI editor hit zones with DOM element bounds and removed coordinate-based footer action dispatch.

## 1.0.0

- First stable release for Minecraft 1.20.1 on Forge 47.4.0.
- Fixed the AUI editor canvas viewport being captured before the first layout pass and becoming stale after a window resize; the graph, toolbar, library, and footer now relayout with the resized viewport.

## 0.9.3

- Added canvas alignment guides. The toolbar's Guides menu switches horizontal and vertical guides on and off separately and sets their pixel spacing from presets or ±4 steps. Guides stay locked to canvas coordinates, so panning and zooming move them with the graph; hold Alt and drag to move the guide pattern (grabbing a single line moves only that axis), and Reset Guide Position returns them to the canvas origin.
- Added an Insert Attribute dropdown to the reward editor that lists every attribute registered by the game and its mods. Choosing one writes it into the reward JSON as `data.attribute` and adds the default `value` and `operation`; a reward of another type is converted to an attribute reward first, keeping reward-level fields such as `required`.

## 0.9.2

- Fixed the editor's resource reload action so it refreshes client-enabled packs, including textures and models, while still reloading the server skill data pack.

## 0.9.1

- Added opt-in `pixel_accurate_hitboxes_editor` and `pixel_accurate_hitboxes_skill_screen` client config switches, both off by default. When enabled, a skill node's clickable area follows the opaque pixels of its currently displayed frame and texture icon instead of a square bounding box, so densely packed layouts (such as tessellated diamond frames) no longer hide nodes behind a neighbour's transparent corner. Known-transparent pixels stay unclickable; a rectangular pick is kept only when the mask cannot be read.
- With the editor switch on, overlapping nodes are picked from the topmost drawn one downwards, in the canvas and in the hover highlight.
- Added a `show_hit_boxes` client config switch that draws the editor's hit areas: a red box marks the rectangular pick, and the hovered node shows the pixels that are actually clickable. It works whether or not the picking switches are enabled. A keybind was tried first and abandoned: ApricityUI claims both F7 and Ctrl+F7 for its own devtools, so the editor never receives the key.
- Enabling the skill tree switch also stops one click from triggering several overlapping skills at once in Pufferfish's own screen.
- When KubeJS is installed, saving a category now writes it into the KubeJS data directory (`kubejs/data`) instead of the world's `datapacks` folder, so it is shared across every world and managed alongside your other KubeJS data. Without KubeJS, saving behaves as before and writes to the current world's `datapacks/puffish_skills_enhanced`. Existing categories in a world's `datapacks` folder keep loading normally.

## 0.9.0

- Drag a skill definition onto an existing instance to replace its definition while preserving its position and connections; dropping onto empty canvas still creates a new instance. These changes can be undone.
- Fixed skill-library icon display and improved nested editor window layering, including the icon browser and frame settings.

## 0.8.0

- Arrow keys move selected skill instances by one coordinate unit, and Ctrl+S saves without reloading resources.
- Shift-click selection changes are applied on release; Shift-drag keeps the selection and precisely moves instances.
- Deleting the last instance now preserves its reusable skill definition.
- Split saving, saving with a resource reload, and reloading resources into separate actions.

## 0.7.0

- Shift-click skill instances to add them to or remove them from the current selection.
- Skill selection changes, including marquee selection, can now be undone and redone.

## 0.6.0

- Added right-click menus to skill library entries and placed instances for editing, copying, and deleting.
- Copying a definition preserves its full settings and creates an ID ending in `_copy`; copied instance selections retain their internal connections.
- Context-menu deletions are immediate and can be undone; scaled node frames and icons now use a consistent transform.

## 0.5.0

- Added the ability to change an instance's skill definition while preserving its position and connections, with batch editing for selected instances.
- Instance deletion is now immediate by default and remains undoable; a client setting can enable confirmation dialogs.

## 0.4.0

- Added an optional F8 render diagnostics HUD and a stage-by-stage performance report.
- Moved status-effect previews into AUI's native texture pipeline, with a potion fallback when an effect texture is unavailable.
- Improved large skill-tree rendering by reusing graph snapshots and culling off-screen content.
- Improved icon browsing responsiveness and kept long item IDs within their cards.

## 0.3.0

- Added undo and redo shortcuts for category, skill definition, and skill instance edits.
- Added Ctrl+C and Ctrl+V to copy and paste selected skill instances, including connections between copied instances.
- Added marquee selection and confirmation before deleting selected skill instances.
- Improved icon browser responsiveness when browsing large icon collections.
- Improved tooltip placement and editor form layouts, and completed the English help text.
- Made ApricityUI 1.2.0 or later a required client dependency.

## 0.2.0

- Added an in-game icon browser for finding and selecting skill icons.
- Improved skill, reward, and category editing forms and help text.

## 0.1.0

- Added in-game visual editing for categories, skill nodes, connections, and rewards.
- Added saving editor changes to the current world's data pack with automatic reload.
- Added support for Minecraft 1.20.1 Forge and Pufferfish's Skills 0.18.3 or later.
