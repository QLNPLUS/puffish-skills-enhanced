package net.puffish.skillsenhanced.client;

import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.data.AtlasIds;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Reads texture alpha into a full-resolution mask so node hit tests follow painted pixels. */
public final class NodeHitMaskCache {
	private static final int ALPHA_THRESHOLD = 32;

	private final Map<MaskKey, MaskGrid> grids = new HashMap<>();
	private final Set<MaskKey> unreadable = new HashSet<>();
	private ResourceManager owner;

	public Result contains(Minecraft client, TextureLayer layer, int centerX, int centerY, int half,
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
		var grid = grid(client, layer);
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
		return grid.opaqueAt(textureX, textureY) ? Result.HIT : Result.MISS;
	}

	public MaskGrid grid(Minecraft client, TextureLayer layer) {
		if (client == null || layer == null || layer.texture() == null) {
			return null;
		}
		var manager = client.getResourceManager();
		if (manager == null) {
			return null;
		}
		if (owner != manager) {
			owner = manager;
			clear();
		}
		var key = new MaskKey(layer.texture(), layer.atlasSprite());
		if (unreadable.contains(key)) {
			return null;
		}
		var cached = grids.get(key);
		if (cached != null) {
			return cached;
		}
		var grid = layer.atlasSprite()
				? readSprite(client, layer.texture())
				: readResource(manager, layer.texture());
		if (grid == null) {
			unreadable.add(key);
			return null;
		}
		grids.put(key, grid);
		return grid;
	}

	public void clear() {
		grids.clear();
		unreadable.clear();
	}

	public double[] cellBounds(TextureLayer layer, MaskGrid grid, int cellX, int cellY) {
		var startU = (double) cellX / grid.sourceWidth();
		var endU = (double) Math.min(grid.sourceWidth(), cellX + 1) / grid.sourceWidth();
		var startV = (double) cellY / grid.sourceHeight();
		var endV = (double) Math.min(grid.sourceHeight(), cellY + 1) / grid.sourceHeight();
		return new double[]{
				(startU - layer.u0()) / (layer.u1() - layer.u0()),
				(startV - layer.v0()) / (layer.v1() - layer.v0()),
				(endU - layer.u0()) / (layer.u1() - layer.u0()),
				(endV - layer.v0()) / (layer.v1() - layer.v0())
		};
	}

	private static MaskGrid readResource(ResourceManager manager, Identifier texture) {
		var resource = manager.getResource(texture);
		if (resource.isEmpty()) {
			return null;
		}
		try (InputStream stream = resource.get().open()) {
			var image = NativeImage.read(stream);
			try {
				return readImage(image);
			} finally {
				image.close();
			}
		} catch (IOException | RuntimeException exception) {
			return null;
		}
	}

	private static MaskGrid readSprite(Minecraft client, Identifier spriteId) {
		try {
			var contents = client.getAtlasManager().getAtlasOrThrow(AtlasIds.GUI).getSprite(spriteId).contents();
			var width = contents.width();
			var height = contents.height();
			if (width <= 0 || height <= 0) {
				return null;
			}
			var opaque = new boolean[width * height];
			var opaquePixels = 0;
			for (var y = 0; y < height; y++) {
				for (var x = 0; x < width; x++) {
					if (!contents.isTransparent(0, x, y)) {
						opaque[y * width + x] = true;
						opaquePixels++;
					}
				}
			}
			return opaquePixels == 0 ? null : new MaskGrid(width, height, 1, width, height, opaque);
		} catch (RuntimeException exception) {
			return null;
		}
	}

	private static MaskGrid readImage(NativeImage image) {
		var sourceWidth = image.getWidth();
		var sourceHeight = image.getHeight();
		if (sourceWidth <= 0 || sourceHeight <= 0) {
			return null;
		}
		var opaque = new boolean[sourceWidth * sourceHeight];
		var opaquePixels = 0;
		for (var y = 0; y < sourceHeight; y++) {
			for (var x = 0; x < sourceWidth; x++) {
				if (((image.getPixel(x, y) >>> 24) & 0xFF) >= ALPHA_THRESHOLD) {
					opaque[y * sourceWidth + x] = true;
					opaquePixels++;
				}
			}
		}
		if (opaquePixels == 0) {
			return null;
		}
		return new MaskGrid(sourceWidth, sourceHeight, 1, sourceWidth, sourceHeight, opaque);
	}

	private record MaskKey(Identifier texture, boolean atlasSprite) { }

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

	public record TextureLayer(Identifier texture, boolean atlasSprite, float u0, float v0, float u1, float v1) {
		public TextureLayer {
			if (u1 <= u0 || v1 <= v0) {
				throw new IllegalArgumentException("texture layer UV range must be increasing");
			}
		}

		public static TextureLayer wholeImage(Identifier texture) {
			return new TextureLayer(texture, false, 0.0f, 0.0f, 1.0f, 1.0f);
		}

		public static TextureLayer sprite(Identifier spriteId) {
			return new TextureLayer(spriteId, true, 0.0f, 0.0f, 1.0f, 1.0f);
		}

		public static TextureLayer sheet(Identifier texture,
				int regionU, int regionV, int regionWidth, int regionHeight,
				int sheetWidth, int sheetHeight) {
			if (regionWidth <= 0 || regionHeight <= 0 || sheetWidth <= 0 || sheetHeight <= 0) {
				throw new IllegalArgumentException("sheet and region sizes must be positive");
			}
			return new TextureLayer(texture, false,
					(float) regionU / sheetWidth,
					(float) regionV / sheetHeight,
					(float) (regionU + regionWidth) / sheetWidth,
					(float) (regionV + regionHeight) / sheetHeight);
		}
	}
}
