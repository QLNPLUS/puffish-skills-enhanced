package net.puffish.skillsenhanced.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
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
	/** The two advancement state rows; both share one silhouette, so the union is exact. */
	private static final int[] ADVANCEMENT_STATE_ROWS = {128, 154};

	private PuffishNodeHitTest() { }

	/** A texture region plus its half extent in node units, before the node's own scale is applied. */
	private record Layer(TextureLayer texture, float nodeHalf) { }

	/**
	 * True when the point sits inside the node's rectangular pick box but on no pixel this node paints, so the
	 * click should fall through to whatever is drawn underneath. An unreadable texture keeps Pufferfish's
	 * original answer rather than making the node impossible to hit.
	 */
	public static boolean outsidePaintedPixels(ClientSkillConfig skill, ClientSkillDefinitionConfig definition,
			int worldX, int worldY) {
		if (!SkillHitBoxSettings.skillScreenEnabled()) {
			return false;
		}
		var layers = layers(definition);
		if (layers.isEmpty()) {
			return false;
		}
		var client = MinecraftClient.getInstance();
		var size = definition.size();
		var inconclusive = false;
		for (var layer : layers) {
			var half = Math.round(layer.nodeHalf() * size);
			var outcome = MASKS.contains(client, layer.texture(), skill.x(), skill.y(), half, worldX, worldY);
			if (outcome == NodeHitMaskCache.Result.HIT) {
				return false;
			}
			if (outcome == NodeHitMaskCache.Result.UNKNOWN) {
				inconclusive = true;
			}
		}
		return !inconclusive;
	}

	private static List<Layer> layers(ClientSkillDefinitionConfig definition) {
		var layers = new ArrayList<Layer>();
		var frame = definition.frame();
		if (frame instanceof ClientFrameConfig.AdvancementFrameConfig advancement) {
			var u = advancement.frame().getTextureV();
			for (var v : ADVANCEMENT_STATE_ROWS) {
				add(layers, TextureLayer.sheet(WIDGETS_TEXTURE, u, v, ADVANCEMENT_FRAME_SIZE,
						ADVANCEMENT_FRAME_SIZE, ADVANCEMENT_SHEET_SIZE, ADVANCEMENT_SHEET_SIZE), 13f);
			}
		} else if (frame instanceof ClientFrameConfig.TextureFrameConfig texture) {
			var available = texture.availableTexture();
			// Pufferfish stretches each state texture whole over the node square, so the UV covers the whole
			// image whatever the PNG's real size is. Treating these as a 26px region of a 256px sheet makes the
			// sampler read one corner of the image for the entire node.
			add(layers, TextureLayer.wholeImage(texture.lockedTexture().orElse(available)), 13f);
			add(layers, TextureLayer.wholeImage(available), 13f);
			add(layers, TextureLayer.wholeImage(texture.affordableTexture().orElse(available)), 13f);
			add(layers, TextureLayer.wholeImage(texture.unlockedTexture()), 13f);
			add(layers, TextureLayer.wholeImage(texture.excludedTexture().orElse(available)), 13f);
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
