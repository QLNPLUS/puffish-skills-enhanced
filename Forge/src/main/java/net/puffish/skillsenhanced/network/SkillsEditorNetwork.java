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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class SkillsEditorNetwork {
	private static final String PROTOCOL = "1";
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
	}

	public static void openEditor(ServerPlayerEntity player, String documentJson) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenEditorS2C(documentJson));
	}

	public static void save(EditorDocument document) {
		CHANNEL.sendToServer(new SaveEditorC2S(document.toJson()));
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

	private record SaveEditorC2S(String json) {
		private static void encode(SaveEditorC2S message, PacketByteBuf buffer) {
			writeText(buffer, message.json());
		}

		private static SaveEditorC2S decode(PacketByteBuf buffer) {
			return new SaveEditorC2S(readText(buffer));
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
					EditorStore.save(document, server).whenComplete((ignored, error) -> server.execute(() -> {
						if (error == null) {
							player.sendMessage(net.minecraft.text.Text.literal("技能分类已保存并重载："
									+ document.getNamespace() + ":" + document.getCategoryId()), false);
						} else {
							var cause = error.getCause() == null ? error : error.getCause();
							player.sendMessage(net.minecraft.text.Text.literal("数据包已写入，但重载失败：" + cause.getMessage()), false);
						}
					}));
				} catch (IOException | RuntimeException exception) {
					player.sendMessage(net.minecraft.text.Text.literal("编辑器保存失败：" + exception.getMessage()), false);
				}
			});
			context.setPacketHandled(true);
		}
	}
}
