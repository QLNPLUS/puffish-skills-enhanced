package net.puffish.skillsenhanced.client;

import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import net.minecraft.client.gui.screens.Screen;
import net.puffish.skillsenhanced.editor.EditorDocument;

final class AuiCategoryPropertiesScreen extends AuiEditorFormScreen {
	private final EditorDocument editor;
	private final SkillsEditorScreen canvas;
	private final Screen returnScreen;
	private String iconType;
	private String backgroundPosition;
	private boolean customBackground;
	private boolean unlockedByDefault;
	private boolean exclusiveRoot;
	private boolean eraseOnDeath;
	private boolean deleteArmed;

	AuiCategoryPropertiesScreen(EditorDocument editor, SkillsEditorScreen canvas, Screen returnScreen) {
		this.editor = editor;
		this.canvas = canvas;
		this.returnScreen = returnScreen;
		setOverlayParent(returnScreen);
		iconType = editor.getCategoryIconType();
		backgroundPosition = editor.getCategoryBackgroundPosition();
		customBackground = editor.isCustomBackground();
		unlockedByDefault = editor.getCategoryBoolean("unlocked_by_default", true);
		exclusiveRoot = editor.getCategoryBoolean("exclusive_root", false);
		eraseOnDeath = editor.getCategoryBoolean("erase_on_death", false);
	}

	@Override protected String title() { return "分类设置 · " + editor.getNamespace() + ":" + editor.getCategoryId(); }
	@Override protected int panelWidth() { return 1120; }

	@Override
	protected void buildForm(Document page) {
		var content = new StringBuilder("<div class=\"form-columns compact-properties-form category-form-columns\"><div class=\"form-column\">");
		content.append(field("cat-title", "标题", editor.getCategoryString("title", editor.getCategoryId())));
		content.append(textArea("cat-description", "说明", editor.getCategoryString("description", ""), "", "category-description-row"));
		content.append("<div class=\"field-row icon-value-row\"><label class=\"field-label\" for=\"cat-icon\">分类图标值</label>")
				.append("<input class=\"field-input\" id=\"cat-icon\" type=\"text\" value=\"")
				.append(escapeHtml(editor.getCategoryIconValue())).append("\" placeholder=\"")
				.append(iconType.equals("texture") ? "namespace:textures/gui/category_icon.png" : "")
				.append("\"><button id=\"cat-icon-type\" type=\"button\" data-action=\"cycle-icon\">图标类型: ")
				.append(escapeHtml(iconType)).append("</button><button type=\"button\" data-action=\"browse-icon\">浏览</button></div>")
				.append("</div><div class=\"form-column\"><div class=\"section-title\">背景</div>")
				.append(field("cat-background", "背景纹理", editor.getCategoryBackgroundTexture("minecraft:textures/gui/advancements/backgrounds/stone.png"),
						"namespace:textures/gui/category_background.png"))
				.append(field("cat-bg-width", "自定义宽度", Integer.toString(editor.getCategoryBackgroundWidth())))
				.append(field("cat-bg-height", "自定义高度", Integer.toString(editor.getCategoryBackgroundHeight())))
				.append("<div class=\"button-row\">")
				.append(button("toggle-background", "背景格式: " + (customBackground ? "自定义" : "原版平铺"), "", "cat-background-type"))
				.append(button("cycle-position", "背景定位: " + positionLabel(backgroundPosition), "", "cat-background-position"))
				.append("</div><div class=\"section-title\">点数与行为</div>")
				.append(field("cat-starting-points", "起始点数", Integer.toString(editor.getCategoryInt("starting_points", 0))))
				.append(field("cat-spent-limit", "点数上限", editor.getCategoryString("spent_points_limit", "")))
				.append("<div class=\"button-row compact\">")
				.append(button("toggle-unlocked", "默认解锁: " + yesNo(unlockedByDefault), "", "cat-unlocked"))
				.append(button("toggle-exclusive", "根技能互斥: " + yesNo(exclusiveRoot), "", "cat-exclusive"))
				.append(button("toggle-erase", "死亡时清空: " + yesNo(eraseOnDeath), "", "cat-erase"))
				.append(button("experience", editor.hasExperienceConfig() ? "经验设置… (已启用)" : "配置经验… (未启用)", "", ""))
				.append(editor.isDraft() ? "" : button("delete-category", deleteArmed ? "再次确认删除分类" : "删除当前分类", "danger", "delete-category"))
				.append("</div><p class=\"hint\">纹理尺寸和起始点数使用非负整数；留空点数上限表示不限制。</p>");
		if (!editor.isDraft()) content.append("<p class=\"hint\">删除会从当前世界编辑器数据包配置中移除分类引用；相关文件会保留，便于恢复。</p>");
		content.append("</div></div>");
		setContent(page, content.toString());
	}

	private String button(String action, String label, String style, String id) {
		return "<button id=\"" + escapeHtml(id) + "\" type=\"button\" data-action=\"" + escapeHtml(action)
				+ "\" class=\"" + escapeHtml(style) + "\">" + escapeHtml(label) + "</button>";
	}

