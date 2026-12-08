package net.puffish.skillsenhanced.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Accent colors shared by the native canvas and the Apricity UI. */
public final class EditorTheme {
	private static final Path SETTINGS_PATH = Path.of("config", "puffish_skills_enhanced-editor.json");
	private static final System.Logger LOGGER = System.getLogger("puffish_skills_enhanced/editor_theme");
	private static final double MIN_UI_SCALE = 0.7;
	private static final double MAX_UI_SCALE = 1.5;
	private static final double UI_SCALE_STEP = 0.1;
	private static ColorTheme current = ColorTheme.GREEN;
	private static double uiScale = 1.0;
	private static boolean loaded;

	private EditorTheme() { }

	public static ColorTheme current() {
		return current;
	}

	public static double uiScale() {
		return uiScale;
	}

	public static void loadIfNeeded(Path gameDirectory) {
		if (loaded) {
			return;
		}
		loaded = true;
		var settings = gameDirectory.resolve(SETTINGS_PATH);
		if (!Files.isRegularFile(settings)) {
			return;
		}
		try {
			var json = JsonParser.parseString(Files.readString(settings)).getAsJsonObject();
			current = ColorTheme.fromId(json.has("theme") ? json.get("theme").getAsString() : "green");
			if (json.has("uiScale")) {
				uiScale = clampUiScale(json.get("uiScale").getAsDouble());
			}
		} catch (IOException | RuntimeException exception) {
			LOGGER.log(System.Logger.Level.WARNING, "Could not read editor theme settings", exception);
		}
	}

	public static void select(String id, Path gameDirectory) {
		var theme = ColorTheme.fromId(id);
		if (theme == current) {
			return;
		}
		current = theme;
		loaded = true;
		writeSettings(gameDirectory);
	}

	public static double adjustUiScale(int direction, Path gameDirectory) {
		if (direction == 0) {
			return uiScale;
		}
		var next = clampUiScale(uiScale + Math.signum(direction) * UI_SCALE_STEP);
		if (Math.abs(next - uiScale) < 0.0001) {
			return uiScale;
		}
		uiScale = next;
		loaded = true;
		writeSettings(gameDirectory);
		return uiScale;
	}

	private static double clampUiScale(double value) {
		if (!Double.isFinite(value)) {
			return 1.0;
		}
		var rounded = Math.round(value * 10.0) / 10.0;
		return Math.max(MIN_UI_SCALE, Math.min(MAX_UI_SCALE, rounded));
	}

	private static void writeSettings(Path gameDirectory) {
		var settings = gameDirectory.resolve(SETTINGS_PATH);
		var json = new JsonObject();
		json.addProperty("theme", current.id);
		json.addProperty("uiScale", uiScale);
		try {
			Files.createDirectories(settings.getParent());
			Files.writeString(settings, json.toString() + System.lineSeparator());
		} catch (IOException exception) {
			LOGGER.log(System.Logger.Level.WARNING, "Could not save editor theme settings", exception);
		}
	}

	public enum ColorTheme {
		GREEN("green", "绿色", 0x3c8527, 0x65b742, 0x4b9a32, 0x29422a, 0x8bd46a, 0xa5f36b, 0xd9e8d2),
		YELLOW("yellow", "黄色", 0x987317, 0xf0c34e, 0xc99c2d, 0x44391e, 0xf7d875, 0xffdf78, 0xf1e4c4),
		BLUE("blue", "蓝色", 0x1d68b5, 0x4ea2ef, 0x3785d3, 0x213750, 0x82c5ff, 0x87c8ff, 0xd4e7fa),
		CYAN("cyan", "青色", 0x08777b, 0x43c7c2, 0x299da0, 0x1d3c3f, 0x74e0da, 0x84f1e9, 0xceeae7),
		PURPLE("purple", "蓝紫色", 0x5143a2, 0x9285f2, 0x7567d7, 0x302c50, 0xb5aaff, 0xb9adff, 0xe0ddfa),
		PINK("pink", "粉红色", 0xa13e68, 0xf071a5, 0xcf5689, 0x482c3b, 0xffa0c2, 0xffb3d1, 0xf3dbe5);

		private final String id;
		private final String label;
		private final int primary;
		private final int bright;
		private final int hover;
		private final int selected;
		private final int light;
		private final int highlight;
		private final int accentText;

		ColorTheme(String id, String label, int primary, int bright, int hover, int selected, int light, int highlight,
				int accentText) {
			this.id = id;
			this.label = label;
			this.primary = primary;
			this.bright = bright;
			this.hover = hover;
			this.selected = selected;
			this.light = light;
			this.highlight = highlight;
			this.accentText = accentText;
		}

		public String id() { return id; }
		public String label() { return label; }
		public String primaryCss() { return css(primary); }
		public String brightCss() { return css(bright); }
		public String hoverCss() { return css(hover); }
		public String selectedCss() { return css(selected); }
		public String lightCss() { return css(light); }
		public String accentTextCss() { return css(accentText); }
		public String selectionOverlayCss() { return rgba(primary, 0.30); }
		public String nodeSelectionOverlayCss() { return rgba(primary, 0.14); }
		public int primaryArgb() { return 0xff000000 | primary; }
		public int brightArgb() { return 0xff000000 | bright; }
		public int hoverArgb() { return 0xff000000 | hover; }
		public int lightArgb() { return 0xff000000 | light; }
		public int selectedArgb(int alpha) { return (alpha << 24) | selected; }
		public int highlightArgb() { return 0xff000000 | highlight; }

		private static String css(int color) {
			return String.format(Locale.ROOT, "#%06x", color);
		}

		private static String rgba(int color, double alpha) {
			return String.format(Locale.ROOT, "rgba(%d, %d, %d, %.2f)",
					(color >> 16) & 0xff, (color >> 8) & 0xff, color & 0xff, alpha);
		}

		public static ColorTheme fromId(String id) {
			if (id != null) {
				for (var theme : values()) {
					if (theme.id.equalsIgnoreCase(id)) {
						return theme;
					}
				}
			}
			return GREEN;
		}
	}
}
