package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.gui.screens.Screen;
import net.puffish.skillsenhanced.editor.EditorDocument;

/** AUI overlay form for creating a category without leaving the skill editor. */
final class AuiCategoryCreateScreen extends AuiEditorFormScreen {
	private final EditorDocument editor;
	private final SkillsEditorScreen canvas;
	private final Screen returnScreen;
	private final CategoryActions categoryActions;

	AuiCategoryCreateScreen(EditorDocument editor, SkillsEditorScreen canvas, Screen returnScreen,
			CategoryActions categoryActions) {
		this.editor = editor;
		this.canvas = canvas;
		this.returnScreen = returnScreen;
		this.categoryActions = categoryActions;
		setOverlayParent(returnScreen);
	}

	@Override protected String title() { return "新建技能分类"; }
	@Override protected int panelWidth() { return 430; }
	@Override protected String primaryActionLabel() { return "创建并打开"; }

	@Override
	protected void buildForm(Document page) {
		var content = new StringBuilder();
		content.append(field("new-category-namespace", "命名空间", editor.getNamespace()))
				.append(field("new-category-id", "分类 ID", "", "combat/weapon"))
				.append("<p class=\"hint\">分类 ID 支持使用 / 创建子目录，例如 combat/weapon。</p>");
		setContent(page, content.toString());
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		if (action.equals("back")) {
			back();
			return;
		}
		if (!action.equals("save")) {
			return;
		}
		var namespace = value(page, "new-category-namespace", "").trim();
		var categoryId = value(page, "new-category-id", "").trim();
		if (namespace.isBlank() || categoryId.isBlank()) {
			setError(page, "命名空间和分类 ID 不能为空。");
			return;
		}
		categoryActions.createCategory(namespace, categoryId);
		canvas.setStatus("正在创建分类 " + namespace + ":" + categoryId + "…");
		back();
	}

	@Override
	protected void back() {
		returnTo(returnScreen);
	}
}
