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
	private static ColorTheme current = ColorTheme.GREEN;
	private static boolean loaded;

	private EditorTheme() { }

	public static ColorTheme current() {
		return current;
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
		var settings = gameDirectory.resolve(SETTINGS_PATH);
		var json = new JsonObject();
		json.addProperty("theme", current.id);
		try {
			Files.createDirectories(settings.getParent());
			Files.writeString(settings, json.toString() + System.lineSeparator());
		} catch (IOException exception) {
			LOGGER.log(System.Logger.Level.WARNING, "Could not save editor theme settings", exception);
		}
	}

	public enum ColorTheme {
		GREEN("green", "绿色", 0x3c8527, 0x65b742, 0x4b9a32, 0x29422a, 0x8bd46a, 0xa5f36b),
		YELLOW("yellow", "黄色", 0x987317, 0xf0c34e, 0xc99c2d, 0x44391e, 0xf7d875, 0xffdf78),
		PURPLE("purple", "蓝紫色", 0x5143a2, 0x9285f2, 0x7567d7, 0x302c50, 0xb5aaff, 0xb9adff),
		PINK("pink", "粉红色", 0xa13e68, 0xf071a5, 0xcf5689, 0x482c3b, 0xffa0c2, 0xffb3d1);

		private final String id;
		private final String label;
		private final int primary;
		private final int bright;
		private final int hover;
		private final int selected;
		private final int light;
		private final int highlight;

		ColorTheme(String id, String label, int primary, int bright, int hover, int selected, int light, int highlight) {
			this.id = id;
			this.label = label;
			this.primary = primary;
			this.bright = bright;
			this.hover = hover;
			this.selected = selected;
			this.light = light;
			this.highlight = highlight;
		}

		public String id() { return id; }
		public String label() { return label; }
		public String primaryCss() { return css(primary); }
		public String brightCss() { return css(bright); }
		public String hoverCss() { return css(hover); }
		public String selectedCss() { return css(selected); }
		public String lightCss() { return css(light); }
		public int primaryArgb() { return 0xff000000 | primary; }
		public int brightArgb() { return 0xff000000 | bright; }
		public int hoverArgb() { return 0xff000000 | hover; }
		public int lightArgb() { return 0xff000000 | light; }
		public int selectedArgb(int alpha) { return (alpha << 24) | selected; }
		public int highlightArgb() { return 0xff000000 | highlight; }

		private static String css(int color) {
			return String.format(Locale.ROOT, "#%06x", color);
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
