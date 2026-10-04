package net.puffish.skillsenhanced.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

/**
 * Mutable editor document for one Pufferfish's Skills category.
 *
 * The document deliberately keeps the source files as Gson trees so fields
 * unknown to this editor version survive a load-edit-save round trip.
 */
public final class EditorDocument {
	private static final int MAX_HISTORY_STEPS = 80;
	private final Deque<String> undoHistory = new ArrayDeque<>();
	private final Deque<String> redoHistory = new ArrayDeque<>();
	private List<String> selectedSkillIds = List.of();
	private int undoableEditDepth;
	private String undoableEditStart;
	private final String namespace;
	private final String categoryId;
	private final JsonObject category;
	private final JsonObject definitions;
	private final JsonObject skills;
	private final JsonObject connections;
	private final JsonObject optionalFiles;
	private final boolean draft;
	private List<String> cachedSkillIds;
	private List<Connection> cachedConnections;

	public EditorDocument(
			String namespace,
			String categoryId,
			JsonObject category,
			JsonObject definitions,
			JsonObject skills,
			JsonObject connections,
			JsonObject optionalFiles
	) {
		this(namespace, categoryId, category, definitions, skills, connections, optionalFiles, false);
	}

	public EditorDocument(
			String namespace,
			String categoryId,
			JsonObject category,
			JsonObject definitions,
			JsonObject skills,
			JsonObject connections,
			JsonObject optionalFiles,
			boolean draft
	) {
		this.namespace = namespace;
		this.categoryId = categoryId;
		this.category = category;
		this.definitions = definitions;
		this.skills = skills;
		this.connections = connections;
		this.optionalFiles = optionalFiles;
		this.draft = draft;
	}

	public static EditorDocument create(String namespace, String categoryId, String title) {
		var category = new JsonObject();
		category.addProperty("title", title);
		var icon = new JsonObject();
		icon.addProperty("type", "item");
		var iconData = new JsonObject();
		iconData.addProperty("item", "minecraft:book");
		icon.add("data", iconData);
		category.add("icon", icon);
		category.addProperty("background", "minecraft:textures/gui/advancements/backgrounds/stone.png");
		category.addProperty("unlocked_by_default", true);

		var connections = new JsonObject();
		connections.add("normal", emptyConnectionGroup());
		connections.add("exclusive", emptyConnectionGroup());

		return new EditorDocument(
				namespace,
				categoryId,
				category,
				new JsonObject(),
				new JsonObject(),
				connections,
				new JsonObject()
		);
	}

	public static EditorDocument createDraft(String namespace, String categoryId) {
		var document = create(namespace, categoryId, "新建技能树草稿");
		return new EditorDocument(namespace, categoryId, document.category, document.definitions, document.skills,
			document.connections, document.optionalFiles, true);
	}

	private static JsonObject emptyConnectionGroup() {
		var group = new JsonObject();
		group.add("bidirectional", new JsonArray());
		group.add("unidirectional", new JsonArray());
		return group;
	}

	public static EditorDocument fromJson(String json) {
		var root = JsonParser.parseString(json).getAsJsonObject();
		return new EditorDocument(
				root.has("namespace") ? root.get("namespace").getAsString() : "puffish_skills_enhanced",
				root.get("category_id").getAsString(),
				root.getAsJsonObject("category"),
				root.getAsJsonObject("definitions"),
				root.getAsJsonObject("skills"),
				root.getAsJsonObject("connections"),
				root.has("optional") ? root.getAsJsonObject("optional") : new JsonObject(),
				root.has("draft") && root.get("draft").getAsBoolean()
		);
	}

	public String toJson() {
		var root = new JsonObject();
		root.addProperty("namespace", namespace);
		root.addProperty("category_id", categoryId);
		root.add("category", category);
		root.add("definitions", definitions);
		root.add("skills", skills);
		root.add("connections", connections);
		root.add("optional", optionalFiles);
		root.addProperty("draft", draft);
		return root.toString();
	}

	/** Selection is editor-only state and is included in undo history, never in saved skill data. */
	public List<String> getSelectedSkillIds() {
		return selectedSkillIds;
	}

	public void setSelectedSkillIds(List<String> skillIds) {
		var validIds = new ArrayList<String>();
		if (skillIds != null) {
			for (var skillId : skillIds) {
				if (skillId != null && skills.has(skillId) && !validIds.contains(skillId)) {
					validIds.add(skillId);
				}
			}
		}
		selectedSkillIds = List.copyOf(validIds);
	}

	private String historySnapshot() {
		var snapshot = JsonParser.parseString(toJson()).getAsJsonObject();
		var selection = new JsonArray();
		for (var skillId : selectedSkillIds) selection.add(skillId);
		snapshot.add("_editor_selected_skill_ids", selection);
		return snapshot.toString();
	}

