package net.puffish.skillsenhanced.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Reads texture alpha into a small mask grid so node hit tests follow painted pixels. */
public final class NodeHitMaskCache {
	private static final int ALPHA_THRESHOLD = 8;
	private static final int MAX_GRID_AXIS = 128;

	private final Map<Identifier, MaskGrid> grids = new HashMap<>();
	private final Set<Identifier> unreadable = new HashSet<>();
	private ResourceManager owner;

	public Result contains(MinecraftClient client, TextureLayer layer, int centerX, int centerY, int half,
			int pointX, int pointY) {
		if (half <= 0) {
			return Result.MISS;
		}
		var left = centerX - half;
		var top = centerY - half;
		var side = half * 2;
		if (pointX < left || pointX >= left + side || pointY < top || pointY >= top + side) {
			return Result.MISS;
		}
		var grid = grid(client, layer.texture());
		if (grid == null) {
			return Result.UNKNOWN;
		}
		var u = layer.u0() + (pointX + 0.5 - left) / side * (layer.u1() - layer.u0());
		var v = layer.v0() + (pointY + 0.5 - top) / side * (layer.v1() - layer.v0());
		var textureX = (int) Math.floor(u * grid.sourceWidth());
		var textureY = (int) Math.floor(v * grid.sourceHeight());
		if (textureX < 0 || textureY < 0 || textureX >= grid.sourceWidth() || textureY >= grid.sourceHeight()) {
			return Result.MISS;
		}
		return grid.opaqueAt(textureX / grid.step(), textureY / grid.step()) ? Result.HIT : Result.MISS;
	}

	public MaskGrid grid(MinecraftClient client, Identifier texture) {
		if (client == null || texture == null) {
			return null;
		}
		var manager = client.getResourceManager();
		if (manager == null) {
			return null;
		}
		if (owner != manager) {
			owner = manager;
			grids.clear();
			unreadable.clear();
		}
		if (unreadable.contains(texture)) {
			return null;
		}
		var cached = grids.get(texture);
		if (cached != null) {
			return cached;
		}
		var grid = read(manager, texture);
		if (grid == null) {
			unreadable.add(texture);
			return null;
		}
		grids.put(texture, grid);
		return grid;
	}

	public double[] cellBounds(TextureLayer layer, MaskGrid grid, int cellX, int cellY) {
		var startU = (double) (cellX * grid.step()) / grid.sourceWidth();
		var endU = (double) Math.min(grid.sourceWidth(), (cellX + 1) * grid.step()) / grid.sourceWidth();
		var startV = (double) (cellY * grid.step()) / grid.sourceHeight();
		var endV = (double) Math.min(grid.sourceHeight(), (cellY + 1) * grid.step()) / grid.sourceHeight();
		return new double[]{
				(startU - layer.u0()) / (layer.u1() - layer.u0()),
				(startV - layer.v0()) / (layer.v1() - layer.v0()),
				(endU - layer.u0()) / (layer.u1() - layer.u0()),
				(endV - layer.v0()) / (layer.v1() - layer.v0())
		};
	}

	private static MaskGrid read(ResourceManager manager, Identifier texture) {
		var resource = manager.getResource(texture);
		if (resource.isEmpty()) {
			return null;
		}
		try (InputStream stream = resource.get().getInputStream()) {
			var image = NativeImage.read(stream);
			try {
				var sourceWidth = image.getWidth();
				var sourceHeight = image.getHeight();
				if (sourceWidth <= 0 || sourceHeight <= 0) {
					return null;
				}
				var step = Math.max(1, (int) Math.ceil(Math.max(sourceWidth, sourceHeight) / (double) MAX_GRID_AXIS));
				var width = (sourceWidth + step - 1) / step;
				var height = (sourceHeight + step - 1) / step;
				var opaque = new boolean[width * height];
				var opaqueCells = 0;
				for (var y = 0; y < height; y++) {
					for (var x = 0; x < width; x++) {
						var filled = false;
						var startY = y * step;
						var endY = Math.min(sourceHeight, (y + 1) * step);
						var startX = x * step;
						var endX = Math.min(sourceWidth, (x + 1) * step);
						for (var sy = startY; sy < endY && !filled; sy++) {
							for (var sx = startX; sx < endX; sx++) {
								if (((image.getColor(sx, sy) >>> 24) & 0xFF) >= ALPHA_THRESHOLD) {
									filled = true;
									break;
								}
							}
						}
						opaque[y * width + x] = filled;
						if (filled) {
							opaqueCells++;
						}
					}
				}
				if (opaqueCells == 0) {
					return null;
				}
				return new MaskGrid(sourceWidth, sourceHeight, step, width, height, opaque);
			} finally {
				image.close();
			}
		} catch (IOException | RuntimeException exception) {
			return null;
		}
	}

	public record MaskGrid(int sourceWidth, int sourceHeight, int step, int width, int height, boolean[] opaque) {
		public boolean opaqueAt(int x, int y) {
			return x >= 0 && y >= 0 && x < width && y < height && opaque[y * width + x];
		}
	}

	public enum Result {
		HIT,
		MISS,
		UNKNOWN
	}

	public record TextureLayer(Identifier texture, float u0, float v0, float u1, float v1) {
		public TextureLayer {
			if (u1 <= u0 || v1 <= v0) {
				throw new IllegalArgumentException("texture layer UV range must be increasing");
			}
		}

		public static TextureLayer wholeImage(Identifier texture) {
			return new TextureLayer(texture, 0.0f, 0.0f, 1.0f, 1.0f);
		}

		public static TextureLayer sheet(Identifier texture, int regionU, int regionV, int regionWidth,
				int regionHeight, int sheetWidth, int sheetHeight) {
			if (sheetWidth <= 0 || sheetHeight <= 0 || regionWidth <= 0 || regionHeight <= 0) {
				throw new IllegalArgumentException("sheet and region sizes must be positive");
			}
			return new TextureLayer(texture,
					(float) regionU / sheetWidth,
					(float) regionV / sheetHeight,
					(float) (regionU + regionWidth) / sheetWidth,
					(float) (regionV + regionHeight) / sheetHeight);
		}
	}
}
