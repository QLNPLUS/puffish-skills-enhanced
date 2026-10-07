package net.puffish.skillsenhanced.client;

import java.util.function.BooleanSupplier;

/**
 * Runtime switches for the pixel-accurate skill hit boxes.
 *
 * <p>The editor canvas and Pufferfish's own skill tree are toggled separately: the editor is where a densely
 * packed layout is laid out by hand, while the skill tree is what a player clicks during play, and the two can
 * want different feel. The loader module's client config installs the suppliers at mod construction; keeping
 * them lazy means a config edit takes effect without reopening the game.
 */
public final class SkillHitBoxSettings {
	private static BooleanSupplier editorEnabled = () -> false;
	private static BooleanSupplier skillScreenEnabled = () -> false;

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
}
