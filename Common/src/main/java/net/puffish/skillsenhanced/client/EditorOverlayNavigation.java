package net.puffish.skillsenhanced.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Keeps an editor screen alive while a child editor screen is opened over it. */
public final class EditorOverlayNavigation {
	private static Screen openingParent;
	private static int parentRenderDepth;

	private EditorOverlayNavigation() { }

	public static void open(Minecraft client, Screen parent, Screen overlay) {
		var previousParent = openingParent;
		openingParent = parent;
		try {
			client.setScreen(overlay);
		} finally {
			openingParent = previousParent;
		}
	}

	public static boolean isOpeningOverlayFrom(Screen screen) {
		return screen != null && screen == openingParent;
	}

	public static boolean isRenderingBehind() {
		return parentRenderDepth > 0;
	}

	public static void renderBehind(Screen parent, GuiGraphicsExtractor context, int mouseX, int mouseY, float delta,
			int width, int height) {
		var outermost = parentRenderDepth == 0;
		parentRenderDepth++;
		try {
			if (parent != null) {
				parent.extractRenderState(context, mouseX, mouseY, delta);
			}
		} finally {
			parentRenderDepth--;
		}
		if (!outermost) {
			return;
		}
		UiDraw.flush(context);
	}
}
