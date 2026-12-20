package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.puffish.skillsenhanced.editor.EditorDocument;

/** Input form for creating a category in the active world data pack. */
final class CategoryCreateScreen extends Screen {
	private final EditorDocument currentDocument;
	private final Screen parent;
	private final CategoryActions categoryActions;
	private EditBox namespaceField;
	private EditBox categoryField;

	CategoryCreateScreen(EditorDocument currentDocument, Screen parent, CategoryActions categoryActions) {
		super(EditorLanguage.text("新建技能分类"));
		this.currentDocument = currentDocument;
		this.parent = parent;
		this.categoryActions = categoryActions;
	}

	@Override
	protected void init() {
		clearWidgets();
		var panelWidth = Math.min(420, width - 24);
		var left = (width - panelWidth) / 2;
		var top = (height - 152) / 2;
		namespaceField = addRenderableWidget(new EditBox(font, left + 154, top + 48, panelWidth - 172, 20,
				EditorLanguage.text("命名空间")));
		namespaceField.setMaxLength(64);
		namespaceField.setValue(currentDocument.getNamespace());
		categoryField = addRenderableWidget(new EditBox(font, left + 154, top + 78, panelWidth - 172, 20,
				EditorLanguage.text("分类 ID")));
		categoryField.setMaxLength(128);
		categoryField.setSuggestion(EditorLanguage.translate("例如 combat/weapon"));
		setInitialFocus(categoryField);
		addRenderableWidget(Button.builder(EditorLanguage.text("创建并打开"), button -> create())
				.bounds(left + 40, top + 116, (panelWidth - 92) / 2, 20).build());
		addRenderableWidget(Button.builder(EditorLanguage.text("取消"), button -> returnToParent())
				.bounds(left + 52 + (panelWidth - 92) / 2, top + 116, (panelWidth - 92) / 2, 20).build());
	}

	private void create() {
		var namespace = namespaceField.getValue().trim();
		var categoryId = categoryField.getValue().trim();
		if (namespace.isBlank() || categoryId.isBlank()) {
			return;
		}
		categoryActions.createCategory(namespace, categoryId);
		returnToParent();
	}

	private void returnToParent() {
		if (minecraft != null) {
			minecraft.setScreen(parent);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(parent, context, mouseX, mouseY, delta, width, height);
		var panelWidth = Math.min(420, width - 24);
		var left = (width - panelWidth) / 2;
		var top = (height - 152) / 2;
		context.fill(left, top, left + panelWidth, top + 152, 0xff20262d);
		context.fill(left, top, left + panelWidth, top + 2, EditorTheme.current().brightArgb());
		UiDraw.centeredText(context, font, title, width / 2, top + 12, 0xffffffff);
		UiDraw.text(context, font, EditorLanguage.text("命名空间"), left + 12, top + 54, 0xffd4dadd);
		UiDraw.text(context, font, EditorLanguage.text("分类 ID"), left + 12, top + 84, 0xffd4dadd);
		super.extractRenderState(context, mouseX, mouseY, delta);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event.key() == 256) {
			returnToParent();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
