package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.screen.Screen;
import net.puffish.skillsenhanced.editor.EditorDocument;

/** Reflection entry points keep ApricityUI types out of the optional Common module. */
public final class AuiEditorScreenFactory {
	private AuiEditorScreenFactory() { }

	public static Screen category(EditorDocument document, SkillsEditorScreen canvas, Screen returnScreen) {
		return new AuiCategoryPropertiesScreen(document, canvas, returnScreen);
	}

	public static Screen definition(EditorDocument document, String definitionId, SkillsEditorScreen canvas, Screen returnScreen) {
		return new AuiSkillPropertiesScreen(document, definitionId, canvas, returnScreen, false);
	}

	public static Screen skill(EditorDocument document, String skillId, SkillsEditorScreen canvas, Screen returnScreen) {
		return new AuiSkillPropertiesScreen(document, skillId, canvas, returnScreen, true);
	}
}
