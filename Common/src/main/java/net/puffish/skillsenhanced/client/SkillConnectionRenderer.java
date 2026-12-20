package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** Draws skill connections with the same outlined line and centered arrow geometry as Pufferfish's Skills. */
final class SkillConnectionRenderer {
	private record Connection(float startX, float startY, float endX, float endY,
			float arrowStartX, float arrowStartY, float arrowEndX, float arrowEndY, boolean arrowVisible,
			boolean bidirectional, int fillColor, int strokeColor) { }

	private final List<Connection> connections = new java.util.ArrayList<>();

	void clear() {
		connections.clear();
	}

	void emitConnection(GuiGraphicsExtractor context, float startX, float startY, float endX, float endY,
			float arrowStartX, float arrowStartY, float arrowEndX, float arrowEndY, boolean arrowVisible,
			boolean bidirectional, int fillColor, int strokeColor) {
		connections.add(new Connection(startX, startY, endX, endY, arrowStartX, arrowStartY, arrowEndX, arrowEndY,
				arrowVisible, bidirectional, fillColor, strokeColor));
	}

	void draw(GuiGraphicsExtractor context, float renderScale) {
		try {
			// Draw all outlines first, then their fills, so overlapping connectors keep
			// the same crisp outline as the native skills screen.
			for (var connection : connections) {
				drawLine(context, connection.startX, connection.startY, connection.endX, connection.endY, 3,
						connection.strokeColor, renderScale);
				if (!connection.bidirectional && connection.arrowVisible) {
					drawArrow(context, connection.arrowStartX, connection.arrowStartY,
							connection.arrowEndX, connection.arrowEndY, 8f, connection.strokeColor);
				}
			}
			for (var connection : connections) {
				drawLine(context, connection.startX, connection.startY, connection.endX, connection.endY, 1,
						connection.fillColor, renderScale);
				if (!connection.bidirectional && connection.arrowVisible) {
					drawArrow(context, connection.arrowStartX, connection.arrowStartY,
							connection.arrowEndX, connection.arrowEndY, 6f, connection.fillColor);
				}
			}
		} finally {
			connections.clear();
		}
	}

	private void drawLine(GuiGraphicsExtractor context, float startX, float startY, float endX, float endY,
			int thickness, int color, float renderScale) {
		var dx = endX - startX;
		var dy = endY - startY;
		var stepScale = Math.max(0.0001f, Math.min(1.0f, renderScale));
		var steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) * stepScale));
		var radius = thickness / 2;
		if (Math.hypot(dx, dy) < 0.0001f) {
			return;
		}
		for (int i = 0; i <= steps; i++) {
			var progress = (float) i / steps;
			var x = Math.round(startX + dx * progress);
			var y = Math.round(startY + dy * progress);
			context.fill(x - radius, y - radius, x - radius + thickness, y - radius + thickness, color);
		}
	}

	private void drawArrow(GuiGraphicsExtractor context, float startX, float startY, float endX, float endY,
			float length, int color) {
		var dx = endX - startX;
		var dy = endY - startY;
		var lineLength = (float) Math.hypot(dx, dy);
		if (lineLength < 0.0001f) {
			return;
		}
		var normalX = dx / lineLength;
		var normalY = dy / lineLength;
		var centerX = (startX + endX) / 2f;
		var centerY = (startY + endY) / 2f;
		var forwardX = normalX * length;
		var forwardY = normalY * length;
		var backwardX = -forwardX / 2f;
		var backwardY = -forwardY / 2f;
		var backX = centerX + backwardX;
		var backY = centerY + backwardY;
		var sideX = -backwardY * (float) Math.sqrt(3f);
		var sideY = backwardX * (float) Math.sqrt(3f);
		drawTriangle(context,
				centerX + forwardX, centerY + forwardY,
				backX - sideX, backY - sideY,
				backX + sideX, backY + sideY, color);
	}

	private void drawTriangle(GuiGraphicsExtractor context, float x1, float y1, float x2, float y2,
			float x3, float y3, int color) {
		var minX = (int) Math.floor(Math.min(x1, Math.min(x2, x3)));
		var maxX = (int) Math.ceil(Math.max(x1, Math.max(x2, x3)));
		var minY = (int) Math.floor(Math.min(y1, Math.min(y2, y3)));
		var maxY = (int) Math.ceil(Math.max(y1, Math.max(y2, y3)));
		for (int y = minY; y < maxY; y++) {
			for (int x = minX; x < maxX; x++) {
				if (insideTriangle(x + 0.5f, y + 0.5f, x1, y1, x2, y2, x3, y3)) {
					context.fill(x, y, x + 1, y + 1, color);
				}
			}
		}
	}

	private boolean insideTriangle(float px, float py, float x1, float y1, float x2, float y2, float x3, float y3) {
		var d1 = edge(px, py, x1, y1, x2, y2);
		var d2 = edge(px, py, x2, y2, x3, y3);
		var d3 = edge(px, py, x3, y3, x1, y1);
		var hasNegative = d1 < 0 || d2 < 0 || d3 < 0;
		var hasPositive = d1 > 0 || d2 > 0 || d3 > 0;
		return !(hasNegative && hasPositive);
	}

	private float edge(float px, float py, float x1, float y1, float x2, float y2) {
		return (px - x1) * (y2 - y1) - (py - y1) * (x2 - x1);
	}
}
