package net.puffish.skillsenhanced;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.puffish.skillsenhanced.client.SkillHitBoxSettings;
import net.puffish.skillsenhanced.network.SkillsEditorNetwork;
import net.puffish.skillsenhanced.server.EditorCommands;

@Mod(ForgeSkillsEnhanced.MOD_ID)
public final class ForgeSkillsEnhanced {
	public static final String MOD_ID = "puffish_skills_enhanced";

	public ForgeSkillsEnhanced() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ForgeClientConfig.SPEC);
		SkillHitBoxSettings.setEditorEnabled(ForgeClientConfig.PIXEL_ACCURATE_HITBOXES_EDITOR::get);
		SkillHitBoxSettings.setSkillScreenEnabled(ForgeClientConfig.PIXEL_ACCURATE_HITBOXES_SKILL_SCREEN::get);
		SkillsEditorNetwork.register();
		MinecraftForge.EVENT_BUS.addListener(EditorCommands::register);
	}
}
