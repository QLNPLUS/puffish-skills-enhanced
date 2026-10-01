package net.puffish.skillsenhanced.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;

/** Opt-in, low-overhead render timing and object-count diagnostics for the editor. */
public final class EditorRenderDiagnostics {
	public static final String FRAME = "frame";
	public static final String CANVAS = "canvas";
	public static final String BACKGROUND = "background";
	public static final String CONNECTIONS = "connections";
	public static final String NODES = "nodes";
	public static final String PALETTE = "palette";
	public static final String AUI_SYNC = "aui_sync";
	public static final String AUI_DOCUMENT = "aui_document";
	public static final String ICON_FILTER = "icon_filter";
	public static final String ICON_ROWS = "icon_rows";

	private static final Logger LOGGER = LoggerFactory.getLogger("PufferfishSkillsEnhanced/RenderDiagnostics");
	private static final Map<String, StageStats> STAGES = new LinkedHashMap<>();
	private static final Map<String, Long> COUNTERS = new LinkedHashMap<>();
	private static final LinkedHashSet<String> MISSING_EFFECT_TEXTURES = new LinkedHashSet<>();
	private static volatile boolean enabled;
	private static long sessionStartedNanos;
	private static String sessionStartedAt = "";
	private static long lastHudRefreshNanos;
	private static Text[] hudLines = new Text[0];
	private static int hudWidth;

	static {
		registerStage(FRAME);
		registerStage(CANVAS);
		registerStage(BACKGROUND);
		registerStage(CONNECTIONS);
		registerStage(NODES);
		registerStage(PALETTE);
		registerStage(AUI_SYNC);
		registerStage(AUI_DOCUMENT);
		registerStage(ICON_FILTER);
		registerStage(ICON_ROWS);
		for (var counter : new String[]{
				"skills_total", "skills_visible", "connections_total", "connections_visible", "palette_visible",
				"icons_matched", "icons_window", "effects_textures", "effects_fallbacks"
		}) {
			COUNTERS.put(counter, 0L);
		}
	}

	private EditorRenderDiagnostics() { }

	public static boolean isEnabled() {
		return enabled;
	}

	public static long start(String stage) {
		return enabled && STAGES.containsKey(stage) ? System.nanoTime() : 0L;
	}

	public static void record(String stage, long startedAtNanos) {
		if (!enabled || startedAtNanos == 0L) return;
		var stats = STAGES.get(stage);
		if (stats != null) stats.record(Math.max(0L, System.nanoTime() - startedAtNanos));
	}

	public static void setCounter(String counter, long value) {
		if (enabled && COUNTERS.containsKey(counter)) COUNTERS.put(counter, Math.max(0L, value));
	}

	public static void recordEffectTexture(String effectId, boolean found) {
		if (!enabled) return;
		incrementCounter(found ? "effects_textures" : "effects_fallbacks");
		if (!found && MISSING_EFFECT_TEXTURES.size() < 16) {
			MISSING_EFFECT_TEXTURES.add(effectId);
		}
	}

	private static void incrementCounter(String counter) {
		COUNTERS.put(counter, COUNTERS.getOrDefault(counter, 0L) + 1L);
	}

