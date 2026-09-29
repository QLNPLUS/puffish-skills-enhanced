package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Searchable item and status-effect icon picker for skill and category icons. */
final class AuiIconBrowserScreen extends AuiEditorFormScreen {
	private static final int RESULTS_PER_BATCH = 80;
	private static final int GRID_ROW_PITCH = 38;
	private static volatile List<IconEntry> itemCatalog;
	private static volatile List<IconEntry> effectCatalog;

	private final Screen parent;
	private final Consumer<IconChoice> onSelected;
	private final List<IconPreview> previews = new ArrayList<>();
	private String type;
	private String query = "";
	private List<IconEntry> matches = List.of();
	private int shownResultCount;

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
			results.addEventListener("scroll", event -> appendWhenNearEnd(page, results));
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
		shownResultCount = 0;
		results.setInnerHTML("");
		results.setScrollTop(0);
		if (matches.isEmpty()) {
			var empty = page.createElement("p");
			empty.setAttribute("class", "hint");
			empty.setTextContent(EditorLanguage.translate("没有匹配的图标。"));
			results.appendChild(empty);
		} else {
			appendNextBatch(page, results);
		}
		setResultCount(page);
	}

	private void appendWhenNearEnd(Document page, Element results) {
		if (element(page, "icon-results") != results || shownResultCount >= matches.size()) return;
		var bounds = results.getBoundingClientRect();
		var visibleHeight = Math.max(0.0, bounds.bottom - bounds.top);
		if (results.getScrollTop() + visibleHeight >= results.scrollHeight - GRID_ROW_PITCH * 2.0) {
			appendNextBatch(page, results);
		}
	}

	private void appendNextBatch(Document page, Element results) {
		if (element(page, "icon-results") != results) return;
		var end = Math.min(matches.size(), shownResultCount + RESULTS_PER_BATCH);
		for (var index = shownResultCount; index < end; index++) {
			var entry = matches.get(index);
			var option = page.createElement("button");
			option.setAttribute("type", "button");
			option.setAttribute("class", "icon-option");
			option.setAttribute("data-action", "select-icon");
			option.setAttribute("data-icon", entry.id().toString());
			option.setAttribute("data-icon-type", type);

			var preview = page.createElement("span");
			preview.setAttribute("class", "icon-option-preview");
			var labels = page.createElement("span");
			labels.setAttribute("class", "icon-option-labels");
			var name = page.createElement("span");
			name.setAttribute("class", "icon-option-name");
			name.setTextContent(EditorLanguage.translate(entry.name()));
			var id = page.createElement("span");
			id.setAttribute("class", "icon-option-id");
			id.setTextContent(entry.id().toString());
			labels.appendChild(name);
			labels.appendChild(id);
			option.appendChild(preview);
			option.appendChild(labels);
			results.appendChild(option);
			previews.add(new IconPreview(preview, entry));
		}
		shownResultCount = end;
		setResultCount(page);
	}

	private void setResultCount(Document page) {
		var countElement = element(page, "icon-result-count");
		if (countElement == null) return;
		var text = "显示 " + shownResultCount + " / " + matches.size() + " 个结果";
		if (shownResultCount < matches.size()) text += "（滚动加载）";
		countElement.setTextContent(EditorLanguage.translate(text));
	}

	private void renderIconPreviews(DrawContext context) {
		var page = getLinkedDocument();
		var results = page == null ? null : page.getElementById("icon-results");
		if (results == null || previews.isEmpty()) return;

		var clip = results.getBoundingClientRect();
		var pageScaleX = Math.max(0.0001, page.getViewportScaleX());
		var pageScaleY = Math.max(0.0001, page.getViewportScaleY());
		var columns = Math.max(1, (int) Math.floor(((clip.right - clip.left) - 12.0) / 154.0));
		var firstRow = Math.max(0, (int) Math.floor(results.getScrollTop() / GRID_ROW_PITCH) - 1);
		var lastRow = (int) Math.ceil((results.getScrollTop() + clip.bottom - clip.top) / GRID_ROW_PITCH) + 1;
		var start = Math.min(previews.size(), firstRow * columns);
		var end = Math.min(previews.size(), Math.max(start, lastRow * columns));

		var client = MinecraftClient.getInstance();
		// Flush DOM widgets first, then submit item/effect sprites above the form at a higher Z.
		context.draw();
		client.getBufferBuilders().getEntityVertexConsumers().draw();
		var matrices = context.getMatrices();
		matrices.push();
		matrices.translate(0.0, 0.0, documentZ() + 12.0);
		matrices.scale((float) pageScaleX, (float) pageScaleY, 1.0f);
		for (int index = start; index < end; index++) {
			var preview = previews.get(index);
			var bounds = preview.element().getBoundingClientRect();
			if (bounds.bottom <= clip.top || bounds.top >= clip.bottom
					|| bounds.right <= clip.left || bounds.left >= clip.right) continue;
			var x = (int) Math.round((bounds.left + bounds.right) / 2.0 - 8.0);
			var y = (int) Math.round((bounds.top + bounds.bottom) / 2.0 - 8.0);
			var entry = preview.entry();
			if (entry.effect() != null) {
				var sprite = client.getStatusEffectSpriteManager().getSprite(entry.effect());
				context.drawSprite(x, y, 1, 16, 16, sprite);
			} else if (entry.item() != null) {
				context.drawItem(new ItemStack(entry.item()), x, y);
			}
		}
		context.draw();
		client.getBufferBuilders().getEntityVertexConsumers().draw();
		context.draw();
		matrices.pop();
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
		private final Item item;
		private final StatusEffect effect;
		private volatile String displayName;

		private IconEntry(Identifier id, Item item, StatusEffect effect) {
			this.id = id;
			this.idText = id.toString();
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
			return idText.toLowerCase(Locale.ROOT).contains(needle)
					|| name().toLowerCase(Locale.ROOT).contains(needle);
		}
	}
	private record IconPreview(Element element, IconEntry entry) { }

	record IconChoice(String type, String value) { }
}
