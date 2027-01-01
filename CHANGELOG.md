# Changelog

## 1.1.0

- Reworked pixel-accurate node hit testing for Minecraft 26.1.2 to use GUI atlas advancement sprites instead of the removed `widgets.png` sheet.
- Unreadable masks now fall back to a small icon safe box instead of the full node rectangle, and item/effect icons get the same safe region.
- Tightened alpha thresholds and switched to full-resolution masks; cache entries are cleared on client resource reload.
- Replaced hardcoded AUI editor hit zones with DOM element bounds and removed coordinate-based footer action dispatch.

## 1.0.0

- First stable release for Minecraft 26.1.2 on NeoForge 26.1.2.130.
- Fixed the editor payload handlers being registered in the wrong direction, which made category requests fail with `Unknown editor payload action`.
- Fixed the AUI editor canvas viewport being captured before the first layout pass and becoming stale after a window resize; the graph, toolbar, library, and footer now relayout with the resized viewport.
- Verified the client through the main menu, the `NeoForgeTest` world, Pufferfish's skill tree, and the AUI editor; render diagnostics reported 3/3 sample skills and 3/3 connections on the canvas.

## 0.9.3

- Ported the 0.9.3 editor feature set to NeoForge 26.1.2 for Minecraft 26.1.2 (Java 25, official mappings, 26.1 render/input APIs).
- Added alignment guides with vertical/horizontal toggles, 4-256 px spacing, Alt-drag positioning, and offset reset.
- Added pixel-accurate hitboxes for the editor canvas and Pufferfish's own skill screen, with an optional hit-area overlay.
- Added an attribute picker to the reward editor that inserts any registered attribute into the reward JSON.
- Moved the ApricityUI screens and styles into its shared `screens` and `styles` namespaces.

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