	public static void toggle() {
		var client = MinecraftClient.getInstance();
		if (!enabled) {
			resetSession();
			sessionStartedNanos = System.nanoTime();
			sessionStartedAt = Instant.now().toString();
			enabled = true;
			refreshHud();
			LOGGER.info("Editor render diagnostics enabled");
			notifyPlayer(client, "渲染诊断已开启（F8 关闭并保存汇总）");
			return;
		}

		enabled = false;
		var report = buildReport();
		var reportPath = client.runDirectory.toPath().resolve("logs/puffish-skills-enhanced-render-debug.log");
		try {
			Files.createDirectories(reportPath.getParent());
			Files.writeString(reportPath, report, StandardCharsets.UTF_8,
					StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
			LOGGER.info("Editor render diagnostics saved to {}", reportPath);
			notifyPlayer(client, "渲染诊断汇总已保存到 logs/puffish-skills-enhanced-render-debug.log");
		} catch (IOException exception) {
			LOGGER.error("Could not save editor render diagnostics to {}", reportPath, exception);
			notifyPlayer(client, "渲染诊断保存失败，请查看 latest.log");
		}
		hudLines = new Text[0];
	}

	public static void renderOverlay(DrawContext context, TextRenderer textRenderer, int x, int y, int screenWidth) {
		if (!enabled) return;
		var now = System.nanoTime();
		if (hudLines.length == 0 || now - lastHudRefreshNanos >= 250_000_000L) {
			refreshHud();
		}
		var left = Math.max(4, x);
		var top = Math.max(4, y);
		var width = Math.min(hudWidth + 12, Math.max(80, screenWidth - left - 8));
		var height = hudLines.length * 10 + 8;
		context.fill(left, top, left + width, top + height, 0xc8101418);
		for (int index = 0; index < hudLines.length; index++) {
			context.drawTextWithShadow(textRenderer, hudLines[index], left + 5, top + 4 + index * 10, 0xffe8eef0);
		}
	}

	private static void refreshHud() {
		var lines = new String[]{
				"渲染诊断 ON · F8 关闭并写入报告",
				"帧 avg/max " + formatStage(FRAME) + " ms · 画布 " + formatStage(CANVAS) + " ms",
				"背景/连线/节点 " + formatStage(BACKGROUND) + " / " + formatStage(CONNECTIONS) + " / " + formatStage(NODES) + " ms",
				"AUI同步/文档/技能库 " + formatStage(AUI_SYNC) + " / " + formatStage(AUI_DOCUMENT) + " / " + formatStage(PALETTE) + " ms",
				"技能 " + counter("skills_visible") + "/" + counter("skills_total") + " · 连线 "
						+ counter("connections_visible") + "/" + counter("connections_total"),
				"图标过滤/构建 " + formatStage(ICON_FILTER) + " / " + formatStage(ICON_ROWS)
						+ " ms · 效果贴图/回退 " + counter("effects_textures") + "/" + counter("effects_fallbacks")
		};
		hudLines = new Text[lines.length];
		hudWidth = 0;
		for (int index = 0; index < lines.length; index++) {
			hudLines[index] = Text.literal(lines[index]);
			hudWidth = Math.max(hudWidth, MinecraftClient.getInstance().textRenderer.getWidth(lines[index]));
		}
		lastHudRefreshNanos = System.nanoTime();
	}

	private static String formatStage(String stage) {
		var stats = STAGES.get(stage);
		if (stats == null || stats.samples == 0) return "0.00/0.00";
		return String.format(Locale.ROOT, "%.2f/%.2f", stats.averageMillis(), stats.maximumMillis());
	}

	private static long counter(String name) {
		return COUNTERS.getOrDefault(name, 0L);
	}

	private static String buildReport() {
		var elapsedSeconds = Math.max(0.0, (System.nanoTime() - sessionStartedNanos) / 1_000_000_000.0);
		var report = new StringBuilder("Pufferfish Skills Enhanced render diagnostics\n")
				.append("started_at=").append(sessionStartedAt).append('\n')
				.append(String.format(Locale.ROOT, "duration_seconds=%.2f%n", elapsedSeconds))
				.append("stage_format=sample_count,average_ms,maximum_ms\n");
		for (var entry : STAGES.entrySet()) {
			var stats = entry.getValue();
			report.append("stage.").append(entry.getKey()).append('=')
					.append(stats.samples).append(',')
					.append(String.format(Locale.ROOT, "%.3f,%.3f%n", stats.averageMillis(), stats.maximumMillis()));
		}
		for (var entry : COUNTERS.entrySet()) {
			report.append("counter.").append(entry.getKey()).append('=').append(entry.getValue()).append('\n');
		}
		report.append("missing_effect_textures=");
		if (MISSING_EFFECT_TEXTURES.isEmpty()) {
			report.append("none\n");
		} else {
			report.append(String.join(",", MISSING_EFFECT_TEXTURES)).append('\n');
		}
		return report.toString();
	}

	private static void resetSession() {
		for (var stats : STAGES.values()) stats.reset();
		for (var counter : COUNTERS.keySet()) COUNTERS.put(counter, 0L);
		MISSING_EFFECT_TEXTURES.clear();
		hudLines = new Text[0];
		lastHudRefreshNanos = 0L;
	}

	private static void registerStage(String stage) {
		STAGES.put(stage, new StageStats());
	}

	private static void notifyPlayer(MinecraftClient client, String message) {
		if (client.player != null) {
			client.player.sendMessage(Text.literal(message), false);
		}
	}

	private static final class StageStats {
		private long totalNanos;
		private long maximumNanos;
		private long samples;

		private void record(long durationNanos) {
			totalNanos += durationNanos;
			maximumNanos = Math.max(maximumNanos, durationNanos);
			samples++;
		}

		private double averageMillis() {
			return samples == 0 ? 0.0 : totalNanos / (double) samples / 1_000_000.0;
		}

		private double maximumMillis() {
			return maximumNanos / 1_000_000.0;
		}

		private void reset() {
			totalNanos = 0L;
			maximumNanos = 0L;
			samples = 0L;
		}
	}
}
