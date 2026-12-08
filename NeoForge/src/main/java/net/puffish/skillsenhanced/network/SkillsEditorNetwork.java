package net.puffish.skillsenhanced.network;

import com.google.gson.JsonArray;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.DirectionalPayloadHandler;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.puffish.skillsenhanced.NeoForgeSkillsEnhanced;
import net.puffish.skillsenhanced.client.NeoForgeClientHooks;
import net.puffish.skillsenhanced.editor.EditorDocument;
import net.puffish.skillsenhanced.server.EditorStore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SkillsEditorNetwork {
	private static final String PROTOCOL = "5";
	private static final int MAX_DOCUMENT_BYTES = 1_000_000;
	private static final int MAX_CHUNK_BYTES = 24_000;
	private static final int MAX_CHUNKS = (MAX_DOCUMENT_BYTES + MAX_CHUNK_BYTES - 1) / MAX_CHUNK_BYTES;
	private static final Map<UUID, ChunkAssembly> SERVER_TRANSFERS = new HashMap<>();
	private static final Map<UUID, ChunkAssembly> CLIENT_TRANSFERS = new HashMap<>();

	private SkillsEditorNetwork() { }

	public static void register(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar registrar = event.registrar(PROTOCOL);
		registrar.playBidirectional(EditorPayload.TYPE, EditorPayload.CODEC,
				new DirectionalPayloadHandler<>(SkillsEditorNetwork::handleClientPayload,
						SkillsEditorNetwork::handleServerPayload));
	}

	public static void openEditor(ServerPlayerEntity player, String documentJson) {
		sendToPlayer(player, "open", documentJson, "", "", false);
	}

	public static void save(EditorDocument document) {
		sendToServer("save", document.toJson(), "", "", true);
	}

	public static void saveWithoutReload(EditorDocument document) {
		sendToServer("save", document.toJson(), "", "", false);
	}

	public static void reloadResources() {
		sendToServer("reload", "", "", "", false);
	}

	public static void requestCategories() {
		sendToServer("request_categories", "", "", "", false);
	}

	public static void importCategory(String namespace, String categoryId) {
		sendToServer("category_import", "", namespace, categoryId, false);
	}

	public static void createCategory(String namespace, String categoryId) {
		sendToServer("category_create", "", namespace, categoryId, false);
	}

	public static void deleteCategory(String namespace, String categoryId) {
		sendToServer("category_delete", "", namespace, categoryId, false);
	}

	private static void sendToServer(String action, String text, String namespace, String categoryId,
			boolean reloadResources) {
		byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		if (bytes.length > MAX_DOCUMENT_BYTES) {
			throw new IllegalArgumentException("Editor document exceeds the network limit");
		}
		UUID transferId = UUID.randomUUID();
		int chunks = chunkCount(bytes.length);
		for (int index = 0; index < chunks; index++) {
			PacketDistributor.sendToServer(payload(action, transferId, index, chunks, reloadResources,
					namespace, categoryId, bytes, index));
		}
	}

	private static void sendToPlayer(ServerPlayerEntity player, String action, String text, String namespace,
			String categoryId, boolean reloadResources) {
		byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		if (bytes.length > MAX_DOCUMENT_BYTES) {
			throw new IllegalArgumentException("Editor document exceeds the network limit");
		}
		UUID transferId = UUID.randomUUID();
		int chunks = chunkCount(bytes.length);
		for (int index = 0; index < chunks; index++) {
			PacketDistributor.sendToPlayer(player, payload(action, transferId, index, chunks, reloadResources,
					namespace, categoryId, bytes, index));
		}
	}

	private static int chunkCount(int length) {
		return Math.max(1, (length + MAX_CHUNK_BYTES - 1) / MAX_CHUNK_BYTES);
	}

	private static EditorPayload payload(String action, UUID transferId, int index, int count,
			boolean reloadResources, String namespace, String categoryId, byte[] bytes, int chunkIndex) {
		int start = chunkIndex * MAX_CHUNK_BYTES;
		int end = Math.min(start + MAX_CHUNK_BYTES, bytes.length);
		return new EditorPayload(action, transferId, index, count, reloadResources, namespace, categoryId,
				Arrays.copyOfRange(bytes, start, end));
	}

	private static void handleClientPayload(EditorPayload payload, IPayloadContext context) {
		context.enqueueWork(() -> {
			try {
				byte[] data = receiveChunk(CLIENT_TRANSFERS, payload.transferId(), payload);
				if (data == null) {
					return;
				}
				String text = new String(data, StandardCharsets.UTF_8);
				switch (payload.action()) {
					case "open" -> NeoForgeClientHooks.openEditor(text);
					case "categories" -> NeoForgeClientHooks.setCategories(text);
					case "closed" -> NeoForgeClientHooks.closeEditor();
					default -> throw new IOException("Unknown editor payload action");
				}
			} catch (IOException | RuntimeException exception) {
				throw new IllegalStateException("Could not handle editor payload", exception);
			}
		});
	}

	private static void handleServerPayload(EditorPayload payload, IPayloadContext context) {
		context.enqueueWork(() -> {
			if (!(context.player() instanceof ServerPlayerEntity player) || !player.hasPermissionLevel(2)) {
				return;
			}
			try {
				byte[] data = receiveChunk(SERVER_TRANSFERS, player.getUuid(), payload);
				if (data == null) {
					return;
				}
				handleServerAction(payload, new String(data, StandardCharsets.UTF_8), player);
			} catch (IOException | RuntimeException exception) {
				player.sendMessage(Text.literal("编辑器网络请求无效：" + exception.getMessage()), false);
			}
		});
	}

	private static byte[] receiveChunk(Map<UUID, ChunkAssembly> transfers, UUID key, EditorPayload payload)
			throws IOException {
		if (payload.chunkCount() < 1 || payload.chunkCount() > MAX_CHUNKS
				|| payload.chunkIndex() < 0 || payload.chunkIndex() >= payload.chunkCount()
				|| payload.data().length > MAX_CHUNK_BYTES) {
			throw new IOException("Invalid editor payload chunk bounds");
		}

		ChunkAssembly assembly = transfers.get(key);
		if (payload.chunkIndex() == 0) {
			assembly = new ChunkAssembly(payload);
			transfers.put(key, assembly);
		} else if (assembly == null) {
			throw new IOException("Editor payload is missing its first chunk");
		}

		if (!assembly.append(payload)) {
			return null;
		}
		transfers.remove(key);
		return assembly.bytes();
	}

	private static void handleServerAction(EditorPayload payload, String text, ServerPlayerEntity player) {
		var server = player.getServer();
		try {
			switch (payload.action()) {
				case "save" -> {
					var document = EditorDocument.fromJson(text);
					EditorStore.save(document, server, payload.reloadResources()).whenComplete((ignored, error) ->
							server.execute(() -> {
								if (error == null) {
									var result = payload.reloadResources() ? "已保存并重载：" : "已保存（资源包未重载）：";
									player.sendMessage(Text.literal("技能分类" + result
											+ document.getNamespace() + ":" + document.getCategoryId()), false);
								} else {
									var cause = error.getCause() == null ? error : error.getCause();
									player.sendMessage(Text.literal("数据包已写入，但资源包重载失败：" + cause.getMessage()), false);
								}
							}));
				}
				case "reload" -> EditorStore.reloadResources(server).whenComplete((ignored, error) -> server.execute(() -> {
					if (error == null) {
						player.sendMessage(Text.literal("资源包已重载（编辑器内容未保存）"), false);
					} else {
						var cause = error.getCause() == null ? error : error.getCause();
						player.sendMessage(Text.literal("资源包重载失败：" + cause.getMessage()), false);
					}
				}));
				case "request_categories" -> {
					var categories = new JsonArray();
					for (var category : EditorStore.listCategories(server)) {
						categories.add(category);
					}
					sendToPlayer(player, "categories", categories.toString(), "", "", false);
				}
				case "category_import" -> {
					var document = EditorStore.load(payload.namespace(), payload.categoryId(), server);
					openEditor(player, document.toJson());
					player.sendMessage(Text.literal("已导入并打开分类 "
							+ document.getNamespace() + ":" + document.getCategoryId()), false);
				}
				case "category_create" -> {
					var document = EditorStore.create(payload.namespace(), payload.categoryId(), server);
					EditorStore.save(document, server).whenComplete((ignored, actionError) -> server.execute(() -> {
						if (actionError != null) {
							sendCategoryError(player, "新分类写入数据包后重载失败", actionError);
							return;
						}
						openEditor(player, document.toJson());
						player.sendMessage(Text.literal("已创建并打开分类 "
								+ document.getNamespace() + ":" + document.getCategoryId()), false);
					}));
				}
				case "category_delete" -> EditorStore.deleteCategory(payload.namespace(), payload.categoryId(), server)
						.whenComplete((ignored, actionError) -> server.execute(() -> {
							if (actionError != null) {
								sendCategoryError(player, "删除分类后数据包重载失败", actionError);
								return;
							}
							closeEditor(player);
							player.sendMessage(Text.literal("已从当前世界的编辑器数据包中移除分类 "
									+ payload.namespace() + ":" + payload.categoryId()), false);
						}));
				default -> throw new IOException("未知的编辑器操作");
			}
		} catch (IOException | RuntimeException exception) {
			player.sendMessage(Text.literal("编辑器操作失败：" + exception.getMessage()), false);
		}
	}

	private static void closeEditor(ServerPlayerEntity player) {
		sendToPlayer(player, "closed", "", "", "", false);
	}

	private static void sendCategoryError(ServerPlayerEntity player, String prefix, Throwable error) {
		var cause = error.getCause() == null ? error : error.getCause();
		player.sendMessage(Text.literal(prefix + "：" + cause.getMessage()), false);
	}

	private static final class ChunkAssembly {
		private final String action;
		private final UUID transferId;
		private final int chunkCount;
		private final boolean reloadResources;
		private final String namespace;
		private final String categoryId;
		private final ByteArrayOutputStream output;
		private int nextChunk;

		private ChunkAssembly(EditorPayload first) {
			action = first.action();
			transferId = first.transferId();
			chunkCount = first.chunkCount();
			reloadResources = first.reloadResources();
			namespace = first.namespace();
			categoryId = first.categoryId();
			output = new ByteArrayOutputStream(Math.min(chunkCount * MAX_CHUNK_BYTES, MAX_DOCUMENT_BYTES));
		}

		private boolean append(EditorPayload payload) throws IOException {
			if (!transferId.equals(payload.transferId()) || !action.equals(payload.action())
					|| chunkCount != payload.chunkCount() || reloadResources != payload.reloadResources()
					|| !namespace.equals(payload.namespace()) || !categoryId.equals(payload.categoryId())
					|| nextChunk != payload.chunkIndex()) {
				throw new IOException("Editor payload chunks are out of order or inconsistent");
			}
			if (output.size() + payload.data().length > MAX_DOCUMENT_BYTES) {
				throw new IOException("Editor document exceeds the network limit");
			}
			output.write(payload.data());
			nextChunk++;
			return nextChunk == chunkCount;
		}

		private byte[] bytes() {
			return output.toByteArray();
		}
	}

	private record EditorPayload(String action, UUID transferId, int chunkIndex, int chunkCount,
			boolean reloadResources, String namespace, String categoryId, byte[] data) implements CustomPayload {
		private static final CustomPayload.Id<EditorPayload> TYPE = new CustomPayload.Id<>(
				Identifier.of(NeoForgeSkillsEnhanced.MOD_ID, "main"));
		private static final PacketCodec<PacketByteBuf, EditorPayload> CODEC =
				CustomPayload.codecOf(EditorPayload::write, EditorPayload::new);

		private EditorPayload(PacketByteBuf buffer) {
			this(buffer.readString(32), new UUID(buffer.readLong(), buffer.readLong()), buffer.readVarInt(),
					buffer.readVarInt(), buffer.readBoolean(), buffer.readString(256), buffer.readString(256),
					readChunk(buffer));
		}

		private void write(PacketByteBuf buffer) {
			buffer.writeString(action);
			buffer.writeLong(transferId.getMostSignificantBits());
			buffer.writeLong(transferId.getLeastSignificantBits());
			buffer.writeVarInt(chunkIndex);
			buffer.writeVarInt(chunkCount);
			buffer.writeBoolean(reloadResources);
			buffer.writeString(namespace);
			buffer.writeString(categoryId);
			buffer.writeVarInt(data.length);
			buffer.writeBytes(data);
		}

		private static byte[] readChunk(PacketByteBuf buffer) {
			int length = buffer.readVarInt();
			if (length < 0 || length > MAX_CHUNK_BYTES || length > buffer.readableBytes()) {
				throw new IllegalArgumentException("Invalid editor payload chunk length");
			}
			byte[] data = new byte[length];
			buffer.readBytes(data);
			return data;
		}

		@Override
		public CustomPayload.Id<EditorPayload> getId() {
			return TYPE;
		}
	}
}
