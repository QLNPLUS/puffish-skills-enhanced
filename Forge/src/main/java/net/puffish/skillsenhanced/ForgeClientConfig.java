package net.puffish.skillsenhanced;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ForgeClientConfig {
	private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

	public static final ForgeConfigSpec.BooleanValue CONFIRM_INSTANCE_DELETION = BUILDER
			.comment("Show a confirmation dialog before deleting skill instances.")
			.define("confirm_instance_deletion", false);

	public static final ForgeConfigSpec.BooleanValue PIXEL_ACCURATE_HITBOXES_EDITOR = BUILDER
			.comment("In the editor canvas, pick skill nodes by the pixels their frame and texture icon actually paint",
					"instead of a square bounding box. Overlapping layouts stay clickable; a rectangular pick is",
					"still used when no node paints under the cursor. Press Ctrl+F7 in the editor to see the hit areas.")
			.define("pixel_accurate_hitboxes_editor", false);

	public static final ForgeConfigSpec.BooleanValue PIXEL_ACCURATE_HITBOXES_SKILL_SCREEN = BUILDER
			.comment("In Pufferfish's own skill tree screen, narrow each node's clickable area to the pixels it",
					"actually paints. This also stops one click from triggering several overlapping skills at once.")
			.define("pixel_accurate_hitboxes_skill_screen", false);

	public static final ForgeConfigSpec.BooleanValue SHOW_HIT_BOXES = BUILDER
			.comment("Draw the editor's hit area overlay: a red box marks the rectangular pick, and the hovered",
					"node shows the pixels that are actually clickable. Works whether or not the switches above",
					"are enabled. This is a keybind-free toggle on purpose - ApricityUI owns F7 and Ctrl+F7.")
			.define("show_hit_boxes", false);

	public static final ForgeConfigSpec SPEC = BUILDER.build();

	private ForgeClientConfig() { }
}
