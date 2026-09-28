package net.puffish.skillsenhanced.client;

import net.puffish.skillsenhanced.editor.EditorDocument;

/** Server operations exposed by the platform module to the shared editor UI. */
public interface CategoryActions {
	void requestCategories();

	void importCategory(EditorDocument currentDocument, String namespace, String categoryId);

	void createCategory(EditorDocument currentDocument, String namespace, String categoryId);
}
