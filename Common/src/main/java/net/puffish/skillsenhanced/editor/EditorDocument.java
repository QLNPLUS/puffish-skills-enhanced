package net.puffish.skillsenhanced.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Mutable editor document for one Pufferfish's Skills category.
 *
 * The document deliberately keeps the source files as Gson trees so fields
 * unknown to this editor version survive a load-edit-save round trip.
 */
public final class EditorDocument {
	private final String namespace;
	private final String categoryId;
	private final JsonObject category;
	private final JsonObject definitions;
	private final JsonObject skills;
	private final JsonObject connections;
	private final JsonObject optionalFiles;

	public EditorDocument(
			String namespace,
			String categoryId,
			JsonObject category,
			JsonObject definitions,
			JsonObject skills,
			JsonObject connections,
			JsonObject optionalFiles
	) {
		this.namespace = namespace;
		this.categoryId = categoryId;
		this.category = category;
		this.definitions = definitions;
		this.skills = skills;
		this.connections = connections;
		this.optionalFiles = optionalFiles;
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
				root.has("optional") ? root.getAsJsonObject("optional") : new JsonObject()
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
		return root.toString();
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

	public List<String> getSkillIds() {
		var ids = new ArrayList<>(skills.keySet());
		ids.sort(Comparator.naturalOrder());
		return ids;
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
		definition.addProperty("frame", "task");
		definition.addProperty("cost", 1);
		definition.add("rewards", new JsonArray());
		definitions.add(id, definition);

		var skill = new JsonObject();
		skill.addProperty("x", x);
		skill.addProperty("y", y);
		skill.addProperty("definition", id);
		skills.add(id, skill);
		return id;
	}

	public void duplicateSkill(String sourceId, int x, int y) {
		if (!skills.has(sourceId)) {
			return;
		}
		var source = skills.getAsJsonObject(sourceId);
		var definitionId = getSkillDefinitionId(sourceId);
		var newId = addSkill(sourceId + "_copy", getSkillTitle(sourceId), x, y);
		var oldDefinition = definitions.getAsJsonObject(definitionId);
		if (oldDefinition != null) {
			definitions.add(newId, oldDefinition.deepCopy());
		}
		skills.getAsJsonObject(newId).addProperty("definition", newId);
		if (source.has("root") && source.get("root").getAsBoolean()) {
			skills.getAsJsonObject(newId).addProperty("root", true);
		}
	}

	public void removeSkill(String id) {
		var definitionId = getSkillDefinitionId(id);
		skills.remove(id);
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
			String background,
			int startingPoints,
			boolean unlockedByDefault,
			boolean exclusiveRoot,
			String spentPointsLimit,
			boolean eraseOnDeath
	) {
		category.addProperty("title", title);
		if (description.isBlank()) {
			category.remove("description");
		} else {
			category.addProperty("description", description);
		}
		var icon = new JsonObject();
		icon.addProperty("type", iconType);
		var data = new JsonObject();
		data.addProperty(iconType.equals("effect") ? "effect" : iconType.equals("texture") ? "texture" : "item", iconValue);
		icon.add("data", data);
		category.add("icon", icon);
		category.addProperty("background", background);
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

	public String getCategoryString(String field, String fallback) {
		return stringAt(category, field, fallback);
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
		var data = icon.getAsJsonObject("data");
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
			String frame,
			int cost,
			int requiredSkills,
			int requiredPoints,
			String unlockCommand,
			String lockCommand
	) {
		var definitionId = getSkillDefinitionId(skillId);
		var definition = definitions.getAsJsonObject(definitionId);
		if (definition == null) {
			return;
		}
		definition.addProperty("title", title);
		definition.addProperty("description", description);
		var icon = new JsonObject();
		icon.addProperty("type", iconType);
		var data = new JsonObject();
		data.addProperty(iconType.equals("effect") ? "effect" : iconType.equals("texture") ? "texture" : "item", iconValue);
		icon.add("data", data);
		definition.add("icon", icon);
		definition.addProperty("frame", frame);
		definition.addProperty("cost", cost);
		definition.addProperty("required_skills", requiredSkills);
		definition.addProperty("required_points", requiredPoints);
		var oldRewards = definition.has("rewards") && definition.get("rewards").isJsonArray()
				? definition.getAsJsonArray("rewards") : new JsonArray();
		var rewards = new JsonArray();
		var hasCommands = !unlockCommand.isBlank() || !lockCommand.isBlank();
		var updatedCommandReward = false;
		for (var oldRewardElement : oldRewards) {
			if (!oldRewardElement.isJsonObject()) {
				rewards.add(oldRewardElement.deepCopy());
				continue;
			}
			var oldReward = oldRewardElement.getAsJsonObject();
			var isCommandReward = oldReward.has("type") && oldReward.get("type").isJsonPrimitive()
					&& oldReward.get("type").getAsString().equals("puffish_skills:command");
			if (!isCommandReward) {
				rewards.add(oldReward.deepCopy());
			} else if (hasCommands) {
				var reward = oldReward.deepCopy();
				var rewardData = reward.has("data") && reward.get("data").isJsonObject()
						? reward.getAsJsonObject("data") : new JsonObject();
				if (unlockCommand.isBlank()) {
					rewardData.remove("unlock_command");
				} else {
					rewardData.addProperty("unlock_command", unlockCommand);
				}
				if (lockCommand.isBlank()) {
					rewardData.remove("lock_command");
				} else {
					rewardData.addProperty("lock_command", lockCommand);
				}
				reward.add("data", rewardData);
				rewards.add(reward);
				updatedCommandReward = true;
			}
		}
		if (hasCommands && !updatedCommandReward) {
			var reward = new JsonObject();
			reward.addProperty("type", "puffish_skills:command");
			var rewardData = new JsonObject();
			if (!unlockCommand.isBlank()) {
				rewardData.addProperty("unlock_command", unlockCommand);
			}
			if (!lockCommand.isBlank()) {
				rewardData.addProperty("lock_command", lockCommand);
			}
			reward.add("data", rewardData);
			rewards.add(reward);
		}
		definition.add("rewards", rewards);
	}

	public String getDefinitionString(String skillId, String field, String fallback) {
		var definition = definitions.getAsJsonObject(getSkillDefinitionId(skillId));
		return stringAt(definition, field, fallback);
	}

	public int getDefinitionInt(String skillId, String field, int fallback) {
		var definition = definitions.getAsJsonObject(getSkillDefinitionId(skillId));
		return intAt(definition, field, fallback);
	}

	public String getIconType(String skillId) {
		var definition = definitions.getAsJsonObject(getSkillDefinitionId(skillId));
		if (definition == null || !definition.has("icon")) {
			return "item";
		}
		return stringAt(definition.getAsJsonObject("icon"), "type", "item");
	}

	public String getIconValue(String skillId) {
		var definition = definitions.getAsJsonObject(getSkillDefinitionId(skillId));
		if (definition == null || !definition.has("icon")) {
			return "minecraft:book";
		}
		var icon = definition.getAsJsonObject("icon");
		var data = icon.getAsJsonObject("data");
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
						array.remove(i);
						return true;
					}
				}
			}
		}
		return false;
	}

	public List<Connection> getConnections() {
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
		return result;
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
		if (!category.has("title") || !category.get("title").isJsonPrimitive()) {
			problems.add("分类缺少标题");
		}
		if (!category.has("icon") || !category.get("icon").isJsonObject()) {
			problems.add("分类缺少图标配置");
		}
		if (!category.has("background") || !category.get("background").isJsonPrimitive()) {
			problems.add("分类缺少背景配置");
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
		for (var connection : getConnections()) {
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
