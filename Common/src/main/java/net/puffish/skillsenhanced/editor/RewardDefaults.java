package net.puffish.skillsenhanced.editor;

import com.google.gson.JsonObject;

/** Creates editable, immediately valid examples for Pufferfish's built-in reward types. */
public final class RewardDefaults {
	private RewardDefaults() {
	}

	public static JsonObject create(String type, String namespace, String categoryId) {
		var reward = new JsonObject();
		reward.addProperty("type", type);
		reward.add("data", defaultData(type, namespace, categoryId));
		return reward;
	}

	/** Changes the type while retaining reward-level extension fields such as required. */
	public static JsonObject withType(JsonObject reward, String type, String namespace, String categoryId) {
		var result = reward == null ? new JsonObject() : reward.deepCopy();
		result.addProperty("type", type);
		result.add("data", defaultData(type, namespace, categoryId));
		return result;
	}

	private static JsonObject defaultData(String type, String namespace, String categoryId) {
		var data = new JsonObject();
		switch (type) {
			case "puffish_skills:attribute" -> {
				data.addProperty("attribute", "minecraft:generic.movement_speed");
				data.addProperty("value", 0.01);
				data.addProperty("operation", "addition");
			}
			case "puffish_skills:command" -> data.addProperty("command", "give @s minecraft:diamond");
			case "puffish_skills:points" -> {
				data.addProperty("category", namespace + ":" + categoryId);
				data.addProperty("points", 1);
			}
			case "puffish_skills:scoreboard" -> data.addProperty("objective", "skills_reward");
			case "puffish_skills:tag" -> data.addProperty("tag", "skill_reward");
			default -> { }
		}
		return data;
	}
}
