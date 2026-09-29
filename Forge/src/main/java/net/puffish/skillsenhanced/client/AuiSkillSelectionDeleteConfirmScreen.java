package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.gui.screen.Screen;

/** Confirmation shown before deleting the currently selected canvas instances. */
final class AuiSkillSelectionDeleteConfirmScreen extends AuiEditorFormScreen {
	private final SkillsEditorScreen canvas;
	private final Screen parent;
	private final int selectedCount;

	AuiSkillSelectionDeleteConfirmScreen(SkillsEditorScreen canvas, Screen parent) {
		this.canvas = canvas;
		this.parent = parent;
		this.selectedCount = canvas.getSelectedSkillCount();
		setOverlayParent(parent);
	}

	@Override protected String title() { return "删除技能实例"; }
	@Override protected int panelWidth() { return 560; }
	@Override protected String primaryActionLabel() { return "确认删除"; }
	@Override protected String primaryActionClass() { return "danger"; }
	@Override protected String primaryAction() { return "delete-selected"; }

	@Override
	protected void buildForm(Document page) {
		setContent(page, "<p class=\"hint accent-hint\">确认删除选中的 " + selectedCount
				+ " 个技能实例及其相关连线？</p><p class=\"hint\">未被其他实例引用的技能定义也会一并移除。</p>");
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		if (action.equals("delete-selected")) {
			canvas.deleteSelectedSkills();
			returnTo(parent);
		} else if (action.equals("back")) {
			back();
		}
	}

	@Override
	protected void back() {
		returnTo(parent);
	}
}
