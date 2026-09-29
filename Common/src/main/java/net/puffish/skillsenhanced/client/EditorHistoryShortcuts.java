package net.puffish.skillsenhanced.client;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/** Shared keyboard shortcut decoding for document history. */
public final class EditorHistoryShortcuts {
	private EditorHistoryShortcuts() { }

	public enum Command {
		NONE,
		UNDO,
		REDO
	}

	public static Command commandFor(int keyCode, int modifiers) {
		if ((modifiers & GLFW.GLFW_MOD_CONTROL) == 0) {
			return Command.NONE;
		}
		if (keyCode == GLFW.GLFW_KEY_Z) {
			return (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? Command.REDO : Command.UNDO;
		}
		if (keyCode == GLFW.GLFW_KEY_Y) {
			return Command.REDO;
		}
		return Command.NONE;
	}

	public static boolean hasControlModifier(int modifiers) {
		return (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
	}

	/** Handles a history shortcut from a popup and returns to the editor after a restore. */
	public static boolean handleKeyPress(EditorHistoryContext context, int keyCode, int modifiers) {
		var command = commandFor(keyCode, modifiers);
		if (command == Command.NONE) {
			return false;
		}
		if (context.applyHistoryCommand(command)) {
			MinecraftClient.getInstance().setScreen(context.historyRootScreen());
		}
		return true;
	}
}
