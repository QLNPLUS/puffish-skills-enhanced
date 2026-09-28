package net.puffish.skillsenhanced.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.client.gui.screen.Screen;
import net.minecraftforge.fml.ModList;
import net.puffish.skillsenhanced.editor.EditorDocument;
import net.puffish.skillsenhanced.network.SkillsEditorNetwork;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.InvocationTargetException;
import java.util.function.Consumer;

public final class ForgeClientHooks {
	private static final Logger LOGGER = LoggerFactory.getLogger("PufferfishSkillsEnhanced");
	private static final String AUI_SCREEN = "net.puffish.skillsenhanced.client.AuiSkillsEditorScreen";

	private ForgeClientHooks() { }

	public static void openEditor(String json) {
		try {
			var document = EditorDocument.fromJson(json);
			var client = MinecraftClient.getInstance();
			var auiScreen = ModList.get().isLoaded("apricityui") ? createAuiScreen(document) : null;
			client.setScreen(auiScreen != null ? auiScreen : new SkillsEditorScreen(document, SkillsEditorNetwork::save));
		} catch (RuntimeException exception) {
			var client = MinecraftClient.getInstance();
			if (client.player != null) {
				client.player.sendMessage(Text.literal("无法打开技能编辑器：" + exception.getMessage()), false);
			}
		}
	}

	private static Screen createAuiScreen(EditorDocument document) {
		try {
			var screenClass = Class.forName(AUI_SCREEN, true, ForgeClientHooks.class.getClassLoader());
			var constructor = screenClass.getConstructor(EditorDocument.class, Consumer.class);
			return (Screen) constructor.newInstance(document, (Consumer<EditorDocument>) SkillsEditorNetwork::save);
		} catch (ReflectiveOperationException | LinkageError exception) {
			var cause = exception instanceof InvocationTargetException invocation && invocation.getCause() != null
					? invocation.getCause() : exception;
			LOGGER.warn("ApricityUI editor screen could not be loaded; using the built-in screen instead", cause);
			return null;
		}
	}
}
