package net.puffish.skillsenhanced.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.puffish.skillsenhanced.ForgeSkillsEnhanced;
import net.puffish.skillsenhanced.client.ForgeClientHooks;
import net.puffish.skillsenhanced.editor.EditorDocument;
import net.puffish.skillsenhanced.server.EditorStore;
import com.google.gson.JsonArray;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class SkillsEditorNetwork {
	private static final String PROTOCOL = "4";
	private static final int MAX_DOCUMENT_BYTES = 1_000_000;
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
			Objects.requireNonNull(Identifier.of(ForgeSkillsEnhanced.MOD_ID, "main")),
			() -> PROTOCOL,
			PROTOCOL::equals,
			PROTOCOL::equals
	);
	private static boolean registered;

	private SkillsEditorNetwork() { }

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		CHANNEL.registerMessage(0, OpenEditorS2C.class, OpenEditorS2C::encode, OpenEditorS2C::decode,
				OpenEditorS2C::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(1, SaveEditorC2S.class, SaveEditorC2S::encode, SaveEditorC2S::decode,
				SaveEditorC2S::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(2, RequestCategoriesC2S.class, RequestCategoriesC2S::encode, RequestCategoriesC2S::decode,
				RequestCategoriesC2S::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(3, CategoryListS2C.class, CategoryListS2C::encode, CategoryListS2C::decode,
				CategoryListS2C::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(4, CategoryActionC2S.class, CategoryActionC2S::encode, CategoryActionC2S::decode,
				CategoryActionC2S::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(5, EditorClosedS2C.class, EditorClosedS2C::encode, EditorClosedS2C::decode,
				EditorClosedS2C::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(6, ReloadResourcesC2S.class, ReloadResourcesC2S::encode, ReloadResourcesC2S::decode,
				ReloadResourcesC2S::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
	}

	public static void openEditor(ServerPlayerEntity player, String documentJson) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenEditorS2C(documentJson));
	}

	public static void save(EditorDocument document) {
		CHANNEL.sendToServer(new SaveEditorC2S(document.toJson(), true));
	}

	public static void saveWithoutReload(EditorDocument document) {
		CHANNEL.sendToServer(new SaveEditorC2S(document.toJson(), false));
	}

	public static void reloadResources() {
		CHANNEL.sendToServer(new ReloadResourcesC2S());
	}

	public static void requestCategories() {
		CHANNEL.sendToServer(new RequestCategoriesC2S());
	}

	public static void importCategory(String namespace, String categoryId) {
		CHANNEL.sendToServer(new CategoryActionC2S("import", namespace, categoryId));
	}

	public static void createCategory(String namespace, String categoryId) {
		CHANNEL.sendToServer(new CategoryActionC2S("create", namespace, categoryId));
	}

	public static void deleteCategory(String namespace, String categoryId) {
		CHANNEL.sendToServer(new CategoryActionC2S("delete", namespace, categoryId));
	}

	private static void writeText(PacketByteBuf buffer, String text) {
		var bytes = text.getBytes(StandardCharsets.UTF_8);
		if (bytes.length > MAX_DOCUMENT_BYTES) {
			throw new IllegalArgumentException("Editor document exceeds the network limit");
		}
		buffer.writeVarInt(bytes.length);
		buffer.writeBytes(bytes);
	}

	private static String readText(PacketByteBuf buffer) {
		var length = buffer.readVarInt();
		if (length < 0 || length > MAX_DOCUMENT_BYTES || length > buffer.readableBytes()) {
			throw new IllegalArgumentException("Invalid editor document length");
		}
		var bytes = new byte[length];
		buffer.readBytes(bytes);
		return new String(bytes, StandardCharsets.UTF_8);
	}

	private record OpenEditorS2C(String json) {
		private static void encode(OpenEditorS2C message, PacketByteBuf buffer) {
			writeText(buffer, message.json());
		}

		private static OpenEditorS2C decode(PacketByteBuf buffer) {
			return new OpenEditorS2C(readText(buffer));
		}

		private static void handle(OpenEditorS2C message, Supplier<NetworkEvent.Context> supplier) {
			var context = supplier.get();
			context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
					() -> () -> ForgeClientHooks.openEditor(message.json())));
			context.setPacketHandled(true);
		}
	}

	private record SaveEditorC2S(String json, boolean reloadResources) {
		private static void encode(SaveEditorC2S message, PacketByteBuf buffer) {
			writeText(buffer, message.json());
			buffer.writeBoolean(message.reloadResources());
		}

		private static SaveEditorC2S decode(PacketByteBuf buffer) {
			return new SaveEditorC2S(readText(buffer), buffer.readBoolean());
		}

		private static void handle(SaveEditorC2S message, Supplier<NetworkEvent.Context> supplier) {
			var context = supplier.get();
			context.enqueueWork(() -> {
				var player = context.getSender();
				if (player == null || !player.hasPermissionLevel(2)) {
					return;
				}
				try {
					var document = EditorDocument.fromJson(message.json());
					var server = player.getServer();
					EditorStore.save(document, server, message.reloadResources()).whenComplete((ignored, error) -> server.execute(() -> {
						if (error == null) {
							var result = message.reloadResources() ? "已保存并重载：" : "已保存（资源包未重载）：";
							player.sendMessage(net.minecraft.text.Text.literal("技能分类" + result
									+ document.getNamespace() + ":" + document.getCategoryId()), false);
						} else {
							var cause = error.getCause() == null ? error : error.getCause();
							player.sendMessage(net.minecraft.text.Text.literal("数据包已写入，但资源包重载失败：" + cause.getMessage()), false);
						}
					}));
				} catch (IOException | RuntimeException exception) {
					player.sendMessage(net.minecraft.text.Text.literal("编辑器保存失败：" + exception.getMessage()), false);
				}
			});
			context.setPacketHandled(true);
		}
	}

	private record ReloadResourcesC2S() {
		private static void encode(ReloadResourcesC2S message, PacketByteBuf buffer) { }

		private static ReloadResourcesC2S decode(PacketByteBuf buffer) {
			return new ReloadResourcesC2S();
		}

		private static void handle(ReloadResourcesC2S message, Supplier<NetworkEvent.Context> supplier) {
			var context = supplier.get();
			context.enqueueWork(() -> {
				var player = context.getSender();
				if (player == null || !player.hasPermissionLevel(2)) {
					return;
				}
				var server = player.getServer();
				try {
					EditorStore.reloadResources(server).whenComplete((ignored, error) -> server.execute(() -> {
						if (error == null) {
							player.sendMessage(net.minecraft.text.Text.literal("资源包已重载（编辑器内容未保存）"), false);
						} else {
							var cause = error.getCause() == null ? error : error.getCause();
							player.sendMessage(net.minecraft.text.Text.literal("资源包重载失败：" + cause.getMessage()), false);
						}
					}));
				} catch (IOException | RuntimeException exception) {
					player.sendMessage(net.minecraft.text.Text.literal("资源包重载失败：" + exception.getMessage()), false);
				}
			});
			context.setPacketHandled(true);
		}
	}

	private record RequestCategoriesC2S() {
		private static void encode(RequestCategoriesC2S message, PacketByteBuf buffer) { }

		private static RequestCategoriesC2S decode(PacketByteBuf buffer) {
			return new RequestCategoriesC2S();
		}

		private static void handle(RequestCategoriesC2S message, Supplier<NetworkEvent.Context> supplier) {
			var context = supplier.get();
			context.enqueueWork(() -> {
				var player = context.getSender();
				if (player == null || !player.hasPermissionLevel(2)) {
					return;
				}
				try {
					var categories = new JsonArray();
					for (var category : EditorStore.listCategories(player.getServer())) {
						categories.add(category);
					}
					CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CategoryListS2C(categories.toString()));
				} catch (IOException | RuntimeException exception) {
					player.sendMessage(net.minecraft.text.Text.literal("读取技能分类失败：" + exception.getMessage()), false);
				}
			});
			context.setPacketHandled(true);
		}
	}

	private record CategoryListS2C(String json) {
		private static void encode(CategoryListS2C message, PacketByteBuf buffer) {
			writeText(buffer, message.json());
		}

		private static CategoryListS2C decode(PacketByteBuf buffer) {
			return new CategoryListS2C(readText(buffer));
		}

		private static void handle(CategoryListS2C message, Supplier<NetworkEvent.Context> supplier) {
			var context = supplier.get();
			context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
					() -> () -> ForgeClientHooks.setCategories(message.json())));
			context.setPacketHandled(true);
		}
	}

	private record EditorClosedS2C() {
		private static void encode(EditorClosedS2C message, PacketByteBuf buffer) { }

		private static EditorClosedS2C decode(PacketByteBuf buffer) {
			return new EditorClosedS2C();
		}

		private static void handle(EditorClosedS2C message, Supplier<NetworkEvent.Context> supplier) {
			var context = supplier.get();
			context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
					() -> ForgeClientHooks::closeEditor));
			context.setPacketHandled(true);
		}
	}

	private record CategoryActionC2S(String action, String namespace, String categoryId) {
		private static void encode(CategoryActionC2S message, PacketByteBuf buffer) {
			writeText(buffer, message.action());
			writeText(buffer, message.namespace());
			writeText(buffer, message.categoryId());
		}

		private static CategoryActionC2S decode(PacketByteBuf buffer) {
			return new CategoryActionC2S(readText(buffer), readText(buffer), readText(buffer));
		}

		private static void handle(CategoryActionC2S message, Supplier<NetworkEvent.Context> supplier) {
			var context = supplier.get();
			context.enqueueWork(() -> {
				var player = context.getSender();
				if (player == null || !player.hasPermissionLevel(2)) {
					return;
				}
				var server = player.getServer();
				try {
					EditorDocument target;
					if (message.action().equals("import")) {
						// Import means switch the editor's in-memory document only. Unsaved edits
						// to the previous category are discarded; only the Save button writes.
						target = EditorStore.load(message.namespace(), message.categoryId(), server);
						openEditor(player, target.toJson());
						player.sendMessage(net.minecraft.text.Text.literal("已导入并打开分类 "
								+ target.getNamespace() + ":" + target.getCategoryId()), false);
					} else if (message.action().equals("create")) {
						target = EditorStore.create(message.namespace(), message.categoryId(), server);
						EditorStore.save(target, server).whenComplete((saved, actionError) -> server.execute(() -> {
							if (actionError != null) {
								sendCategoryError(player, "新分类写入数据包后重载失败", actionError);
								return;
							}
							openEditor(player, target.toJson());
							player.sendMessage(net.minecraft.text.Text.literal("已创建并打开分类 "
									+ target.getNamespace() + ":" + target.getCategoryId()), false);
						}));
					} else if (message.action().equals("delete")) {
						EditorStore.deleteCategory(message.namespace(), message.categoryId(), server)
								.whenComplete((ignored, actionError) -> server.execute(() -> {
									if (actionError != null) {
										sendCategoryError(player, "删除分类后数据包重载失败", actionError);
										return;
									}
									CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new EditorClosedS2C());
									player.sendMessage(net.minecraft.text.Text.literal("已从当前世界的编辑器数据包中移除分类 "
											+ message.namespace() + ":" + message.categoryId()), false);
								}));
					} else {
						throw new IOException("未知的分类操作");
					}
				} catch (IOException | RuntimeException exception) {
					player.sendMessage(net.minecraft.text.Text.literal("分类操作失败：" + exception.getMessage()), false);
				}
			});
			context.setPacketHandled(true);
		}
	}

	private static void sendCategoryError(ServerPlayerEntity player, String prefix, Throwable error) {
		var cause = error.getCause() == null ? error : error.getCause();
		player.sendMessage(net.minecraft.text.Text.literal(prefix + "：" + cause.getMessage()), false);
	}
}
