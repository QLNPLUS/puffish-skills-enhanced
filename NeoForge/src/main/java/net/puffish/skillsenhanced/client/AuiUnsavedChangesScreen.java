package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.gui.screens.Screen;

/** AUI confirmation shown before discarding or saving pending editor changes. */
final class AuiUnsavedChangesScreen extends AuiEditorFormScreen {
	private final Screen parent;
	private final SkillsEditorScreen canvas;
	private final Runnable continueAction;

	AuiUnsavedChangesScreen(Screen parent, SkillsEditorScreen canvas, Runnable continueAction) {
		this.parent = parent;
		this.canvas = canvas;
		this.continueAction = continueAction;
		setOverlayParent(parent);
	}

	@Override protected String title() { return "有未保存的数据"; }
	@Override protected int panelWidth() { return 430; }
	@Override protected String primaryActionLabel() { return "保存并继续"; }
	@Override protected String primaryAction() { return "save-and-continue"; }
	@Override protected String secondaryActionLabel() { return "不保存并继续"; }
	@Override protected String secondaryAction() { return "discard-and-continue"; }
	@Override protected String secondaryActionClass() { return "danger"; }

	@Override
	protected void buildForm(Document page) {
		setContent(page, "<p class=\"hint accent-hint\">检测到尚未保存的修改。选择如何继续。</p>");
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		switch (action) {
			case "save-and-continue" -> {
				if (canvas.saveForContinue()) {
					continueNow();
				} else {
					setError(page, canvas.getStatus());
				}
			}
			case "discard-and-continue" -> {
				canvas.discardUnsavedChanges();
				continueNow();
			}
			case "back" -> back();
			default -> { }
		}
	}

	private void continueNow() {
		returnTo(parent);
		continueAction.run();
	}

	@Override
	protected void back() {
		returnTo(parent);
	}
}