	@Override
	protected void handleAction(String action, Element target, Document page) {
		switch (action) {
			case "cycle-icon" -> {
				iconType = switch (iconType) { case "item" -> "effect"; case "effect" -> "texture"; default -> "item"; };
				setText(page, "cat-icon-type", "图标类型: " + iconType);
				var iconField = element(page, "cat-icon");
				if (iconField != null) iconField.setAttribute("placeholder",
						iconType.equals("texture") ? "namespace:textures/gui/category_icon.png" : "");
			}
			case "browse-icon" -> openIconBrowser(page);
			case "toggle-background" -> {
				customBackground = !customBackground;
				setText(page, "cat-background-type", "背景格式: " + (customBackground ? "自定义" : "原版平铺"));
			}
			case "cycle-position" -> {
				backgroundPosition = switch (backgroundPosition) {
					case "none" -> "tile"; case "tile" -> "fill"; case "fill" -> "fill_width";
					case "fill_width" -> "fill_height"; default -> "none";
				};
				setText(page, "cat-background-position", "背景定位: " + positionLabel(backgroundPosition));
			}
			case "toggle-unlocked" -> {
				unlockedByDefault = !unlockedByDefault;
				setText(page, "cat-unlocked", "默认解锁: " + yesNo(unlockedByDefault));
			}
			case "toggle-exclusive" -> {
				exclusiveRoot = !exclusiveRoot;
				setText(page, "cat-exclusive", "根技能互斥: " + yesNo(exclusiveRoot));
			}
			case "toggle-erase" -> {
				eraseOnDeath = !eraseOnDeath;
				setText(page, "cat-erase", "死亡时清空: " + yesNo(eraseOnDeath));
			}
			case "experience" -> openExperience(page);
			case "delete-category" -> deleteCategory(page);
			case "save" -> save(page);
			case "back" -> back();
			default -> { }
		}
	}

	private void deleteCategory(Document page) {
		if (!deleteArmed) {
			deleteArmed = true;
			setText(page, "delete-category", "再次确认删除分类");
			setError(page, "再次点击将从当前世界的编辑器数据包中移除该分类。");
			return;
		}
		if (!applyCategoryProperties(page)) return;
		if (returnScreen instanceof AuiSkillsEditorScreen editorScreen) {
			editorScreen.deleteCurrentCategoryWithPrompt();
		} else {
			canvas.requestBeforeLeaving(canvas::deleteCurrentCategory);
		}
	}

	private void save(Document page) {
		if (applyCategoryProperties(page)) back();
	}

	private void openExperience(Document page) {
		if (editor.hasExchangeConfig() && !editor.hasExperienceConfig()) {
			setError(page, "此分类已有 exchange.json；Pufferfish 的经验与兑换配置不能同时启用。");
			return;
		}
		if (applyCategoryProperties(page)) {
			showScreen(new AuiExperiencePropertiesScreen(editor, this));
		}
	}

	private void openIconBrowser(Document page) {
		if (applyCategoryProperties(page)) {
			showScreen(new AuiIconBrowserScreen(this, iconType, choice -> {
				iconType = choice.type();
				editor.setCategoryIcon(iconType, choice.value());
			}));
		}
	}

	private boolean applyCategoryProperties(Document page) {
		try {
			var points = Integer.parseInt(value(page, "cat-starting-points", "0").trim());
			var width = Integer.parseInt(value(page, "cat-bg-width", "16").trim());
			var height = Integer.parseInt(value(page, "cat-bg-height", "16").trim());
			var limit = value(page, "cat-spent-limit", "").trim();
			if (points < 0 || width <= 0 || height <= 0 || (!limit.isBlank() && Integer.parseInt(limit) < 0)) {
				throw new NumberFormatException("out of range");
			}
			editor.setCategoryProperties(value(page, "cat-title", ""), value(page, "cat-description", ""), iconType,
					value(page, "cat-icon", ""), customBackground, value(page, "cat-background", ""), backgroundPosition,
					width, height, points, unlockedByDefault, exclusiveRoot, limit, eraseOnDeath);
			canvas.setStatus("已更新分类设置");
			return true;
		} catch (NumberFormatException exception) {
			setError(page, "点数及纹理尺寸必须是有效整数；尺寸须大于 0。");
			return false;
		}
	}

	private static String yesNo(boolean value) { return value ? "是" : "否"; }
	private static String positionLabel(String value) {
		return switch (value) { case "tile" -> "平铺"; case "fill" -> "覆盖"; case "fill_width" -> "填充宽度";
			case "fill_height" -> "填充高度"; default -> "原始尺寸"; };
	}

	void refreshExperienceButton() {
		var page = getLinkedDocument();
		if (page != null) {
			populatePage(page);
		}
	}

	@Override protected void back() { returnTo(returnScreen); }
}
