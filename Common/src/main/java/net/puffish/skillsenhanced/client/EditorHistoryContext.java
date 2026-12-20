package net.puffish.skillsenhanced.client;

import net.puffish.skillsenhanced.editor.EditorDocument;
import net.minecraft.client.gui.screens.Screen;

/** Connects an editor popup back to the canvas and top-level editor screen. */
interface EditorHistoryContext {
	EditorDocument historyDocument();
	SkillsEditorScreen historyCanvas();
	Screen historyRootScreen();

	default boolean applyHistoryCommand(EditorHistoryShortcuts.Command command) {
		var root = historyRootScreen();
		if (root != this && root instanceof EditorHistoryContext context) {
			return context.applyHistoryCommand(command);
		}
		return historyCanvas().applyHistoryCommand(command);
	}
}
