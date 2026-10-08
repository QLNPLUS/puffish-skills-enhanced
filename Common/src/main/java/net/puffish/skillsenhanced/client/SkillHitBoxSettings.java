package net.puffish.skillsenhanced.client;

import java.util.function.BooleanSupplier;

/**
 * Runtime switches for the pixel-accurate skill hit boxes.
 *
 * <p>The editor canvas and Pufferfish's own skill tree are toggled separately: the editor is where a densely
 * packed layout is laid out by hand, while the skill tree is what a player clicks during play, and the two can
 * want different feel. The loader module's client config installs the suppliers at mod construction; keeping
 * them lazy avoids coupling Common to loader config APIs, while the loader determines when edits are reloaded.
 */
public final class SkillHitBoxSettings {
	private static BooleanSupplier editorEnabled = () -> false;
	private static BooleanSupplier skillScreenEnabled = () -> false;
	private static BooleanSupplier editorOverlayEnabled = () -> false;

	private SkillHitBoxSettings() { }

	public static void setEditorEnabled(BooleanSupplier supplier) {
		editorEnabled = supplier == null ? () -> false : supplier;
	}

	public static void setSkillScreenEnabled(BooleanSupplier supplier) {
		skillScreenEnabled = supplier == null ? () -> false : supplier;
	}

	public static boolean editorEnabled() {
		return editorEnabled.getAsBoolean();
	}

	public static boolean skillScreenEnabled() {
		return skillScreenEnabled.getAsBoolean();
	}

	/**
	 * The editor's hit area overlay. A config switch rather than a keybind: ApricityUI claims both F7 and
	 * Ctrl+F7 for its own devtools, and the editor never sees the key press at all.
	 */
	public static void setEditorOverlayEnabled(BooleanSupplier supplier) {
		editorOverlayEnabled = supplier == null ? () -> false : supplier;
	}

	public static boolean editorOverlayEnabled() {
		return editorOverlayEnabled.getAsBoolean();
	}
}
