package net.puffish.skillsenhanced.client;

import java.util.function.BooleanSupplier;

/** Loader modules install their client config values here without leaking loader types into Common. */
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

	public static void setEditorOverlayEnabled(BooleanSupplier supplier) {
		editorOverlayEnabled = supplier == null ? () -> false : supplier;
	}

	public static boolean editorEnabled() {
		return editorEnabled.getAsBoolean();
	}

	public static boolean skillScreenEnabled() {
		return skillScreenEnabled.getAsBoolean();
	}

	public static boolean editorOverlayEnabled() {
		return editorOverlayEnabled.getAsBoolean();
	}
}
