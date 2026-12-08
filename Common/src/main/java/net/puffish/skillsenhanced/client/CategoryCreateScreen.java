package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.puffish.skillsenhanced.editor.EditorDocument;

/** Input form for creating a category in the active world data pack. */
final class CategoryCreateScreen extends Screen {
	private final EditorDocument currentDocument;
	private final Screen parent;
	private final CategoryActions categoryActions;
	private TextFieldWidget namespaceField;
	private TextFieldWidget categoryField;

	CategoryCreateScreen(EditorDocument currentDocument, Screen parent, CategoryActions categoryActions) {
		super(EditorLanguage.text("新建技能分类"));
		this.currentDocument = currentDocument;
		this.parent = parent;
		this.categoryActions = categoryActions;
	}

	@Override
	protected void init() {
		clearChildren();
		var panelWidth = Math.min(420, width - 24);
		var left = (width - panelWidth) / 2;
		var top = (height - 152) / 2;
		namespaceField = addDrawableChild(new TextFieldWidget(textRenderer, left + 154, top + 48, panelWidth - 172, 20,
				EditorLanguage.text("命名空间")));
		namespaceField.setMaxLength(64);
		namespaceField.setText(currentDocument.getNamespace());
		categoryField = addDrawableChild(new TextFieldWidget(textRenderer, left + 154, top + 78, panelWidth - 172, 20,
				EditorLanguage.text("分类 ID")));
		categoryField.setMaxLength(128);
		categoryField.setSuggestion(EditorLanguage.translate("例如 combat/weapon"));
		setInitialFocus(categoryField);
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("创建并打开"), button -> create())
				.dimensions(left + 40, top + 116, (panelWidth - 92) / 2, 20).build());
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("取消"), button -> returnToParent())
				.dimensions(left + 52 + (panelWidth - 92) / 2, top + 116, (panelWidth - 92) / 2, 20).build());
	}

	private void create() {
		var namespace = namespaceField.getText().trim();
		var categoryId = categoryField.getText().trim();
		if (namespace.isBlank() || categoryId.isBlank()) {
			return;
		}
		categoryActions.createCategory(namespace, categoryId);
		returnToParent();
	}

	private void returnToParent() {
		if (client != null) {
			client.setScreen(parent);
		}
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(parent, context, mouseX, mouseY, delta, width, height);
		var panelWidth = Math.min(420, width - 24);
		var left = (width - panelWidth) / 2;
		var top = (height - 152) / 2;
		context.fill(left, top, left + panelWidth, top + 152, 0xff20262d);
		context.fill(left, top, left + panelWidth, top + 2, EditorTheme.current().brightArgb());
		context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top + 12, 0xffffffff);
		context.drawTextWithShadow(textRenderer, EditorLanguage.text("命名空间"), left + 12, top + 54, 0xffd4dadd);
		context.drawTextWithShadow(textRenderer, EditorLanguage.text("分类 ID"), left + 12, top + 84, 0xffd4dadd);
		super.render(context, mouseX, mouseY, delta);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == 256) {
			returnToParent();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
