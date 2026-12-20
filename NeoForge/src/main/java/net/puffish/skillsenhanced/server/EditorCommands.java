package net.puffish.skillsenhanced.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.puffish.skillsenhanced.editor.EditorDocument;
import net.puffish.skillsenhanced.network.SkillsEditorNetwork;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.io.IOException;
import java.util.UUID;

public final class EditorCommands {
	private static final String DEFAULT_NAMESPACE = "puffish_skills_enhanced";

	private EditorCommands() { }

	public static void register(RegisterCommandsEvent event) {
		CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
		var category = Commands.literal("category")
				.then(Commands.literal("create")
						.then(Commands.argument("id", CategoryIdArgumentType.categoryId())
								.executes(context -> create(context.getSource(), DEFAULT_NAMESPACE,
										StringArgumentType.getString(context, "id")))
								.then(Commands.argument("category_id", CategoryIdArgumentType.categoryId())
										.executes(context -> create(context.getSource(),
												StringArgumentType.getString(context, "id"),
												StringArgumentType.getString(context, "category_id")))
								)
						)
				)
				.then(Commands.literal("open")
						.then(Commands.argument("id", CategoryIdArgumentType.categoryId())
								.executes(context -> open(context.getSource(), DEFAULT_NAMESPACE,
										StringArgumentType.getString(context, "id")))
								.then(Commands.argument("category_id", CategoryIdArgumentType.categoryId())
										.executes(context -> open(context.getSource(),
												StringArgumentType.getString(context, "id"),
												StringArgumentType.getString(context, "category_id")))
								)
						)
				);

		var editor = Commands.literal("editor")
				.executes(context -> openDefault(context.getSource()))
				.then(Commands.literal("open").executes(context -> openDefault(context.getSource())))
				.then(category);

		dispatcher.register(Commands.literal("puffish_skills_enhanced")
				.requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
				.then(editor)
		);
	}

	private static int create(CommandSourceStack source, String namespace, String id) {
		try {
			var server = source.getServer();
			var document = EditorStore.create(namespace, id, server);
			var player = source.getPlayer();
			EditorStore.save(document, server).whenComplete((ignored, error) -> server.execute(() -> {
				if (error != null) {
					var cause = error.getCause() == null ? error : error.getCause();
					source.sendFailure(Component.literal("编辑器创建后重载失败：" + cause.getMessage()));
					return;
				}
				if (player != null) {
					SkillsEditorNetwork.openEditor(player, document.toJson());
					player.sendSystemMessage(Component.literal("已创建并启用分类 " + namespace + ":" + id + "，正在打开编辑器。"));
				} else {
					source.sendSuccess(() -> Component.literal("已创建并启用分类 " + namespace + ":" + id + "。玩家可在游戏内打开它继续编辑。"), false);
				}
			}));
			return 1;
		} catch (IOException exception) {
			return failure(source, exception);
		}
	}

	private static int open(CommandSourceStack source, String namespace, String id) {
		try {
			var player = source.getPlayerOrException();
			var document = EditorStore.load(namespace, id, player.level().getServer());
			SkillsEditorNetwork.openEditor(player, document.toJson());
			return 1;
		} catch (IOException exception) {
			return failure(source, exception);
		} catch (Exception exception) {
			return failure(source, new IOException("此命令需要由玩家执行", exception));
		}
	}

	private static int openDefault(CommandSourceStack source) {
		try {
			var player = source.getPlayerOrException();
			var server = player.level().getServer();
			var categories = EditorStore.listCategories(server);
			EditorDocument document;
			if (categories.isEmpty()) {
				var draftId = "draft_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
				document = EditorDocument.createDraft(DEFAULT_NAMESPACE, draftId);
				player.sendSystemMessage(Component.literal("没有找到现有分类，已打开临时草稿；请在编辑器中导入或新建分类。"));
			} else {
				var firstCategory = categories.get(0);
				var separator = firstCategory.indexOf(':');
				if (separator <= 0 || separator == firstCategory.length() - 1) {
					throw new IOException("分类标识格式无效：" + firstCategory);
				}
				var namespace = firstCategory.substring(0, separator);
				var categoryId = firstCategory.substring(separator + 1);
				document = EditorStore.load(namespace, categoryId, server);
				player.sendSystemMessage(Component.literal("已打开默认分类 " + firstCategory + "；可在编辑器顶部切换分类。"));
			}
			SkillsEditorNetwork.openEditor(player, document.toJson());
			return 1;
		} catch (IOException exception) {
			return failure(source, exception);
		} catch (Exception exception) {
			return failure(source, new IOException("此命令需要由玩家执行", exception));
		}
	}

	private static int failure(CommandSourceStack source, IOException exception) {
		source.sendFailure(Component.literal("编辑器：" + exception.getMessage()));
		return 0;
	}
}
