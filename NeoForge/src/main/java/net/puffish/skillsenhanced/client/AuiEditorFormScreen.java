package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.event.Event;
import com.sighs.apricityui.event.MouseEvent;
import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import com.sighs.apricityui.screen.ApricityScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** Shared AUI shell and form helpers for the editor's secondary windows. */
abstract class AuiEditorFormScreen extends ApricityScreen {
	private static final float FORM_DOCUMENT_Z = 650.0f;
	private static final float FORM_DOCUMENT_Z_STEP = 180.0f;
	private Document boundDocument;
	private Screen overlayParent;
	private Document lastThemedDocument;
	private EditorTheme.ColorTheme lastAppliedTheme;

	protected AuiEditorFormScreen() {
		super("screens/editor_form.html");
	}

	@Override
	protected void init() {
		super.init();
		var client = Minecraft.getInstance();
		EditorTheme.loadIfNeeded(client.gameDirectory.toPath());
		var page = getLinkedDocument();
		applyEditorViewport(page);
		populatePage(page);
	}

	@Override
	public void resize(int width, int height) {
		super.resize(width, height);
		var page = getLinkedDocument();
		applyEditorViewport(page);
		populatePage(page);
	}

	private void applyEditorViewport(Document page) {
		if (page != null) {
			page.setViewportZoom(EditorTheme.uiScale());
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		var page = getLinkedDocument();
		applyTheme(page);
		if (overlayParent != null) {
			EditorOverlayNavigation.renderBehind(overlayParent, context, mouseX, mouseY, delta, width, height);
			if (overlayParent instanceof ApricityScreen) {
				renderNestedOverlayBarrier(context);
			}
		}
		var matrices = context.pose();
		matrices.pushMatrix();
		matrices.translate(0.0f, 0.0f);
		var documentStarted = EditorRenderDiagnostics.start(EditorRenderDiagnostics.AUI_DOCUMENT);
		try {
			super.extractRenderState(context, mouseX, mouseY, delta);
			UiDraw.flush(context);
		} finally {
			matrices.popMatrix();
			EditorRenderDiagnostics.record(EditorRenderDiagnostics.AUI_DOCUMENT, documentStarted);
		}
		AuiRuntimeDiagnostics.capture(this, page, overlayParent,
				overlayParent instanceof ApricityScreen, documentZ());
		if (!EditorOverlayNavigation.isRenderingBehind()) {
			EditorRenderDiagnostics.renderOverlay(context, font, 8, 8, width);
		}
	}

	private void renderNestedOverlayBarrier(GuiGraphicsExtractor context) {
		var matrices = context.pose();
		matrices.pushMatrix();
		try {
			matrices.translate(0.0f, 0.0f);
			context.fill(0, 0, width, height, 0x00000000);
			UiDraw.flush(context);
		} finally {
			matrices.popMatrix();
		}
	}

	@Override
	public void removed() {
		if (EditorOverlayNavigation.isOpeningOverlayFrom(this)) {
			return;
		}
		super.removed();
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		int keyCode = event.key();
		int scanCode = event.scancode();
		int modifiers = event.modifiers();
		if (keyCode == GLFW.GLFW_KEY_F8) {
			EditorRenderDiagnostics.toggle();
			return true;
		}
		var historyContext = historyContext();
		if (historyContext != null && EditorHistoryShortcuts.handleKeyPress(historyContext, keyCode, modifiers)) {
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			back();
			return true;
		}
		return super.keyPressed(event);
	}

	protected abstract String title();
	protected abstract int panelWidth();
	protected abstract void buildForm(Document page);
	protected abstract void handleAction(String action, Element target, Document page);
	protected void handleInput(Element target, Document page) { }
	protected abstract void back();
	protected String primaryActionLabel() { return "保存"; }
	protected String primaryActionClass() { return "primary"; }
	protected String primaryAction() { return "save"; }
	protected String secondaryActionLabel() { return null; }
	protected String secondaryAction() { return ""; }
	protected String secondaryActionClass() { return ""; }

	protected final void setOverlayParent(Screen overlayParent) {
		this.overlayParent = overlayParent;
	}

	private EditorHistoryContext historyContext() {
		var parent = overlayParent;
		while (parent instanceof AuiEditorFormScreen form) {
			parent = form.overlayParent;
		}
		return parent instanceof EditorHistoryContext context ? context : null;
	}

	protected final float documentZ() {
		var z = FORM_DOCUMENT_Z;
		var parent = overlayParent;
		while (parent instanceof AuiEditorFormScreen form) {
			z = Math.min(880.0f, z + FORM_DOCUMENT_Z_STEP);
			parent = form.overlayParent;
		}
		return z;
	}

	protected final void populatePage(Document page) {
		if (page == null) {
			return;
		}
		var titleElement = page.getElementById("form-title");
		if (titleElement != null) {
			titleElement.setTextContent(EditorLanguage.translate(title()));
		}
		var primaryAction = page.getElementById("form-primary-action");
		if (primaryAction != null) {
			primaryAction.setTextContent(EditorLanguage.translate(primaryActionLabel()));
			primaryAction.setAttribute("data-action", primaryAction());
			primaryAction.setAttribute("class", primaryActionClass());
		}
		var secondaryAction = page.getElementById("form-secondary-action");
		if (secondaryAction != null) {
			var label = secondaryActionLabel();
			secondaryAction.setTextContent(label == null ? "" : EditorLanguage.translate(label));
			secondaryAction.setAttribute("data-action", secondaryAction());
			secondaryAction.setAttribute("class", secondaryActionClass());
			secondaryAction.setInlineStyleProperty("display", label == null ? "none" : "flex");
		}
		var backAction = page.getElementById("form-back-action");
		if (backAction != null) {
			backAction.setTextContent(EditorLanguage.translate("返回"));
		}
		var window = page.getElementById("form-window");
		if (window != null) {
			var viewport = page.getViewportSize();
			window.setInlineStyleProperty("width", panelWidth() + "px");
			window.setInlineStyleProperty("max-width", Math.max(80.0, viewport.width() - 16.0) + "px");
			window.setInlineStyleProperty("max-height", Math.max(80.0, viewport.height() - 16.0) + "px");
			window.setAttribute("class", panelWidth() >= 900 ? "wide-form" : "");
		}
		applyTheme(page);
		buildForm(page);
		if (boundDocument != page) {
			boundDocument = page;
			page.addEventListener("mousedown", this::onMouseDown);
			page.addEventListener("input", this::onInput);
		}
	}

	private void applyTheme(Document page) {
		if (page == null) {
			return;
		}
		var theme = EditorTheme.current();
		if (page == lastThemedDocument && theme == lastAppliedTheme) {
			return;
		}
		var window = page.getElementById("form-window");
		if (window == null) {
			return;
		}
		window.setInlineStyleProperty("--bedrock-green", theme.primaryCss());
		window.setInlineStyleProperty("--bedrock-green-bright", theme.brightCss());
		window.setInlineStyleProperty("--bedrock-green-hover", theme.hoverCss());
		window.setInlineStyleProperty("--bedrock-selected-bg", theme.selectedCss());
		window.setInlineStyleProperty("--bedrock-accent-light", theme.lightCss());
		window.setInlineStyleProperty("--bedrock-accent-text", theme.accentTextCss());
		lastThemedDocument = page;
		lastAppliedTheme = theme;
	}

	protected final void setContent(Document page, String html) {
		var content = page.getElementById("form-content");
		if (content != null) {
			content.setInnerHTML(EditorLanguage.translateHtml(html));
		}
	}

	protected final Element element(Document page, String id) {
		return page == null ? null : page.getElementById(id);
	}

	protected final String value(Document page, String id, String fallback) {
		var element = element(page, id);
		return element == null || element.getValue() == null ? fallback : element.getValue();
	}

	protected final void setValue(Document page, String id, String value) {
		var element = element(page, id);
		if (element != null) {
			element.setValue(value == null ? "" : value);
		}
	}

	protected final void setText(Document page, String id, String text) {
		var element = element(page, id);
		if (element != null) {
			element.setTextContent(EditorLanguage.translate(text == null ? "" : text));
		}
	}

	protected final void setError(Document page, String text) {
		setText(page, "form-error", text);
	}

	protected final void showScreen(Screen screen) {
		if (screen instanceof AuiEditorFormScreen formScreen) {
			formScreen.setOverlayParent(this);
		}
		EditorOverlayNavigation.open(Minecraft.getInstance(), this, screen);
	}

	protected final void returnTo(Screen screen) {
		Minecraft.getInstance().setScreen(screen);
	}

	protected final String field(String id, String label, String value) {
		return field(id, label, value, "");
	}

	protected final String field(String id, String label, String value, String placeholder) {
		return "<div class=\"field-row\"><label class=\"field-label\" for=\"" + escapeHtml(id)
				+ "\">" + escapeHtml(label) + "</label><input class=\"field-input\" id=\"" + escapeHtml(id)
				+ "\" type=\"text\" value=\"" + escapeHtml(value) + "\" placeholder=\""
				+ escapeHtml(placeholder) + "\"></div>";
	}

	protected final String textArea(String id, String label, String value, String classes) {
		return textArea(id, label, value, classes, "");
	}

	protected final String textArea(String id, String label, String value, String classes, String rowClasses) {
		var rowClass = rowClasses.isBlank() ? "" : " " + escapeHtml(rowClasses);
		return "<div class=\"field-row" + rowClass + "\"><label class=\"field-label\" for=\"" + escapeHtml(id)
				+ "\">" + escapeHtml(label) + "</label><textarea class=\"field-area " + escapeHtml(classes)
				+ "\" id=\"" + escapeHtml(id) + "\">" + escapeHtml(value) + "</textarea></div>";
	}

	protected final String button(String action, String label) {
		return button(action, label, "");
	}

	protected final String button(String action, String label, String classes) {
		return "<button type=\"button\" data-action=\"" + escapeHtml(action) + "\" class=\""
				+ escapeHtml(classes) + "\">" + escapeHtml(label) + "</button>";
	}

	protected final String escapeHtml(String value) {
		if (value == null) {
			return "";
		}
		return value.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;")
				.replace("\"", "&quot;")
				.replace("'", "&#39;");
	}

	private void onMouseDown(Event event) {
		if (!(event instanceof MouseEvent mouse) || mouse.button != GLFW.GLFW_MOUSE_BUTTON_1) {
			return;
		}
		var actionElement = closestAction(event.target);
		if (actionElement == null) {
			return;
		}
		event.preventDefault();
		var document = historyContext();
		if (document != null) document.historyDocument().beginUndoableEdit();
		try {
			handleAction(actionElement.getAttribute("data-action"), actionElement, getLinkedDocument());
		} finally {
			if (document != null) document.historyDocument().endUndoableEdit();
		}
	}

	private void onInput(Event event) {
		if (event.target instanceof Element target) {
			handleInput(target, getLinkedDocument());
		}
	}

	private Element closestAction(Object target) {
		if (!(target instanceof Element element)) {
			return null;
		}
		var current = element;
		while (current != null) {
			if (current.hasAttribute("data-action")) {
				return current;
			}
			current = current.parentElement;
		}
		return null;
	}

}
