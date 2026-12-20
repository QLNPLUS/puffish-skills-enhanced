package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Small compatibility layer for the 26.1 render-state based GUI API. */
public final class UiDraw {
	private UiDraw() {
	}

	public static void text(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
		graphics.text(font, text, x, y, color, true);
	}

	public static void text(GuiGraphicsExtractor graphics, Font font, FormattedCharSequence text, int x, int y, int color) {
		graphics.text(font, text, x, y, color, true);
	}

	public static void textNoShadow(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
		graphics.text(font, text, x, y, color, false);
	}

	public static void textNoShadow(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
		graphics.text(font, text, x, y, color, false);
	}

	public static void centeredText(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
		graphics.centeredText(font, text, x, y, color);
	}

	public static void texture(GuiGraphicsExtractor graphics, Identifier texture, int x, int y,
			int u, int v, int width, int height, int textureWidth, int textureHeight) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height,
				width, height, textureWidth, textureHeight);
	}

	public static void guiTexture(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, texture, x, y, width, height);
	}

	public static void sprite(GuiGraphicsExtractor graphics, int x, int y, int z, int width, int height,
			TextureAtlasSprite sprite) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
	}

	public static void tooltip(GuiGraphicsExtractor graphics, Font font, List<Component> lines, int x, int y) {
		graphics.setComponentTooltipForNextFrame(font, lines, x, y);
	}

	/**
	 * 26.1 collects GUI draw commands into a render state and flushes them after
	 * the screen has been extracted. There is no immediate {@code draw()} call.
	 */
	public static void flush(GuiGraphicsExtractor graphics) {
		graphics.nextStratum();
	}
}
