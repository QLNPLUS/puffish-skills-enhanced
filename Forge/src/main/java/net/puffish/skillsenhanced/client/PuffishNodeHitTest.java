package net.puffish.skillsenhanced.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import net.puffish.skillsmod.api.Skill;
import net.puffish.skillsmod.client.config.ClientFrameConfig;
import net.puffish.skillsmod.client.config.ClientIconConfig;
import net.puffish.skillsmod.client.config.skill.ClientSkillConfig;
import net.puffish.skillsmod.client.config.skill.ClientSkillDefinitionConfig;
import net.puffish.skillsenhanced.client.NodeHitMaskCache.TextureLayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Translates Pufferfish's own frame and icon configuration into the same pixel masks the editor canvas uses,
 * so the stock skill tree stops letting one node's transparent corner swallow a neighbour's visible body.
 */
public final class PuffishNodeHitTest {
	private static final NodeHitMaskCache MASKS = new NodeHitMaskCache();
	private static final Identifier WIDGETS_TEXTURE =
			Identifier.of("minecraft", "textures/gui/advancements/widgets.png");
	private static final int ADVANCEMENT_FRAME_SIZE = 26;
	private static final int ADVANCEMENT_SHEET_SIZE = 256;
	private PuffishNodeHitTest() { }

	public static void clearMasks() {
		MASKS.clear();
	}

	/** A texture region plus its half extent in node units, before the node's own scale is applied. */
	private record Layer(TextureLayer texture, float nodeHalf) { }

	/**
	 * True when the point sits inside the node's rectangular pick box but on no pixel this node paints. Only the
	 * current frame state is sampled, matching Pufferfish's renderer; unreadable masks fall back to a small
	 * icon-centred safe box instead of the full node rectangle.
	 */
	public static boolean outsidePaintedPixels(ClientSkillConfig skill, ClientSkillDefinitionConfig definition,
			Skill.State state, int worldX, int worldY) {
		if (!SkillHitBoxSettings.skillScreenEnabled() || state == null) {
			return false;
		}
		var layers = layers(definition, state);
		var client = MinecraftClient.getInstance();
		var size = definition.size();
		var sawReadableLayer = false;
		for (var layer : layers) {
			var half = Math.round(layer.nodeHalf() * size);
			var outcome = MASKS.contains(client, layer.texture(), skill.x(), skill.y(), half, worldX, worldY);
			if (outcome == NodeHitMaskCache.Result.HIT) {
				return false;
			}
			if (outcome == NodeHitMaskCache.Result.MISS) {
				sawReadableLayer = true;
			}
		}
		var textureIcon = definition.icon() instanceof ClientIconConfig.TextureIconConfig;
		if (sawReadableLayer && textureIcon) {
			return true;
		}
		return !insideIconSafeBox(skill, size, worldX, worldY);
	}

	private static boolean insideIconSafeBox(ClientSkillConfig skill, float size, int worldX, int worldY) {
		var half = Math.max(1, Math.round(8.0F * size));
		return Math.abs(worldX - skill.x()) < half && Math.abs(worldY - skill.y()) < half;
	}

	private static List<Layer> layers(ClientSkillDefinitionConfig definition, Skill.State state) {
		var layers = new ArrayList<Layer>();
		var frame = definition.frame();
		if (frame instanceof ClientFrameConfig.AdvancementFrameConfig advancement) {
			var u = advancement.frame().getTextureV();
			var v = state == Skill.State.UNLOCKED ? 128 : 154;
			add(layers, TextureLayer.sheet(WIDGETS_TEXTURE, u, v, ADVANCEMENT_FRAME_SIZE,
					ADVANCEMENT_FRAME_SIZE, ADVANCEMENT_SHEET_SIZE, ADVANCEMENT_SHEET_SIZE), 13f);
		} else if (frame instanceof ClientFrameConfig.TextureFrameConfig texture) {
			var available = texture.availableTexture();
			var current = switch (state) {
				case LOCKED -> texture.lockedTexture().orElse(available);
				case AVAILABLE -> available;
				case AFFORDABLE -> texture.affordableTexture().orElse(available);
				case UNLOCKED -> texture.unlockedTexture();
				case EXCLUDED -> texture.excludedTexture().orElse(available);
			};
			// Pufferfish stretches each state texture whole over the node square.
			add(layers, TextureLayer.wholeImage(current), 13f);
		}
		if (definition.icon() instanceof ClientIconConfig.TextureIconConfig icon) {
			add(layers, TextureLayer.wholeImage(icon.texture()), 8f);
		}
		return layers;
	}

	private static void add(List<Layer> layers, TextureLayer layer, float nodeHalf) {
		if (layer.texture() == null) {
			return;
		}
		for (var existing : layers) {
			if (existing.texture().equals(layer)) {
				return;
			}
		}
		layers.add(new Layer(layer, nodeHalf));
	}
}
