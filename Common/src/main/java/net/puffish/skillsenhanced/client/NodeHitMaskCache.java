package net.puffish.skillsenhanced.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Alpha masks derived from the textures a skill node actually draws.
 *
 * <p>Dense layouts such as tessellated diamond frames overlap each other's square bounding boxes, so a
 * rectangular hit test lets an invisible corner of one node steal the click from the visible body of the
 * node behind it. Reading the source PNG once per texture keeps the hit area glued to what is on screen.
 */
public final class NodeHitMaskCache {
	/**
	 * One texture region stretched over a square, expressed as the normalised UV rectangle the renderer uses.
	 *
	 * <p>UV rather than pixel offsets on purpose: a custom frame texture is stretched whole onto the node, so its
	 * UV is always (0,0)-(1,1) whatever the PNG's real size, while a sheet region's UV depends on that sheet's
	 * declared size. Mixing the two up makes the sampler read one corner of the image for the entire node.
	 */
	public record TextureLayer(Identifier texture, float u0, float v0, float u1, float v1) {
		public TextureLayer {
			if (u1 <= u0 || v1 <= v0) {
				throw new IllegalArgumentException("texture layer UV range must be increasing");
			}
		}

		/** The whole texture stretched over the square, which is how custom frame and icon textures are drawn. */
		public static TextureLayer wholeImage(Identifier texture) {
			return new TextureLayer(texture, 0.0f, 0.0f, 1.0f, 1.0f);
		}

		/** A pixel rectangle inside a sheet of the given size, as the renderer normalises it. */
		public static TextureLayer sheet(Identifier texture, int regionU, int regionV, int regionWidth,
				int regionHeight, int sheetWidth, int sheetHeight) {
			if (sheetWidth <= 0 || sheetHeight <= 0 || regionWidth <= 0 || regionHeight <= 0) {
				throw new IllegalArgumentException("sheet and region sizes must be positive");
			}
			return new TextureLayer(texture,
					(float) regionU / sheetWidth, (float) regionV / sheetHeight,
					(float) (regionU + regionWidth) / sheetWidth, (float) (regionV + regionHeight) / sheetHeight);
		}
	}

	/** A downsampled opaque/transparent grid plus the source image size it was sampled from. */
	public record MaskGrid(int sourceWidth, int sourceHeight, int step, int width, int height, boolean[] opaque) {
		public boolean opaqueAt(int x, int y) {
			return x >= 0 && y >= 0 && x < width && y < height && opaque[y * width + x];
		}
	}

	/** A hit test can be inconclusive when the texture itself cannot be read. */
	public enum Result {
		HIT,
		MISS,
		UNKNOWN
	}

	private static final int ALPHA_THRESHOLD = 8;
	private static final int MAX_GRID_AXIS = 128;

	private final Map<Identifier, MaskGrid> grids = new HashMap<>();
	private final Set<Identifier> unreadable = new HashSet<>();
	private ResourceManager owner;

	/** Tests one layer against a point. {@code half} is the drawn square's half size in the same units. */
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
		// Sample the pixel centre, then walk the renderer's own UV normalisation backwards.
		var u = layer.u0() + (pointX + 0.5 - left) / side * (layer.u1() - layer.u0());
		var v = layer.v0() + (pointY + 0.5 - top) / side * (layer.v1() - layer.v0());
		var textureX = (int) Math.floor(u * grid.sourceWidth());
		var textureY = (int) Math.floor(v * grid.sourceHeight());
		if (textureX < 0 || textureY < 0 || textureX >= grid.sourceWidth() || textureY >= grid.sourceHeight()) {
			return Result.MISS;
		}
		return grid.opaqueAt(textureX / grid.step(), textureY / grid.step()) ? Result.HIT : Result.MISS;
	}

	/** The cached alpha grid for a texture, or null when the texture cannot be decoded. */
	public MaskGrid grid(MinecraftClient client, Identifier texture) {
		if (client == null || texture == null) {
			return null;
		}
		var manager = client.getResourceManager();
		if (manager == null) {
			return null;
		}
		if (owner != manager) {
			// A resource reload swaps in a new manager; every cached PNG may have changed with it.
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

	/**
	 * Maps a mask cell back onto the unit square of a layer's drawn quad, so the debug overlay can stroke
	 * the real silhouette instead of the bounding box.
	 */
	public double[] cellBounds(TextureLayer layer, MaskGrid grid, int cellX, int cellY) {
		var startU = (cellX * grid.step()) / (double) grid.sourceWidth();
		var endU = Math.min(grid.sourceWidth(), (cellX + 1) * grid.step()) / (double) grid.sourceWidth();
		var startV = (cellY * grid.step()) / (double) grid.sourceHeight();
		var endV = Math.min(grid.sourceHeight(), (cellY + 1) * grid.step()) / (double) grid.sourceHeight();
		return new double[]{
				(startU - layer.u0()) / (layer.u1() - layer.u0()),
				(startV - layer.v0()) / (layer.v1() - layer.v0()),
				(endU - layer.u0()) / (layer.u1() - layer.u0()),
				(endV - layer.v0()) / (layer.v1() - layer.v0())};
	}

	private static MaskGrid read(ResourceManager manager, Identifier texture) {
		var resource = manager.getResource(texture);
		if (resource.isEmpty()) {
			return null;
		}
		try (var stream = resource.get().getInputStream()) {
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
				for (int y = 0; y < height; y++) {
					for (int x = 0; x < width; x++) {
						// A downsampled cell counts as opaque when any of the pixels it covers is visible.
						var filled = false;
						for (int sy = y * step; sy < Math.min(sourceHeight, (y + 1) * step) && !filled; sy++) {
							for (int sx = x * step; sx < Math.min(sourceWidth, (x + 1) * step); sx++) {
								if (((image.getColor(sx, sy) >>> 24) & 0xff) >= ALPHA_THRESHOLD) {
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
				// A texture with no visible pixel at all cannot own a hit area. Treating it as unreadable keeps
				// the caller's rectangular fallback instead of making the whole node unreachable.
				if (opaqueCells == 0) {
					return null;
				}
				return new MaskGrid(sourceWidth, sourceHeight, step, width, height, opaque);
			} finally {
				image.close();
			}
		} catch (Exception exception) {
			return null;
		}
	}
}