	private void restoreHistorySnapshot(String json) {
		var snapshot = JsonParser.parseString(json).getAsJsonObject();
		var selection = new ArrayList<String>();
		var selectionElement = snapshot.get("_editor_selected_skill_ids");
		if (selectionElement != null && selectionElement.isJsonArray()) {
			for (var element : selectionElement.getAsJsonArray()) {
				if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
					selection.add(element.getAsString());
				}
			}
		}
		restoreEditableData(fromJson(json));
		setSelectedSkillIds(selection);
	}

	/** Starts a possibly nested document edit. The outer edit becomes one undo step. */
	public void beginUndoableEdit() {
		if (undoableEditDepth++ == 0) {
			undoableEditStart = historySnapshot();
		}
	}

	/** Completes a document edit, recording it only when editable data changed. */
	public void endUndoableEdit() {
		if (undoableEditDepth <= 0) {
			throw new IllegalStateException("No undoable edit is active");
		}
		if (--undoableEditDepth != 0) {
			return;
		}

		var before = undoableEditStart;
		undoableEditStart = null;
		var after = historySnapshot();
		if (!before.equals(after)) {
			pushHistory(undoHistory, before);
			redoHistory.clear();
		}
	}

	public boolean canUndo() {
		return !undoHistory.isEmpty() && undoableEditDepth == 0;
	}

	public boolean canRedo() {
		return !redoHistory.isEmpty() && undoableEditDepth == 0;
	}

	public boolean undo() {
		if (!canUndo()) {
			return false;
		}
		pushHistory(redoHistory, historySnapshot());
		restoreHistorySnapshot(undoHistory.removeLast());
		return true;
	}

	public boolean redo() {
		if (!canRedo()) {
			return false;
		}
		pushHistory(undoHistory, historySnapshot());
		restoreHistorySnapshot(redoHistory.removeLast());
		return true;
	}

	public void clearUndoHistory() {
		undoHistory.clear();
		redoHistory.clear();
		undoableEditStart = undoableEditDepth == 0 ? null : historySnapshot();
	}

	private static void pushHistory(Deque<String> history, String snapshot) {
		history.addLast(snapshot);
		while (history.size() > MAX_HISTORY_STEPS) {
			history.removeFirst();
		}
	}

	/** Restores editable data from a prior document snapshot while retaining this document's identity. */
	public void restoreEditableData(EditorDocument snapshot) {
		replaceContents(category, snapshot.category);
		replaceContents(definitions, snapshot.definitions);
		cachedSkillIds = null;
		cachedConnections = null;
		replaceContents(skills, snapshot.skills);
		replaceContents(connections, snapshot.connections);
		replaceContents(optionalFiles, snapshot.optionalFiles);
	}

	private static void replaceContents(JsonObject target, JsonObject source) {
		for (var key : List.copyOf(target.keySet())) {
			target.remove(key);
		}
		for (var entry : source.entrySet()) {
			target.add(entry.getKey(), entry.getValue().deepCopy());
		}
	}

	public boolean isDraft() {
		return draft;
	}

	public String getCategoryId() {
		return categoryId;
	}

	public String getNamespace() {
		return namespace;
	}

	public String getTitle() {
		return stringAt(category, "title", categoryId);
	}

	public JsonObject getCategory() {
		return category;
	}

	public JsonObject getDefinitions() {
		return definitions;
	}

	public JsonObject getSkills() {
		return skills;
	}

	public JsonObject getConnectionData() {
		return connections;
	}

	public JsonObject getOptionalFiles() {
		return optionalFiles;
	}

	public boolean hasExperienceConfig() {
		return optionalFiles.has("experience.json") && optionalFiles.get("experience.json").isJsonObject();
	}

	public boolean hasExchangeConfig() {
		return optionalFiles.has("exchange.json") && optionalFiles.get("exchange.json").isJsonObject();
	}

	/** Returns an editable copy of experience.json, initialized with a valid curve and no sources when absent. */
	public JsonObject getExperienceConfig() {
		if (hasExperienceConfig()) {
			return optionalFiles.getAsJsonObject("experience.json").deepCopy();
		}
		var result = new JsonObject();
		var perLevel = new JsonObject();
		perLevel.addProperty("type", "expression");
		var data = new JsonObject();
		data.addProperty("expression", "level + 10");
		perLevel.add("data", data);
		result.add("experience_per_level", perLevel);
		result.add("sources", new JsonArray());
		return result;
	}

	public void setExperienceConfig(JsonObject experience) {
		optionalFiles.add("experience.json", experience.deepCopy());
	}

	public List<String> getSkillIds() {
		return new ArrayList<>(getSkillIdsSnapshot());
	}

	/** Returns the immutable, sorted skill ID snapshot used by the editor render loop. */
	public List<String> getSkillIdsSnapshot() {
		var cached = cachedSkillIds;
		if (cached == null) {
			var ids = new ArrayList<>(skills.keySet());
			ids.sort(Comparator.naturalOrder());
			cached = List.copyOf(ids);
			cachedSkillIds = cached;
		}
		return cached;
	}

	/** Returns each reusable skill definition once, including definitions not placed on the canvas yet. */
	public List<String> getDefinitionIds() {
		var ids = new ArrayList<>(definitions.keySet());
		ids.sort(Comparator.naturalOrder());
		return ids;
	}

	public int getDefinitionUseCount(String definitionId) {
		var count = 0;
		for (var skillId : getSkillIdsSnapshot()) {
			if (getSkillDefinitionId(skillId).equals(definitionId)) {
				count++;
			}
		}
		return count;
	}

	/** Removes a reusable definition and every placed instance that refers to it. */
	public int removeDefinition(String definitionId) {
		if (!definitions.has(definitionId)) {
			throw new IllegalArgumentException("技能定义不存在：" + definitionId);
		}
		var instances = new ArrayList<String>();
		for (var entry : skills.entrySet()) {
			if (!entry.getValue().isJsonObject()) {
				continue;
			}
			var skill = entry.getValue().getAsJsonObject();
			if (definitionId.equals(stringAt(skill, "definition", entry.getKey()))) {
				instances.add(entry.getKey());
			}
		}
		for (var skillId : instances) {
			removeSkill(skillId);
		}
		definitions.remove(definitionId);
		return instances.size();
	}

	/** Renames one shared definition and updates every placed skill that refers to it. */
	public String renameDefinition(String oldId, String requestedId) {
		if (!definitions.has(oldId)) {
			throw new IllegalArgumentException("技能定义不存在：" + oldId);
		}
		if (requestedId == null || requestedId.isBlank()) {
			throw new IllegalArgumentException("技能定义 ID 不能为空");
		}
		if (oldId.equals(requestedId.trim())) {
			return oldId;
		}
		var newId = normalizeNewId(requestedId);
		if (!oldId.equals(newId) && definitions.has(newId)) {
			throw new IllegalArgumentException("技能定义 ID 已存在：" + newId);
		}
		if (oldId.equals(newId)) {
			return oldId;
		}
		var renamedDefinitions = new JsonObject();
		for (var entry : definitions.entrySet()) {
			renamedDefinitions.add(entry.getKey().equals(oldId) ? newId : entry.getKey(), entry.getValue());
		}
		definitions.entrySet().clear();
		for (var entry : renamedDefinitions.entrySet()) {
			definitions.add(entry.getKey(), entry.getValue());
		}
		for (var skillElement : skills.entrySet()) {
			if (skillElement.getValue().isJsonObject()) {
				var skill = skillElement.getValue().getAsJsonObject();
				if (oldId.equals(stringAt(skill, "definition", ""))) {
					skill.addProperty("definition", newId);
				}
			}
		}
		return newId;
	}

	public int getSkillX(String id) {
		return intAt(skills.getAsJsonObject(id), "x", 0);
	}

	public int getSkillY(String id) {
		return intAt(skills.getAsJsonObject(id), "y", 0);
	}

	public String getSkillDefinitionId(String id) {
		return stringAt(skills.getAsJsonObject(id), "definition", id);
	}

	/** Changes only the definition reference; instance coordinates and connections remain untouched. */
	public void setSkillDefinition(String skillId, String definitionId) {
		var skill = skills.getAsJsonObject(skillId);
		if (skill == null) {
			throw new IllegalArgumentException("技能实例不存在：" + skillId);
		}
		if (definitionId == null || !definitions.has(definitionId)) {
			throw new IllegalArgumentException("技能定义不存在：" + definitionId);
		}
		skill.addProperty("definition", definitionId);
	}

	public String getSkillTitle(String id) {
		var definition = definitions.getAsJsonObject(getSkillDefinitionId(id));
		return definition == null ? id : stringAt(definition, "title", id);
	}

	public boolean isRootSkill(String id) {
		var skill = skills.getAsJsonObject(id);
		return skill != null && skill.has("root") && skill.get("root").getAsBoolean();
	}

	public void moveSkill(String id, int x, int y) {
		var skill = skills.getAsJsonObject(id);
		if (skill == null) {
			return;
		}
		skill.addProperty("x", x);
		skill.addProperty("y", y);
	}

	/** Adds a reusable skill definition to the library without placing a canvas instance. */
	public String addDefinition(String requestedId, String title) {
		var id = normalizeNewId(requestedId);
		var suffix = 2;
		var baseId = id;
		while (definitions.has(id) || skills.has(id)) {
			id = baseId + "_" + suffix++;
		}

		var definition = new JsonObject();
		definition.addProperty("title", title);
		definition.addProperty("description", "");
		var icon = new JsonObject();
		icon.addProperty("type", "item");
		var iconData = new JsonObject();
		iconData.addProperty("item", "minecraft:book");
		icon.add("data", iconData);
		definition.add("icon", icon);
		definition.add("frame", advancementFrame("task"));
		definition.addProperty("cost", 1);
		definition.add("rewards", new JsonArray());
		definitions.add(id, definition);
		return id;
	}

	/** Restores a copied skill definition when its original was removed after copying. */
	public String addDefinitionFromSnapshot(String requestedId, JsonObject definitionSnapshot) {
		if (definitionSnapshot == null) {
			return null;
		}
		var id = normalizeNewId(requestedId);
		var suffix = 2;
		var baseId = id;
		while (definitions.has(id) || skills.has(id)) {
			id = baseId + "_" + suffix++;
		}
		definitions.add(id, definitionSnapshot.deepCopy());
		return id;
	}

	public String addSkill(String requestedId, String title, int x, int y) {
		var id = normalizeNewId(requestedId);
		var suffix = 2;
		var baseId = id;
		while (skills.has(id) || definitions.has(id)) {
			id = baseId + "_" + suffix++;
		}

		var definition = new JsonObject();
		definition.addProperty("title", title);
		definition.addProperty("description", "");
		var icon = new JsonObject();
		icon.addProperty("type", "item");
		var iconData = new JsonObject();
		iconData.addProperty("item", "minecraft:book");
		icon.add("data", iconData);
		definition.add("icon", icon);
		definition.add("frame", advancementFrame("task"));
		definition.addProperty("cost", 1);
		definition.add("rewards", new JsonArray());
		definitions.add(id, definition);

		var skill = new JsonObject();
		skill.addProperty("x", x);
		skill.addProperty("y", y);
		skill.addProperty("definition", id);
		cachedSkillIds = null;
		skills.add(id, skill);
		return id;
	}

	/** Places another instance of an existing definition with a fresh, unique skill ID. */
	public String addSkillInstance(String definitionId, int x, int y) {
		if (!definitions.has(definitionId)) {
			return null;
		}
		var id = uniqueSkillId(definitionId);
		var skill = new JsonObject();
		skill.addProperty("x", x);
		skill.addProperty("y", y);
		skill.addProperty("definition", definitionId);
		cachedSkillIds = null;
		skills.add(id, skill);
		return id;
	}

	/** Copies a placed skill instance while reusing its shared definition. */
	public String duplicateSkill(String sourceId, int x, int y) {
		var source = skills.getAsJsonObject(sourceId);
		if (source == null) {
			return null;
		}
		return duplicateSkillFromSnapshot(sourceId, source, x, y);
	}

	/** Duplicates a previously copied instance snapshot while reusing its current shared definition. */
	public String duplicateSkillFromSnapshot(String sourceId, JsonObject sourceSnapshot, int x, int y) {
		if (sourceSnapshot == null) {
			return null;
		}
		var definitionId = stringAt(sourceSnapshot, "definition", sourceId);
		if (!definitions.has(definitionId)) {
			return null;
		}
		var newId = uniqueSkillId(sourceId + "_copy");
		var copy = sourceSnapshot.deepCopy();
		copy.addProperty("x", x);
		copy.addProperty("y", y);
		copy.addProperty("definition", definitionId);
		cachedSkillIds = null;
		skills.add(newId, copy);
		return newId;
	}

	/** Renames a placed skill and rewrites every connection endpoint that references it. */
	public String renameSkill(String oldId, String requestedId) {
		if (!skills.has(oldId)) {
			throw new IllegalArgumentException("技能不存在：" + oldId);
		}
		if (requestedId == null || requestedId.isBlank()) {
			throw new IllegalArgumentException("技能 ID 不能为空");
		}
		if (oldId.equals(requestedId.trim())) {
			return oldId;
		}
		var newId = normalizeNewId(requestedId);
		if (!newId.equals(oldId) && skills.has(newId)) {
			throw new IllegalArgumentException("技能 ID 已存在：" + newId);
		}
		if (newId.equals(oldId)) {
			return oldId;
		}
		var renamedSkills = new JsonObject();
		for (var entry : skills.entrySet()) {
			renamedSkills.add(entry.getKey().equals(oldId) ? newId : entry.getKey(), entry.getValue());
		}
		cachedSkillIds = null;
		skills.entrySet().clear();
		for (var entry : renamedSkills.entrySet()) {
			skills.add(entry.getKey(), entry.getValue());
		}
		cachedConnections = null;
		rewriteConnectionReferences(oldId, newId);
		return newId;
	}

	private String uniqueSkillId(String requestedId) {
		var baseId = normalizeNewId(requestedId);
		var id = baseId;
		var suffix = 2;
		while (skills.has(id)) {
			id = baseId + "_" + suffix++;
		}
		return id;
	}

	private void rewriteConnectionReferences(String oldId, String newId) {
		for (var groupName : List.of("normal", "exclusive")) {
			var group = connections.getAsJsonObject(groupName);
			if (group == null) {
				continue;
			}
			for (var direction : List.of("bidirectional", "unidirectional")) {
				var pairs = group.getAsJsonArray(direction);
				if (pairs == null) {
					continue;
				}
				for (var pairElement : pairs) {
					if (!pairElement.isJsonArray()) {
						continue;
					}
					var pair = pairElement.getAsJsonArray();
					for (int i = 0; i < pair.size(); i++) {
						var endpoint = pair.get(i);
						if (endpoint.isJsonPrimitive() && endpoint.getAsJsonPrimitive().isString()
								&& endpoint.getAsString().equals(oldId)) {
							pair.set(i, new com.google.gson.JsonPrimitive(newId));
						}
					}
				}
			}
		}
	}

	public void removeSkill(String id) {
		var definitionId = getSkillDefinitionId(id);
		cachedSkillIds = null;
		cachedConnections = null;
		skills.remove(id);
		selectedSkillIds = selectedSkillIds.stream().filter(skillId -> !skillId.equals(id)).toList();
		var definitionStillUsed = skills.entrySet().stream().anyMatch(entry -> entry.getValue().isJsonObject()
				&& entry.getValue().getAsJsonObject().has("definition")
				&& entry.getValue().getAsJsonObject().get("definition").getAsString().equals(definitionId));
		if (!definitionStillUsed) {
			definitions.remove(definitionId);
		}
		for (var groupName : List.of("normal", "exclusive")) {
			var group = connections.getAsJsonObject(groupName);
			if (group == null) {
				continue;
			}
			for (var direction : List.of("bidirectional", "unidirectional")) {
				var array = group.getAsJsonArray(direction);
				if (array == null) {
					continue;
				}
				var retained = new JsonArray();
				for (var element : array) {
					if (!containsSkill(element, id)) {
						retained.add(element.deepCopy());
					}
				}
				group.add(direction, retained);
			}
		}
	}

	private boolean containsSkill(JsonElement element, String id) {
		if (!element.isJsonArray()) {
			return false;
		}
		for (var entry : element.getAsJsonArray()) {
			if (entry.isJsonPrimitive() && entry.getAsString().equals(id)) {
				return true;
			}
		}
		return false;
	}

	public void setRoot(String id, boolean root) {
		var skill = skills.getAsJsonObject(id);
		if (skill == null) {
			return;
		}
		if (root) {
			skill.addProperty("root", true);
		} else {
			skill.remove("root");
		}
	}

	public void setCategoryProperties(
			String title,
			String description,
			String iconType,
			String iconValue,
			boolean customBackground,
			String backgroundTexture,
			String backgroundPosition,
			int backgroundWidth,
			int backgroundHeight,
			int startingPoints,
			boolean unlockedByDefault,
			boolean exclusiveRoot,
			String spentPointsLimit,
			boolean eraseOnDeath
	) {
		setTextValue(category, "title", title);
		if (description.isBlank()) {
			category.remove("description");
		} else {
			setTextValue(category, "description", description);
		}
		category.add("icon", updateIcon(category.has("icon") && category.get("icon").isJsonObject()
				? category.getAsJsonObject("icon") : null, iconType, iconValue));
		if (!customBackground) {
			category.addProperty("background", backgroundTexture);
		} else {
			var background = category.has("background") && category.get("background").isJsonObject()
					? category.getAsJsonObject("background").deepCopy() : new JsonObject();
			background.addProperty("texture", backgroundTexture);
			background.addProperty("width", backgroundWidth);
			background.addProperty("height", backgroundHeight);
			if (backgroundPosition.equals("none")) {
				background.remove("position");
			} else {
				background.addProperty("position", backgroundPosition);
			}
			category.add("background", background);
		}
		category.addProperty("starting_points", startingPoints);
		category.addProperty("unlocked_by_default", unlockedByDefault);
		category.addProperty("exclusive_root", exclusiveRoot);
		if (spentPointsLimit.isBlank()) {
			category.remove("spent_points_limit");
		} else {
			category.addProperty("spent_points_limit", Integer.parseInt(spentPointsLimit));
		}
		category.addProperty("erase_on_death", eraseOnDeath);
	}

	public void setCategoryIcon(String iconType, String iconValue) {
		category.add("icon", updateIcon(category.has("icon") && category.get("icon").isJsonObject()
				? category.getAsJsonObject("icon") : null, iconType, iconValue));
	}

	public String getCategoryString(String field, String fallback) {
		if (!category.has(field)) {
			return fallback;
		}
		var value = category.get(field);
		return value.isJsonPrimitive() ? value.getAsString() : value.isJsonObject() || value.isJsonArray() ? value.toString() : fallback;
	}

	public boolean isCustomBackground() {
		return category.has("background") && category.get("background").isJsonObject();
	}

	public String getCategoryBackgroundTexture(String fallback) {
		var background = category.get("background");
		if (background != null && background.isJsonObject()) {
			return stringAt(background.getAsJsonObject(), "texture", fallback);
		}
		return background != null && background.isJsonPrimitive() ? background.getAsString() : fallback;
	}

	public String getCategoryBackgroundPosition() {
		var background = category.get("background");
		if (background == null || !background.isJsonObject()) {
			return "tile";
		}
		return stringAt(background.getAsJsonObject(), "position", "none");
	}

	public int getCategoryBackgroundWidth() {
		var background = category.get("background");
		return background != null && background.isJsonObject()
				? intAt(background.getAsJsonObject(), "width", 256) : 16;
	}

	public int getCategoryBackgroundHeight() {
		var background = category.get("background");
		return background != null && background.isJsonObject()
				? intAt(background.getAsJsonObject(), "height", 256) : 16;
	}

	public int getCategoryInt(String field, int fallback) {
		return intAt(category, field, fallback);
	}

	public boolean getCategoryBoolean(String field, boolean fallback) {
		try {
			return category.has(field) ? category.get(field).getAsBoolean() : fallback;
		} catch (RuntimeException ignored) {
			return fallback;
		}
	}

	public String getCategoryIconType() {
		if (!category.has("icon") || !category.get("icon").isJsonObject()) {
			return "item";
		}
		return stringAt(category.getAsJsonObject("icon"), "type", "item");
	}

	public String getCategoryIconValue() {
		if (!category.has("icon") || !category.get("icon").isJsonObject()) {
			return "minecraft:book";
		}
		var icon = category.getAsJsonObject("icon");
		var data = icon.has("data") && icon.get("data").isJsonObject() ? icon.getAsJsonObject("data") : new JsonObject();
		var type = stringAt(icon, "type", "item");
		var key = type.equals("effect") ? "effect" : type.equals("texture") ? "texture" : "item";
		return stringAt(data, key, "minecraft:book");
	}

	public boolean hasCategoryInt(String field) {
		return category.has(field) && category.get(field).isJsonPrimitive();
	}

	public void setDefinitionProperties(
			String skillId,
			String title,
			String description,
			String iconType,
			String iconValue,
			JsonObject frame,
			float size,
			int cost,
			int requiredSkills,
			int requiredPoints,
			int requiredSpentPoints,
			int requiredExclusions
	) {
		setDefinitionPropertiesById(getSkillDefinitionId(skillId), title, description, iconType, iconValue, frame,
				size, cost, requiredSkills, requiredPoints, requiredSpentPoints, requiredExclusions);
	}

	public void setDefinitionPropertiesById(
			String definitionId,
			String title,
			String description,
			String iconType,
			String iconValue,
			JsonObject frame,
			float size,
			int cost,
			int requiredSkills,
			int requiredPoints,
			int requiredSpentPoints,
			int requiredExclusions
	) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null) {
			return;
		}
		setTextValue(definition, "title", title);
		if (description.isBlank()) {
			definition.remove("description");
		} else {
			setTextValue(definition, "description", description);
		}
		definition.add("icon", updateIcon(definition.has("icon") && definition.get("icon").isJsonObject()
				? definition.getAsJsonObject("icon") : null, iconType, iconValue));
		definition.add("frame", frame.deepCopy());
		if (Math.abs(size - 1f) < 0.0001f) {
			definition.remove("size");
		} else {
			definition.addProperty("size", size);
		}
		definition.addProperty("cost", cost);
		definition.addProperty("required_skills", requiredSkills);
		definition.addProperty("required_points", requiredPoints);
		setOptionalInt(definition, "required_spent_points", requiredSpentPoints);
		setOptionalInt(definition, "required_exclusions", requiredExclusions);
	}

	public void setDefinitionIconById(String definitionId, String iconType, String iconValue) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null) {
			return;
		}
		var icon = definition.has("icon") && definition.get("icon").isJsonObject()
				? definition.getAsJsonObject("icon") : null;
		definition.add("icon", updateIcon(icon, iconType, iconValue));
	}

	private static void setOptionalInt(JsonObject object, String field, int value) {
		if (value == 0) {
			object.remove(field);
		} else {
			object.addProperty(field, value);
		}
	}

	private static void setTextValue(JsonObject object, String field, String value) {
		var trimmed = value.trim();
		if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
			try {
				var parsed = JsonParser.parseString(trimmed);
				if (parsed.isJsonObject() || parsed.isJsonArray()) {
					object.add(field, parsed);
					return;
				}
			} catch (RuntimeException ignored) {
				// Incomplete JSON is temporarily treated as literal text.
			}
		}
		object.addProperty(field, value);
	}

	private static JsonObject updateIcon(JsonObject oldIcon, String iconType, String iconValue) {
		var icon = oldIcon == null ? new JsonObject() : oldIcon.deepCopy();
		icon.addProperty("type", iconType);
		var data = icon.has("data") && icon.get("data").isJsonObject() ? icon.getAsJsonObject("data") : new JsonObject();
		data.remove("item");
		data.remove("effect");
		data.remove("texture");
		var key = iconType.equals("effect") ? "effect" : iconType.equals("texture") ? "texture" : "item";
		data.addProperty(key, iconValue);
		icon.add("data", data);
		return icon;
	}

	public String getDefinitionString(String skillId, String field, String fallback) {
		return getDefinitionStringById(getSkillDefinitionId(skillId), field, fallback);
	}

	public String getDefinitionStringById(String definitionId, String field, String fallback) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null || !definition.has(field)) {
			return fallback;
		}
		var value = definition.get(field);
		return value.isJsonPrimitive() ? value.getAsString() : value.isJsonObject() || value.isJsonArray() ? value.toString() : fallback;
	}

	public int getDefinitionInt(String skillId, String field, int fallback) {
		return getDefinitionIntById(getSkillDefinitionId(skillId), field, fallback);
	}

	public int getDefinitionIntById(String definitionId, String field, int fallback) {
		var definition = definitions.getAsJsonObject(definitionId);
		return intAt(definition, field, fallback);
	}

	public float getDefinitionFloat(String skillId, String field, float fallback) {
		return getDefinitionFloatById(getSkillDefinitionId(skillId), field, fallback);
	}

	public float getDefinitionFloatById(String definitionId, String field, float fallback) {
		var definition = definitions.getAsJsonObject(definitionId);
		try {
			return definition != null && definition.has(field) ? definition.get(field).getAsFloat() : fallback;
		} catch (RuntimeException ignored) {
			return fallback;
		}
	}

	public JsonObject getFrame(String skillId) {
		return getFrameByDefinitionId(getSkillDefinitionId(skillId));
	}

	public JsonObject getFrameByDefinitionId(String definitionId) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null || !definition.has("frame")) {
			return advancementFrame("task");
		}
		var frame = definition.get("frame");
		if (frame.isJsonObject()) {
			return frame.getAsJsonObject().deepCopy();
		}
		if (frame.isJsonPrimitive()) {
			return advancementFrame(frame.getAsString());
		}
		return advancementFrame("task");
	}

	public void setFrame(String skillId, JsonObject frame) {
		setFrameByDefinitionId(getSkillDefinitionId(skillId), frame);
	}

	public void setFrameByDefinitionId(String definitionId, JsonObject frame) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition != null) {
			definition.add("frame", frame.deepCopy());
		}
	}

	public static JsonObject advancementFrame(String frameName) {
		var frame = new JsonObject();
		frame.addProperty("type", "advancement");
		var data = new JsonObject();
		data.addProperty("frame", frameName);
		frame.add("data", data);
		return frame;
	}

	public List<JsonObject> getRewards(String skillId) {
		return getRewardsByDefinitionId(getSkillDefinitionId(skillId));
	}

	public List<JsonObject> getRewardsByDefinitionId(String definitionId) {
		var result = new ArrayList<JsonObject>();
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null || !definition.has("rewards") || !definition.get("rewards").isJsonArray()) {
			return result;
		}
		for (var element : definition.getAsJsonArray("rewards")) {
			result.add(element.isJsonObject() ? element.getAsJsonObject().deepCopy() : new JsonObject());
		}
		return result;
	}

	public void setReward(String skillId, int index, JsonObject reward) {
		setRewardByDefinitionId(getSkillDefinitionId(skillId), index, reward);
	}

	public void setRewardByDefinitionId(String definitionId, int index, JsonObject reward) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null) {
			return;
		}
		var rewards = definition.has("rewards") && definition.get("rewards").isJsonArray()
				? definition.getAsJsonArray("rewards") : new JsonArray();
			if (index < 0 || index >= rewards.size()) {
				return;
			}
		rewards.set(index, reward.deepCopy());
		definition.add("rewards", rewards);
	}

	public void addReward(String skillId, JsonObject reward) {
		addRewardByDefinitionId(getSkillDefinitionId(skillId), reward);
	}

	public void addRewardByDefinitionId(String definitionId, JsonObject reward) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null) {
			return;
		}
		var rewards = definition.has("rewards") && definition.get("rewards").isJsonArray()
				? definition.getAsJsonArray("rewards") : new JsonArray();
		rewards.add(reward.deepCopy());
		definition.add("rewards", rewards);
	}

	public void removeReward(String skillId, int index) {
		removeRewardByDefinitionId(getSkillDefinitionId(skillId), index);
	}

	public void removeRewardByDefinitionId(String definitionId, int index) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null || !definition.has("rewards") || !definition.get("rewards").isJsonArray()) {
			return;
		}
		var rewards = definition.getAsJsonArray("rewards");
		if (index >= 0 && index < rewards.size()) {
			rewards.remove(index);
		}
	}

	public void moveReward(String skillId, int from, int to) {
		moveRewardByDefinitionId(getSkillDefinitionId(skillId), from, to);
	}

	public void moveRewardByDefinitionId(String definitionId, int from, int to) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null || !definition.has("rewards") || !definition.get("rewards").isJsonArray()) {
			return;
		}
		var rewards = definition.getAsJsonArray("rewards");
		if (from < 0 || from >= rewards.size() || to < 0 || to >= rewards.size() || from == to) {
			return;
		}
		var orderedElements = new ArrayList<JsonElement>();
		for (var element : rewards) {
			orderedElements.add(element.deepCopy());
		}
		var moved = orderedElements.remove(from);
		orderedElements.add(to, moved);
		var reordered = new JsonArray();
		orderedElements.forEach(reordered::add);
		definition.add("rewards", reordered);
	}

	public String getIconType(String skillId) {
		return getIconTypeByDefinitionId(getSkillDefinitionId(skillId));
	}

	public String getIconTypeByDefinitionId(String definitionId) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null || !definition.has("icon") || !definition.get("icon").isJsonObject()) {
			return "item";
		}
		return stringAt(definition.getAsJsonObject("icon"), "type", "item");
	}

	public String getIconValue(String skillId) {
		return getIconValueByDefinitionId(getSkillDefinitionId(skillId));
	}

	public String getIconValueByDefinitionId(String definitionId) {
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null || !definition.has("icon") || !definition.get("icon").isJsonObject()) {
			return "minecraft:book";
		}
		var icon = definition.getAsJsonObject("icon");
		var data = icon.has("data") && icon.get("data").isJsonObject() ? icon.getAsJsonObject("data") : new JsonObject();
		var type = stringAt(icon, "type", "item");
		var key = type.equals("effect") ? "effect" : type.equals("texture") ? "texture" : "item";
		return stringAt(data, key, "minecraft:book");
	}

	public String getRewardCommand(String skillId, String key) {
		var definition = definitions.getAsJsonObject(getSkillDefinitionId(skillId));
		if (definition == null || !definition.has("rewards")) {
			return "";
		}
		var rewards = definition.getAsJsonArray("rewards");
		for (var element : rewards) {
			if (!element.isJsonObject()) {
				continue;
			}
			var reward = element.getAsJsonObject();
			if (reward.has("type") && reward.get("type").getAsString().equals("puffish_skills:command") && reward.has("data")) {
				return stringAt(reward.getAsJsonObject("data"), key, "");
			}
		}
		return "";
	}

	public void addConnection(String a, String b, boolean exclusive, boolean bidirectional) {
		if (a.equals(b) || !skills.has(a) || !skills.has(b)) {
			return;
		}
		var groupName = exclusive ? "exclusive" : "normal";
		var group = connections.has(groupName) ? connections.getAsJsonObject(groupName) : emptyConnectionGroup();
		connections.add(groupName, group);
		var direction = bidirectional ? "bidirectional" : "unidirectional";
		var array = group.has(direction) ? group.getAsJsonArray(direction) : new JsonArray();
		group.add(direction, array);
		if (hasConnection(group, direction, a, b)) {
			return;
		}
		var pair = new JsonArray();
		pair.add(a);
		pair.add(b);
		cachedConnections = null;
		array.add(pair);
	}

	public boolean removeConnectionAt(int mouseWorldX, int mouseWorldY, int tolerance) {
		for (var groupName : List.of("normal", "exclusive")) {
			var group = connections.getAsJsonObject(groupName);
			if (group == null) {
				continue;
			}
			for (var direction : List.of("bidirectional", "unidirectional")) {
				var array = group.getAsJsonArray(direction);
				if (array == null) {
					continue;
				}
				for (int i = 0; i < array.size(); i++) {
					var pair = array.get(i).getAsJsonArray();
					if (pair.size() != 2) {
						continue;
					}
					var a = pair.get(0).getAsString();
					var b = pair.get(1).getAsString();
					if (!skills.has(a) || !skills.has(b)) {
						continue;
					}
					if (distanceToSegment(mouseWorldX, mouseWorldY, getSkillX(a), getSkillY(a), getSkillX(b), getSkillY(b)) <= tolerance) {
						cachedConnections = null;
						array.remove(i);
						return true;
					}
				}
			}
		}
		return false;
	}

	public List<Connection> getConnections() {
		return new ArrayList<>(getConnectionsSnapshot());
	}

	/** Returns the immutable connection snapshot used by the editor render loop. */
	public List<Connection> getConnectionsSnapshot() {
		var cached = cachedConnections;
		if (cached == null) {
			var result = new ArrayList<Connection>();
			for (var groupName : List.of("normal", "exclusive")) {
				var group = connections.getAsJsonObject(groupName);
				if (group == null) {
					continue;
				}
				for (var direction : List.of("bidirectional", "unidirectional")) {
					var array = group.getAsJsonArray(direction);
					if (array == null) {
						continue;
					}
					for (var element : array) {
						if (element.isJsonArray() && element.getAsJsonArray().size() == 2) {
							result.add(new Connection(
									element.getAsJsonArray().get(0).getAsString(),
									element.getAsJsonArray().get(1).getAsString(),
									groupName.equals("exclusive"),
									direction.equals("bidirectional")
							));
						}
					}
				}
			}
			cached = List.copyOf(result);
			cachedConnections = cached;
		}
		return cached;
	}

	private boolean hasConnection(JsonObject group, String direction, String a, String b) {
		var array = group.getAsJsonArray(direction);
		if (array == null) {
			return false;
		}
		for (var element : array) {
			if (element.isJsonArray() && element.getAsJsonArray().size() == 2) {
				var pair = element.getAsJsonArray();
				var forward = pair.get(0).getAsString().equals(a) && pair.get(1).getAsString().equals(b);
				var reverse = pair.get(0).getAsString().equals(b) && pair.get(1).getAsString().equals(a);
				if (forward || (direction.equals("bidirectional") && reverse)) {
					return true;
				}
			}
		}
		return false;
	}

	public List<String> validate() {
		var problems = new ArrayList<String>();
		if (!category.has("title") || !(category.get("title").isJsonPrimitive()
				|| category.get("title").isJsonObject() || category.get("title").isJsonArray())) {
			problems.add("分类缺少标题");
		}
		if (!category.has("icon") || !category.get("icon").isJsonObject()) {
			problems.add("分类缺少图标配置");
		}
		if (!category.has("background") || !(category.get("background").isJsonPrimitive() || category.get("background").isJsonObject())) {
			problems.add("分类缺少背景配置");
		} else if (category.get("background").isJsonPrimitive() && !category.getAsJsonPrimitive("background").isString()) {
			problems.add("原版平铺背景必须是纹理 ID 字符串");
		} else if (category.get("background").isJsonObject()) {
			var background = category.getAsJsonObject("background");
			if (!hasText(background, "texture") || !isInteger(background, "width") || !isInteger(background, "height")
					|| intAt(background, "width", 0) <= 0 || intAt(background, "height", 0) <= 0) {
				problems.add("自定义背景需要有效的纹理 ID、宽度和高度");
			}
			if (background.has("position") && !List.of("tile", "fill", "fill_width", "fill_height").contains(stringAt(background, "position", ""))) {
				problems.add("自定义背景定位方式无效");
			}
		}
		for (var entry : definitions.entrySet()) {
			if (!entry.getValue().isJsonObject()) {
				problems.add("技能定义 " + entry.getKey() + " 不是对象");
				continue;
			}
			var definition = entry.getValue().getAsJsonObject();
			if (definition.has("size") && !isNumeric(definition, "size")) {
				problems.add("技能定义 " + entry.getKey() + " 的 size 必须是有限数值");
			}
			if (definition.has("frame")) {
				var frame = definition.get("frame");
				if (frame.isJsonPrimitive()) {
					if (!List.of("task", "goal", "challenge").contains(frame.getAsString())) {
						problems.add("技能定义 " + entry.getKey() + " 的 advancement 边框类型无效");
					}
				} else if (frame.isJsonObject()) {
					var frameObject = frame.getAsJsonObject();
					var type = stringAt(frameObject, "type", "");
					var data = frameObject.has("data") && frameObject.get("data").isJsonObject()
							? frameObject.getAsJsonObject("data") : new JsonObject();
					if (type.equals("advancement") && !List.of("task", "goal", "challenge").contains(stringAt(data, "frame", ""))) {
						problems.add("技能定义 " + entry.getKey() + " 的 advancement 边框类型无效");
					} else if (type.equals("texture") && (!hasText(data, "available") || !hasText(data, "unlocked"))) {
						problems.add("技能定义 " + entry.getKey() + " 的自定义边框缺少 available 或 unlocked 纹理");
					} else if (!type.equals("advancement") && !type.equals("texture")) {
						problems.add("技能定义 " + entry.getKey() + " 的边框类型无效");
					}
				} else {
					problems.add("技能定义 " + entry.getKey() + " 的边框配置格式无效");
				}
			}
			if (definition.has("rewards") && definition.get("rewards").isJsonArray()) {
				var rewardIndex = 0;
				for (var rewardElement : definition.getAsJsonArray("rewards")) {
					rewardIndex++;
					if (!rewardElement.isJsonObject()) {
						problems.add("技能定义 " + entry.getKey() + " 的第 " + rewardIndex + " 个奖励不是对象");
						continue;
					}
					var reward = rewardElement.getAsJsonObject();
					if (reward.has("required") && (!reward.get("required").isJsonPrimitive()
							|| !reward.getAsJsonPrimitive("required").isBoolean())) {
						problems.add("技能定义 " + entry.getKey() + " 的第 " + rewardIndex + " 个奖励 required 必须为布尔值");
					}
					var type = stringAt(reward, "type", "");
					if (type.isBlank()) {
						problems.add("技能定义 " + entry.getKey() + " 的第 " + rewardIndex + " 个奖励缺少 type");
						continue;
					}
					var data = reward.has("data") && reward.get("data").isJsonObject() ? reward.getAsJsonObject("data") : new JsonObject();
					var valid = switch (type) {
						case "puffish_skills:attribute" -> hasText(data, "attribute") && isNumeric(data, "value")
								&& List.of("addition", "multiply_base", "multiply_total").contains(stringAt(data, "operation", ""));
						case "puffish_skills:command" -> hasText(data, "command") || hasText(data, "unlock_command") || hasText(data, "lock_command");
						case "puffish_skills:points" -> hasText(data, "category") && isInteger(data, "points");
						case "puffish_skills:scoreboard" -> hasText(data, "objective");
						case "puffish_skills:tag" -> hasText(data, "tag");
						default -> true;
					};
					if (!valid) {
						problems.add("技能定义 " + entry.getKey() + " 的第 " + rewardIndex + " 个奖励数据不完整");
					}
				}
			} else if (definition.has("rewards")) {
				problems.add("技能定义 " + entry.getKey() + " 的 rewards 必须是数组");
			}
		}
		for (var entry : skills.entrySet()) {
			if (!entry.getValue().isJsonObject()) {
				problems.add("技能 " + entry.getKey() + " 不是对象");
				continue;
			}
			var skill = entry.getValue().getAsJsonObject();
			if (!skill.has("x") || !skill.has("y") || !skill.has("definition")) {
				problems.add("技能 " + entry.getKey() + " 缺少位置或定义");
			}
			if (skill.has("definition") && !definitions.has(skill.get("definition").getAsString())) {
				problems.add("技能 " + entry.getKey() + " 引用了不存在的定义");
			}
		}
		for (var connection : getConnectionsSnapshot()) {
			if (!skills.has(connection.a()) || !skills.has(connection.b())) {
				problems.add("连线引用了不存在的技能：" + connection.a() + " → " + connection.b());
			}
		}
		return problems;
	}

	private String normalizeNewId(String requestedId) {
		var id = requestedId.toLowerCase().replaceAll("[^a-z0-9_-]", "_");
		if (id.isBlank()) {
			id = "skill";
		}
		if (Character.isDigit(id.charAt(0))) {
			id = "skill_" + id;
		}
		return id;
	}

	private static String stringAt(JsonObject object, String key, String fallback) {
		return object != null && object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : fallback;
	}

	private static int intAt(JsonObject object, String key, int fallback) {
		try {
			return object != null && object.has(key) ? object.get(key).getAsInt() : fallback;
		} catch (RuntimeException ignored) {
			return fallback;
		}
	}

	private static boolean hasText(JsonObject object, String key) {
		return object.has(key) && object.get(key).isJsonPrimitive() && !object.get(key).getAsString().isBlank();
	}

	private static boolean isNumeric(JsonObject object, String key) {
		try {
			return object.has(key) && Float.isFinite(object.get(key).getAsFloat());
		} catch (RuntimeException ignored) {
			return false;
		}
	}

	private static boolean isInteger(JsonObject object, String key) {
		try {
			return object.has(key) && object.get(key).getAsInt() == object.get(key).getAsDouble();
		} catch (RuntimeException ignored) {
			return false;
		}
	}

	private static double distanceToSegment(double px, double py, double x1, double y1, double x2, double y2) {
		var dx = x2 - x1;
		var dy = y2 - y1;
		if (dx == 0 && dy == 0) {
			return Math.hypot(px - x1, py - y1);
		}
		var t = Math.max(0, Math.min(1, ((px - x1) * dx + (py - y1) * dy) / (dx * dx + dy * dy)));
		return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
	}

	public record Connection(String a, String b, boolean exclusive, boolean bidirectional) { }
}
