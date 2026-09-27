package net.puffish.skillsenhanced.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.puffish.skillsenhanced.editor.EditorDocument;
import net.puffish.skillsenhanced.network.SkillsEditorNetwork;

public final class ForgeClientHooks {
	private ForgeClientHooks() { }

	public static void openEditor(String json) {
		try {
			var document = EditorDocument.fromJson(json);
			MinecraftClient.getInstance().setScreen(new SkillsEditorScreen(document, SkillsEditorNetwork::save));
		} catch (RuntimeException exception) {
			var client = MinecraftClient.getInstance();
			if (client.player != null) {
				client.player.sendMessage(Text.literal("无法打开技能编辑器：" + exception.getMessage()), false);
			}
		}
	}
}
