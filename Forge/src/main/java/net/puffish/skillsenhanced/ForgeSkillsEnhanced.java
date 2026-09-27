package net.puffish.skillsenhanced;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.puffish.skillsenhanced.network.SkillsEditorNetwork;
import net.puffish.skillsenhanced.server.EditorCommands;

@Mod(ForgeSkillsEnhanced.MOD_ID)
public final class ForgeSkillsEnhanced {
	public static final String MOD_ID = "puffish_skills_enhanced";

	public ForgeSkillsEnhanced() {
		SkillsEditorNetwork.register();
		MinecraftForge.EVENT_BUS.addListener(EditorCommands::register);
	}
}
