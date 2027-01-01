package net.puffish.skillsenhanced.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementWidgetType;
import net.puffish.skillsmod.api.Skill;
import net.puffish.skillsmod.client.config.ClientFrameConfig;
import net.puffish.skillsmod.client.config.ClientIconConfig;
import net.puffish.skillsmod.client.config.skill.ClientSkillConfig;
import net.puffish.skillsmod.client.config.skill.ClientSkillDefinitionConfig;

import java.util.ArrayList;
import java.util.List;

/** Pixel-level hit testing against the frames and texture icons that Pufferfish paints. */
public final class PuffishNodeHitTest {
	private static final NodeHitMaskCache MASKS = new NodeHitMaskCache();

	private PuffishNodeHitTest() { }

	public static void clearMasks() {
		MASKS.clear();
	}

	public static boolean outsidePaintedPixels(ClientSkillConfig skill, ClientSkillDefinitionConfig definition,
			Skill.State state, int worldX, int worldY) {
		if (!SkillHitBoxSettings.skillScreenEnabled() || state == null) {
			return false;
		}
		var layers = layers(definition, state);
		var client = Minecraft.getInstance();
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
			var widgetType = state == Skill.State.UNLOCKED
					? AdvancementWidgetType.OBTAINED
					: AdvancementWidgetType.UNOBTAINED;
			add(layers, NodeHitMaskCache.TextureLayer.sprite(widgetType.frameSprite(advancement.frame())), 13f);
		} else if (frame instanceof ClientFrameConfig.TextureFrameConfig texture) {
			var available = texture.availableTexture();
			var current = switch (state) {
				case LOCKED -> texture.lockedTexture().orElse(available);
				case AVAILABLE -> available;
				case AFFORDABLE -> texture.affordableTexture().orElse(available);
				case UNLOCKED -> texture.unlockedTexture();
				case EXCLUDED -> texture.excludedTexture().orElse(available);
			};
			add(layers, NodeHitMaskCache.TextureLayer.wholeImage(current), 13f);
		}
		if (definition.icon() instanceof ClientIconConfig.TextureIconConfig icon) {
			add(layers, NodeHitMaskCache.TextureLayer.wholeImage(icon.texture()), 8f);
		}
		return layers;
	}

	private static void add(List<Layer> layers, NodeHitMaskCache.TextureLayer layer, float nodeHalf) {
		if (layer.texture() == null) {
			return;
		}
		for (var existing : layers) {
			if (existing.texture().texture().equals(layer.texture())) {
				return;
			}
		}
		layers.add(new Layer(layer, nodeHalf));
	}

	private record Layer(NodeHitMaskCache.TextureLayer texture, float nodeHalf) { }
}
