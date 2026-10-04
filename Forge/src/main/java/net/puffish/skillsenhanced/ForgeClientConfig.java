package net.puffish.skillsenhanced;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ForgeClientConfig {
	private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

	public static final ForgeConfigSpec.BooleanValue CONFIRM_INSTANCE_DELETION = BUILDER
			.comment("Show a confirmation dialog before deleting skill instances.")
			.define("confirm_instance_deletion", false);

	public static final ForgeConfigSpec SPEC = BUILDER.build();

	private ForgeClientConfig() { }
}
