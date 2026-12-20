package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import com.sighs.apricityui.style.Style;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** Low-frequency, privacy-safe AUI state snapshots for diagnosing client-only rendering issues. */
final class AuiRuntimeDiagnostics {
	private static final Logger LOGGER = LoggerFactory.getLogger("PufferfishSkillsEnhanced-AUI-Debug");
	private static final AtomicBoolean RUNTIME_VERSION_LOGGED = new AtomicBoolean();
	private static final Map<Document, Integer> FRAME_COUNTS = Collections.synchronizedMap(new WeakHashMap<>());

	private AuiRuntimeDiagnostics() { }

	static void capture(Screen screen, Document page, Screen parent, boolean overlayBarrier, float documentZ) {
		if (page == null) return;
		int frame;
		synchronized (FRAME_COUNTS) {
			frame = FRAME_COUNTS.getOrDefault(page, 0) + 1;
			FRAME_COUNTS.put(page, frame);
		}
		if (frame != 1 && frame != 5 && frame != 30) return;

		logRuntimeVersionOnce();
		var viewport = page.getViewportSize();
		LOGGER.info("[PSE AUI DEBUG] frame={} screen={} path={} document={} parent={} parentAui={} renderingBehind={} overlayBarrier={} documentZ={} viewport={}x{} paintNodes={} dirtyElements={}",
				frame,
				screen == null ? "<null>" : screen.getClass().getName(),
				page.getPath(),
				page.getUuid(),
				parent == null ? "<none>" : parent.getClass().getName(),
				parent instanceof com.sighs.apricityui.screen.ApricityScreen,
				EditorOverlayNavigation.isRenderingBehind(),
				overlayBarrier,
				documentZ,
				viewport.width(),
				viewport.height(),
				page.getPaintList().size(),
				page.getDirtyElements().size());

		logElement(page, "form-window");
		logElement(page, "form-content");
		logElement(page, "editor-canvas");
		logElement(page, "toolbar");
		logElement(page, "icon-results");
		logTextAreas(page);
		logIconBrowserState(page);
	}

	private static void logRuntimeVersionOnce() {
		if (!RUNTIME_VERSION_LOGGED.compareAndSet(false, true)) return;
		var version = ModList.get().getModContainerById("apricityui")
				.map(container -> container.getModInfo().getVersion().toString())
				.orElse("missing");
		LOGGER.info("[PSE AUI DEBUG] runtime ApricityUI version={}", version);
	}

	private static void logElement(Document page, String id) {
		var element = page.getElementById(id);
		if (element == null) return;
		var rect = element.getBoundingClientRect();
		var style = element.getComputedStyle();
		LOGGER.info("[PSE AUI DEBUG] element path={} id={} tag={} rect=({},{}-{},{};{}x{}) visible={} style[display={},position={},background={},color={},opacity={},width={},height={},border={},borderTop={},fontSize={},lineHeight={},whiteSpace={},wordBreak={},overflow={}/{}]",
				page.getPath(), id, element.tagName,
				rect.left, rect.top, rect.right, rect.bottom, rect.right - rect.left, rect.bottom - rect.top,
				element.isVisible, style.display, style.position, style.backgroundColor, style.color, style.opacity,
				style.width, style.height, style.border, style.borderTop, style.fontSize, style.lineHeight,
				style.whiteSpace, style.wordBreak, style.overflowX, style.overflowY);
	}

	private static void logTextAreas(Document page) {
		for (var textArea : page.querySelectorAll("textarea")) {
			var value = textArea.getValue();
			if (value == null) value = "";
			var lines = value.isEmpty() ? 0 : value.split("\\R", -1).length;
			var rect = textArea.getBoundingClientRect();
			var style = textArea.getComputedStyle();
			LOGGER.info("[PSE AUI DEBUG] textarea path={} id={} chars={} lines={} focused={} selection={} rect=({},{}-{},{};{}x{}) client={}x{} scrollLeft={} scrollTop={} scrollSize={}x{} style[display={},background={},color={},fontFamily={},fontSize={},lineHeight={},whiteSpace={},wordBreak={},overflow={}/{}]",
					page.getPath(), textArea.getAttribute("id"), value.length(), lines, textArea.isFocus,
					textArea.hasInnerTextSelection(), rect.left, rect.top, rect.right, rect.bottom,
					rect.right - rect.left, rect.bottom - rect.top, textArea.getClientWidth(), textArea.getClientHeight(),
					textArea.getScrollLeft(), textArea.getScrollTop(), textArea.scrollWidth, textArea.scrollHeight,
					style.display, style.backgroundColor, style.color, style.fontFamily, style.fontSize, style.lineHeight,
					style.whiteSpace, style.wordBreak, style.overflowX, style.overflowY);
		}
	}

	private static void logIconBrowserState(Document page) {
		var results = page.getElementById("icon-results");
		if (results == null) return;
		var itemButton = page.getElementById("show-items");
		var effectButton = page.getElementById("show-effects");
		var selectedType = effectButton != null && effectButton.getAttribute("class").contains("primary")
				? "effect" : itemButton != null && itemButton.getAttribute("class").contains("primary") ? "item" : "unknown";
		var search = page.getElementById("icon-search");
		var count = page.getElementById("icon-result-count");
		var rect = results.getBoundingClientRect();
		var style = results.getComputedStyle();
		LOGGER.info("[PSE AUI DEBUG] icon-browser path={} type={} searchLength={} countText={} rect=({},{}-{},{};{}x{}) background={} overflow={}/{}",
				page.getPath(), selectedType, search == null || search.getValue() == null ? 0 : search.getValue().length(),
				count == null ? "<none>" : count.getTextContent(), rect.left, rect.top, rect.right, rect.bottom,
				rect.right - rect.left, rect.bottom - rect.top, style.backgroundColor, style.overflowX, style.overflowY);
	}

	static void logIconCatalog(Document page, String type, int queryLength, int totalMatches, int firstRow,
			int lastRow, int columns, int builtEntries, int effectTextureHits, int effectTextureMisses, Element firstOption) {
		LOGGER.info("[PSE AUI DEBUG] icon-catalog path={} type={} queryLength={} totalMatches={} visibleRows={}..{} columns={} builtEntries={} effectTextureHits={} effectTextureMisses={}",
				page.getPath(), type, queryLength, totalMatches, firstRow, lastRow, columns, builtEntries,
				effectTextureHits, effectTextureMisses);
		if (firstOption == null) return;
		var rect = firstOption.getBoundingClientRect();
		var style = firstOption.getComputedStyle();
		LOGGER.info("[PSE AUI DEBUG] first-icon-option id={} class={} rect=({},{}-{},{};{}x{}) background={} color={} border={} overflow={}",
				firstOption.getAttribute("data-icon"), firstOption.getAttribute("class"),
				rect.left, rect.top, rect.right, rect.bottom, rect.right - rect.left, rect.bottom - rect.top,
				style.backgroundColor, style.color, style.border, style.overflow);
	}
}
