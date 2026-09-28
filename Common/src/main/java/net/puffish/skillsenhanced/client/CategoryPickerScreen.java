package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.Consumer;

/** Simple native dropdown panel used when the optional AUI screen is unavailable. */
final class CategoryPickerScreen extends Screen {
	private static final int PAGE_SIZE = 8;
	private final Screen parent;
	private final List<String> categories;
	private final String selected;
	private final Consumer<String> selectionHandler;
	private int page;

	CategoryPickerScreen(Screen parent, List<String> categories, String selected, Consumer<String> selectionHandler) {
		super(EditorLanguage.text("选择技能分类"));
		this.parent = parent;
		this.categories = List.copyOf(categories);
		this.selected = selected;
		this.selectionHandler = selectionHandler;
	}

	@Override
	protected void init() {
		clearChildren();
		var panelWidth = Math.min(360, width - 24);
		var left = (width - panelWidth) / 2;
		var top = Math.max(28, (height - 220) / 2);
		var pageCount = Math.max(1, (categories.size() + PAGE_SIZE - 1) / PAGE_SIZE);
		page = Math.max(0, Math.min(page, pageCount - 1));
		var start = page * PAGE_SIZE;
		var end = Math.min(categories.size(), start + PAGE_SIZE);
		for (var i = start; i < end; i++) {
			var category = categories.get(i);
			var label = (category.equals(selected) ? "✓  " : "    ") + category;
			var row = i - start;
			addDrawableChild(ButtonWidget.builder(EditorLanguage.text(label), button -> {
				selectionHandler.accept(category);
				if (client != null) {
					client.setScreen(parent);
				}
			}).dimensions(left + 12, top + 30 + row * 24, panelWidth - 24, 22).build());
		}
		if (pageCount > 1) {
			addDrawableChild(ButtonWidget.builder(EditorLanguage.text("‹"), button -> {
				page = Math.max(0, page - 1);
				init();
			}).dimensions(left + 12, top + 30 + PAGE_SIZE * 24, 32, 20).build());
			addDrawableChild(ButtonWidget.builder(EditorLanguage.text("›"), button -> {
				page = Math.min(pageCount - 1, page + 1);
				init();
			}).dimensions(left + 48, top + 30 + PAGE_SIZE * 24, 32, 20).build());
		}
		addDrawableChild(ButtonWidget.builder(EditorLanguage.text("返回"), button -> {
			if (client != null) {
				client.setScreen(parent);
			}
		}).dimensions(left + panelWidth - 88, top + 30 + Math.min(PAGE_SIZE, end - start) * 24, 76, 20).build());
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		EditorOverlayNavigation.renderBehind(parent, context, mouseX, mouseY, delta, width, height);
		var panelWidth = Math.min(360, width - 24);
		var left = (width - panelWidth) / 2;
		var top = Math.max(28, (height - 220) / 2);
		var rowCount = Math.min(PAGE_SIZE, Math.max(0, categories.size() - page * PAGE_SIZE));
		var panelHeight = 60 + Math.max(1, rowCount) * 24;
		context.fill(left, top, left + panelWidth, top + panelHeight, 0xff20262d);
		context.fill(left, top, left + panelWidth, top + 2, EditorTheme.current().brightArgb());
		context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top + 9, 0xffffffff);
		if (categories.isEmpty()) {
			context.drawCenteredTextWithShadow(textRenderer, EditorLanguage.text("没有找到可用分类"), width / 2, top + 36, 0xffb4bdc1);
		}
		super.render(context, mouseX, mouseY, delta);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void close() {
		if (client != null) {
			client.setScreen(parent);
		}
	}
}
