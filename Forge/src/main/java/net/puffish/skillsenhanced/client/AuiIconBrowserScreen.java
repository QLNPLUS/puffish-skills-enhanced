package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.MissingSprite;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Searchable item and status-effect icon picker for skill and category icons. */
final class AuiIconBrowserScreen extends AuiEditorFormScreen {
	private static final int GRID_ROW_PITCH = 38;
	private static volatile List<IconEntry> itemCatalog;
	private static volatile List<IconEntry> effectCatalog;

	private final Screen parent;
	private final Consumer<IconChoice> onSelected;
	private final List<IconPreview> previews = new ArrayList<>();
	private String type;
	private String query = "";
	private List<IconEntry> matches = List.of();
	private int renderedFirstRow = -1;
	private int renderedLastRow = -1;
	private int renderedColumns = -1;

	AuiIconBrowserScreen(Screen parent, String initialType, Consumer<IconChoice> onSelected) {
		this.parent = parent;
		this.type = initialType.equals("effect") ? "effect" : "item";
		this.onSelected = onSelected;
		setOverlayParent(parent);
	}

	@Override protected String title() { return "图标浏览器 · " + (type.equals("item") ? "物品" : "状态效果"); }
	@Override protected int panelWidth() { return 1200; }
	@Override protected String primaryActionLabel() { return "关闭"; }

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		var page = getLinkedDocument();
		var results = page == null ? null : page.getElementById("icon-results");
		if (results != null) {
			renderVisibleResults(page, results, false);
		}
		super.render(context, mouseX, mouseY, delta);
		renderIconPreviews(context);
	}

	@Override
	protected void buildForm(Document page) {
		var content = new StringBuilder("<div class=\"button-row\">")
				.append(button("show-items", "物品", type.equals("item") ? "primary" : ""))
				.append(button("show-effects", "状态效果", type.equals("effect") ? "primary" : ""))
				.append("</div>")
				.append(field("icon-search", "搜索 ID 或名称", query, "minecraft:book"))
				.append("<p class=\"hint\" id=\"icon-result-count\"></p>")
				.append("<div class=\"icon-browser-results\" id=\"icon-results\"></div>");
		setContent(page, content.toString());
		var results = element(page, "icon-results");
		if (results != null) {
			results.addEventListener("scroll", event -> renderVisibleResults(page, results, false));
			resetResults(page, results);
		}
	}

	private static List<IconEntry> catalog(String type) {
		if (type.equals("item")) {
			var cached = itemCatalog;
			if (cached != null) return cached;
			synchronized (AuiIconBrowserScreen.class) {
				if (itemCatalog == null) itemCatalog = buildItemCatalog();
				return itemCatalog;
			}
		}
		var cached = effectCatalog;
		if (cached != null) return cached;
		synchronized (AuiIconBrowserScreen.class) {
			if (effectCatalog == null) effectCatalog = buildEffectCatalog();
			return effectCatalog;
		}
	}

	private static List<IconEntry> buildItemCatalog() {
		var entries = new ArrayList<IconEntry>();
		for (var id : Registries.ITEM.getIds()) {
			var item = Registries.ITEM.get(id);
			entries.add(new IconEntry(id, item, null));
		}
		entries.sort(Comparator.comparing(entry -> entry.id().toString()));
		return List.copyOf(entries);
	}

	private static List<IconEntry> buildEffectCatalog() {
		var entries = new ArrayList<IconEntry>();
		for (var id : Registries.STATUS_EFFECT.getIds()) {
			var effect = Registries.STATUS_EFFECT.get(id);
			entries.add(new IconEntry(id, null, effect));
		}
		entries.sort(Comparator.comparing(entry -> entry.id().toString()));
		return List.copyOf(entries);
	}

	private void resetResults(Document page, Element results) {
		query = value(page, "icon-search", query);
		var needle = query.trim().toLowerCase(Locale.ROOT);
		matches = catalog(type).stream()
				.filter(entry -> needle.isEmpty() || entry.matches(needle))
				.toList();
		previews.clear();
		renderedFirstRow = -1;
		renderedLastRow = -1;
		renderedColumns = -1;
		results.setInnerHTML("");
		results.setScrollTop(0);
		if (matches.isEmpty()) {
			var empty = page.createElement("p");
			empty.setAttribute("class", "hint");
			empty.setTextContent(EditorLanguage.translate("没有匹配的图标。"));
			results.appendChild(empty);
		} else {
			var spacer = page.createElement("div");
			spacer.setAttribute("id", "icon-results-spacer");
			spacer.setAttribute("class", "icon-results-spacer");
			results.appendChild(spacer);
			renderVisibleResults(page, results, true);
		}
		setResultCount(page);
	}

	private void renderVisibleResults(Document page, Element results, boolean force) {
		if (element(page, "icon-results") != results || matches.isEmpty()) return;
		var spacer = element(page, "icon-results-spacer");
		if (spacer == null) return;
		var bounds = results.getBoundingClientRect();
		var columns = Math.max(1, (int) Math.floor(((bounds.right - bounds.left) - 12.0) / 154.0));
		var totalRows = (matches.size() + columns - 1) / columns;
		var visibleHeight = Math.max(0.0, bounds.bottom - bounds.top);
		var firstRow = Math.max(0, (int) Math.floor(results.getScrollTop() / GRID_ROW_PITCH) - 1);
		var lastRow = Math.min(totalRows,
				(int) Math.ceil((results.getScrollTop() + visibleHeight) / GRID_ROW_PITCH) + 1);
		if (!force && firstRow == renderedFirstRow && lastRow == renderedLastRow && columns == renderedColumns) return;

		spacer.setInlineStyleProperty("height", (totalRows * GRID_ROW_PITCH) + "px");
		spacer.setInnerHTML("");
		previews.clear();
		var availableGridWidth = Math.max(0.0, bounds.right - bounds.left - 12.0 - (columns - 1) * 4.0);
		var cardWidth = availableGridWidth / columns;
		var idTextWidth = Math.max(1, (int) Math.floor(cardWidth - 30.0));
		for (var rowIndex = firstRow; rowIndex < lastRow; rowIndex++) {
			var row = page.createElement("div");
			row.setAttribute("class", "icon-result-row");
			row.setInlineStyleProperty("top", (rowIndex * GRID_ROW_PITCH) + "px");
			row.setInlineStyleProperty("grid-template-columns", "repeat(" + columns + ", minmax(0, 1fr))");
			var rowStart = rowIndex * columns;
			var rowEnd = Math.min(matches.size(), rowStart + columns);
			for (var index = rowStart; index < rowEnd; index++) {
				var entry = matches.get(index);
				var option = page.createElement("button");
				option.setAttribute("type", "button");
				option.setAttribute("class", "icon-option");
				option.setAttribute("data-action", "select-icon");
				option.setAttribute("data-icon", entry.idText);
				option.setAttribute("data-icon-type", type);

				var preview = page.createElement("span");
				preview.setAttribute("class", "icon-option-preview");
				if (entry.item() != null) {
					// Let ApricityUI render items through its native ItemNode path. Drawing items
					// from a post-form overlay bypasses the document's item buffer and paint order.
					var itemPreview = new com.sighs.apricityui.element.Item(page);
					itemPreview.setAttribute("class", "icon-option-item");
					itemPreview.setTextContent(entry.idText);
					preview.appendChild(itemPreview);
				} else {
					previews.add(new IconPreview(preview, entry));
				}
				var labels = page.createElement("span");
				labels.setAttribute("class", "icon-option-labels");
				var name = page.createElement("span");
				name.setAttribute("class", "icon-option-name");
				name.setTextContent(EditorLanguage.translate(entry.name()));
				var id = page.createElement("span");
				id.setAttribute("class", "icon-option-id");
				id.setTextContent(displayId(entry.idText, idTextWidth));
				id.setAttribute("title", entry.idText);
				id.setAttribute("aria-label", entry.idText);
				labels.appendChild(name);
				labels.appendChild(id);
				option.appendChild(preview);
				option.appendChild(labels);
				row.appendChild(option);
			}
			spacer.appendChild(row);
		}
		renderedFirstRow = firstRow;
		renderedLastRow = lastRow;
		renderedColumns = columns;
		setResultCount(page);
	}

	private String displayId(String id, int maxWidth) {
		if (textRenderer.getWidth(id) <= maxWidth) {
			return id;
		}
		var ellipsis = "…";
		var prefixWidth = Math.max(0, maxWidth - textRenderer.getWidth(ellipsis));
		var prefix = textRenderer.trimToWidth(id, prefixWidth);
		return prefix.isEmpty() ? ellipsis : prefix + ellipsis;
	}

	private void setResultCount(Document page) {
		var countElement = element(page, "icon-result-count");
		if (countElement == null) return;
		var text = "共 " + matches.size() + " 个结果（仅渲染视口附近的图标）";
		countElement.setTextContent(EditorLanguage.translate(text));
	}

	private void renderIconPreviews(DrawContext context) {
		var page = getLinkedDocument();
		var results = page == null ? null : page.getElementById("icon-results");
		if (results == null || previews.isEmpty()) return;

		var clip = results.getBoundingClientRect();
		var pageScaleX = Math.max(0.0001, page.getViewportScaleX());
		var pageScaleY = Math.max(0.0001, page.getViewportScaleY());
		var client = MinecraftClient.getInstance();
		// Flush the DOM widgets before drawing atlas sprites above the form.
		context.draw();
		client.getBufferBuilders().getEntityVertexConsumers().draw();
		var matrices = context.getMatrices();
		matrices.push();
		matrices.translate(0.0, 0.0, documentZ() + 12.0);
		matrices.scale((float) pageScaleX, (float) pageScaleY, 1.0f);
		try {
			for (var preview : previews) {
				var bounds = preview.element().getBoundingClientRect();
				if (bounds.bottom <= clip.top || bounds.top >= clip.bottom
						|| bounds.right <= clip.left || bounds.left >= clip.right) continue;
				var x = (int) Math.round((bounds.left + bounds.right) / 2.0 - 8.0);
				var y = (int) Math.round((bounds.top + bounds.bottom) / 2.0 - 8.0);
				var sprite = client.getStatusEffectSpriteManager().getSprite(preview.entry().effect());
				if (sprite.getContents().getId().equals(MissingSprite.getMissingSpriteId())) {
					context.drawItem(new ItemStack(Items.POTION), x, y);
				} else {
					context.drawSprite(x, y, 1, 16, 16, sprite, 1.0f, 1.0f, 1.0f, 1.0f);
				}
			}
		} finally {
			context.draw();
			client.getBufferBuilders().getEntityVertexConsumers().draw();
			context.draw();
			matrices.pop();
		}
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		switch (action) {
			case "show-items" -> setType("item", page);
			case "show-effects" -> setType("effect", page);
			case "select-icon" -> {
				onSelected.accept(new IconChoice(target.getAttribute("data-icon-type"), target.getAttribute("data-icon")));
				back();
			}
			case "save", "back" -> back();
			default -> { }
		}
	}

	private void setType(String type, Document page) {
		query = value(page, "icon-search", query);
		this.type = type;
		populatePage(page);
	}

	@Override
	protected void handleInput(Element target, Document page) {
		if (!"icon-search".equals(target.getAttribute("id"))) return;
		query = target.getValue() == null ? "" : target.getValue();
		var results = element(page, "icon-results");
		if (results != null) resetResults(page, results);
	}

	@Override protected void back() { returnTo(parent); }

	private static final class IconEntry {
		private final Identifier id;
		private final String idText;
		private final String normalizedId;
		private final Item item;
		private final StatusEffect effect;
		private volatile String displayName;
		private volatile String normalizedName;

		private IconEntry(Identifier id, Item item, StatusEffect effect) {
			this.id = id;
			this.idText = id.toString();
			this.normalizedId = idText.toLowerCase(Locale.ROOT);
			this.item = item;
			this.effect = effect;
		}

		private Identifier id() { return id; }
		private Item item() { return item; }
		private StatusEffect effect() { return effect; }

		private String name() {
			var name = displayName;
			if (name == null) {
				name = item != null ? item.getName().getString() : effect.getName().getString();
				displayName = name;
			}
			return name;
		}

		private boolean matches(String needle) {
			return normalizedId.contains(needle) || normalizedName().contains(needle);
		}

		private String normalizedName() {
			var name = normalizedName;
			if (name == null) {
				name = name().toLowerCase(Locale.ROOT);
				normalizedName = name;
			}
			return name;
		}
	}
	private record IconPreview(Element element, IconEntry entry) { }

	record IconChoice(String type, String value) { }
}
