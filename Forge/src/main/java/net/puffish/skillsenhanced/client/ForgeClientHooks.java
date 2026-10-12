package net.puffish.skillsenhanced.client;

import com.google.gson.JsonParser;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.puffish.skillsenhanced.ForgeClientConfig;
import net.minecraft.client.gui.screen.Screen;
import net.minecraftforge.fml.ModList;
import net.puffish.skillsenhanced.editor.EditorDocument;
import net.puffish.skillsenhanced.network.SkillsEditorNetwork;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class ForgeClientHooks {
	private static final Logger LOGGER = LoggerFactory.getLogger("PufferfishSkillsEnhanced");
	private static final String AUI_SCREEN = "net.puffish.skillsenhanced.client.AuiSkillsEditorScreen";
	private static boolean clientResourceReloadInProgress;
	private static final CategoryActions CATEGORY_ACTIONS = new CategoryActions() {
		@Override
		public void requestCategories() {
			SkillsEditorNetwork.requestCategories();
		}

		@Override
		public void importCategory(String namespace, String categoryId) {
			SkillsEditorNetwork.importCategory(namespace, categoryId);
		}

		@Override
		public void createCategory(String namespace, String categoryId) {
			SkillsEditorNetwork.createCategory(namespace, categoryId);
		}

		@Override
		public void deleteCategory(String namespace, String categoryId) {
			SkillsEditorNetwork.deleteCategory(namespace, categoryId);
		}
	};

	private ForgeClientHooks() { }

	public static void openEditor(String json) {
		try {
			var document = EditorDocument.fromJson(json);
			var client = MinecraftClient.getInstance();
			BooleanSupplier confirmDeletion = ForgeClientConfig.CONFIRM_INSTANCE_DELETION::get;
			var auiScreen = ModList.get().isLoaded("apricityui") ? createAuiScreen(document, confirmDeletion) : null;
			client.setScreen(auiScreen != null ? auiScreen
					: new SkillsEditorScreen(document, SkillsEditorNetwork::save, SkillsEditorNetwork::saveWithoutReload,
							ForgeClientHooks::reloadResources, false, CATEGORY_ACTIONS, confirmDeletion));
			SkillsEditorNetwork.requestCategories();
		} catch (RuntimeException exception) {
			var client = MinecraftClient.getInstance();
			if (client.player != null) {
				client.player.sendMessage(EditorLanguage.text("无法打开技能编辑器：" + exception.getMessage()), false);
			}
		}
	}

	public static void reloadResources() {
		var client = MinecraftClient.getInstance();
		if (clientResourceReloadInProgress) {
			if (client.player != null) {
				client.player.sendMessage(EditorLanguage.text("客户端资源包正在重载"), false);
			}
			return;
		}
		clientResourceReloadInProgress = true;

		try {
			SkillsEditorNetwork.reloadResources();
		} catch (RuntimeException exception) {
			LOGGER.error("Could not request server data-pack reload", exception);
			if (client.player != null) {
				client.player.sendMessage(EditorLanguage.text("服务端数据包重载请求失败：" + exception.getMessage()), false);
			}
		}

		try {
			client.reloadResources().whenComplete((ignored, error) -> {
				if (error != null) {
					LOGGER.error("Could not reload client resource packs", error);
				}
				client.execute(() -> {
					clientResourceReloadInProgress = false;
					if (client.player == null) {
						return;
					}
					var message = error == null ? "客户端资源包已重载"
							: "客户端资源包重载失败：" + error.getMessage();
					client.player.sendMessage(EditorLanguage.text(message), false);
				});
			});
		} catch (RuntimeException exception) {
			clientResourceReloadInProgress = false;
			LOGGER.error("Could not start client resource-pack reload", exception);
			if (client.player != null) {
				client.player.sendMessage(EditorLanguage.text("客户端资源包重载失败：" + exception.getMessage()), false);
			}
		}
	}

	public static void setCategories(String json) {
		try {
			var array = JsonParser.parseString(json).getAsJsonArray();
			var categories = new ArrayList<String>();
			for (var entry : array) {
				if (entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString()) {
					categories.add(entry.getAsString());
				}
			}
			MinecraftClient.getInstance().execute(() -> {
				var screen = MinecraftClient.getInstance().currentScreen;
				if (screen instanceof SkillsEditorScreen editor) {
					editor.setAvailableCategories(categories);
				} else if (screen != null && screen.getClass().getName().equals(AUI_SCREEN)) {
					try {
						screen.getClass().getMethod("setAvailableCategories", java.util.List.class).invoke(screen, categories);
					} catch (ReflectiveOperationException exception) {
						LOGGER.warn("Could not update the AUI category selector", exception);
					}
				}
			});
		} catch (RuntimeException exception) {
			LOGGER.warn("Could not parse the available skill category list", exception);
		}
	}

	public static void closeEditor() {
		MinecraftClient.getInstance().execute(() -> {
			var client = MinecraftClient.getInstance();
			if (client.currentScreen instanceof SkillsEditorScreen
					|| client.currentScreen != null && (client.currentScreen.getClass().getName().startsWith(
							"net.puffish.skillsenhanced.client.Aui")
							|| client.currentScreen.getClass().getName().equals(
							"net.puffish.skillsenhanced.client.CategoryPropertiesScreen")
							|| client.currentScreen.getClass().getName().equals(
							"net.puffish.skillsenhanced.client.EditorUnsavedChangesScreen"))) {
				client.setScreen(null);
			}
		});
	}

	private static Screen createAuiScreen(EditorDocument document, BooleanSupplier confirmDeletion) {
		try {
			var screenClass = Class.forName(AUI_SCREEN, true, ForgeClientHooks.class.getClassLoader());
			var constructor = screenClass.getConstructor(EditorDocument.class, Consumer.class, CategoryActions.class,
					BooleanSupplier.class);
			return (Screen) constructor.newInstance(document, (Consumer<EditorDocument>) SkillsEditorNetwork::save,
					CATEGORY_ACTIONS, confirmDeletion);
		} catch (ReflectiveOperationException | LinkageError exception) {
			var cause = exception instanceof InvocationTargetException invocation && invocation.getCause() != null
					? invocation.getCause() : exception;
			LOGGER.warn("ApricityUI editor screen could not be loaded; using the built-in screen instead", cause);
			return null;
		}
	}
}
