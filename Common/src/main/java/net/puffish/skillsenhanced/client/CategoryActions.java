package net.puffish.skillsenhanced.client;

/** Server operations exposed by the platform module to the shared editor UI. */
public interface CategoryActions {
	void requestCategories();

	void importCategory(String namespace, String categoryId);

	void createCategory(String namespace, String categoryId);

	void deleteCategory(String namespace, String categoryId);
}
