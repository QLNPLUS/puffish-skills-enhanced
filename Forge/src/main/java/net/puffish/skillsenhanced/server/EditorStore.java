package net.puffish.skillsenhanced.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraft.resource.Resource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraftforge.fml.ModList;
import net.puffish.skillsenhanced.editor.EditorDocument;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Reads skill data packs and writes edits into the current world's generated data pack. */
public final class EditorStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final int CONFIG_VERSION = 3;
	private static final int DATA_PACK_FORMAT = 15;
	private static final String PACK_DIRECTORY = "puffish_skills_enhanced";
	private static final String PACK_ID = "file/" + PACK_DIRECTORY;

	private EditorStore() { }

	public static EditorDocument create(String namespace, String categoryId, MinecraftServer server) throws IOException {
		validateNamespace(namespace);
		validateCategoryId(categoryId);
		if (listCategories(server).contains(namespace + ":" + categoryId)) {
			throw new IOException("分类已存在：" + namespace + ":" + categoryId + "；请使用 open 编辑它");
		}
		return EditorDocument.create(namespace, categoryId, categoryId);
	}

	public static EditorDocument load(String namespace, String categoryId, MinecraftServer server) throws IOException {
		validateNamespace(namespace);
		validateCategoryId(categoryId);
		var resources = server.getResourceManager();
		var generatedDirectory = categoryDirectory(server, namespace, categoryId);
		var directory = "puffish_skills/categories/" + categoryId + "/";
		var externalDirectories = externalCategoryDirectories(server, namespace, categoryId);
		var category = readObjectOrResource(generatedDirectory.resolve("category.json"),
				resources.getResource(id(namespace, directory + "category.json")), externalDirectories, "category.json");
		var definitions = readObjectOrResource(generatedDirectory.resolve("definitions.json"),
				resources.getResource(id(namespace, directory + "definitions.json")), externalDirectories, "definitions.json");
		var skills = readObjectOrResource(generatedDirectory.resolve("skills.json"),
				resources.getResource(id(namespace, directory + "skills.json")), externalDirectories, "skills.json");
		var connections = readObjectOrResource(generatedDirectory.resolve("connections.json"),
				resources.getResource(id(namespace, directory + "connections.json")), externalDirectories, "connections.json");
		var optional = new JsonObject();
		for (var file : List.of("experience.json", "exchange.json")) {
			var generatedFile = generatedDirectory.resolve(file);
			var resource = resources.getResource(id(namespace, directory + file));
			if (Files.exists(generatedFile) || resource.isPresent() || hasExternalFile(externalDirectories, file)) {
				optional.add(file, readObjectOrResource(generatedFile, resource, externalDirectories, file));
			}
		}
		return new EditorDocument(namespace, categoryId, category, definitions, skills, connections, optional);
	}

	public static List<String> listCategories(MinecraftServer server) throws IOException {
		var categories = new LinkedHashSet<String>();
		var resources = server.getResourceManager();
		var generatedNamespaces = new HashSet<String>();
		var generatedDataRoot = dataRoot(server);
		if (Files.isDirectory(generatedDataRoot)) {
			try (var namespaces = Files.list(generatedDataRoot)) {
				for (var namespaceDirectory : namespaces.filter(Files::isDirectory).toList()) {
					var configPath = namespaceDirectory.resolve("puffish_skills/config.json");
					if (Files.isRegularFile(configPath)) {
						var namespace = namespaceDirectory.getFileName().toString();
						generatedNamespaces.add(namespace);
						addCategories(categories, namespace, readObject(configPath), server);
					}
				}
			}
		}
		// ResourceManager predicates receive the full resource path, including the starting directory.
		for (var entry : resources.findResources("puffish_skills",
				candidate -> candidate.getPath().equals("puffish_skills/config.json")).entrySet()) {
			if (generatedNamespaces.contains(entry.getKey().getNamespace())) {
				continue;
			}
			var config = readResourceObject(entry.getValue(), "config.json");
			addCategories(categories, entry.getKey().getNamespace(), config, server);
		}

		// KubeJS exposes kubejs/data as a data-pack data/ root. Scan it explicitly as
		// well, so categories remain discoverable in setups where KubeJS does not expose
		// its file-backed pack through the current ResourceManager instance.
		var kubeJsData = kubeJsDataDirectory(server);
		if (Files.isDirectory(kubeJsData)) {
			try (var namespaces = Files.list(kubeJsData)) {
				for (var namespaceDirectory : namespaces.filter(Files::isDirectory).toList()) {
					var configPath = namespaceDirectory.resolve("puffish_skills/config.json");
					if (Files.isRegularFile(configPath)) {
						var namespace = namespaceDirectory.getFileName().toString();
						if (!generatedNamespaces.contains(namespace)) {
							addCategories(categories, namespace, readObject(configPath), server);
						}
					}
				}
			}
		}

		// Pufferfish Skills also reads its standalone config/puffish_skills folder
		// directly, outside Minecraft's data-pack ResourceManager.
		var fileConfigDirectory = pufferfishConfigDirectory();
		var fileConfig = fileConfigDirectory.resolve("config.json");
		if (Files.isRegularFile(fileConfig) && !generatedNamespaces.contains("puffish_skills")) {
			addCategories(categories, "puffish_skills", readObject(fileConfig), server);
		}
		var result = new ArrayList<>(categories);
		result.sort(String::compareTo);
		return result;
	}

	private static void addCategories(LinkedHashSet<String> categories, String namespace, JsonObject config,
			MinecraftServer server) {
		if (!config.has("categories") || !config.get("categories").isJsonArray()) {
			return;
		}
		for (var element : config.getAsJsonArray("categories")) {
			if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
				continue;
			}
			var categoryId = element.getAsString();
			try {
				validateNamespace(namespace);
				validateCategoryId(categoryId);
				if (hasCategoryData(namespace, categoryId, server)) {
					categories.add(namespace + ":" + categoryId);
				}
			} catch (IOException ignored) {
				// Ignore invalid IDs in unrelated data packs; the editor cannot import them safely.
			}
		}
	}

	private static boolean hasCategoryData(String namespace, String categoryId, MinecraftServer server) {
		var resourcePath = "puffish_skills/categories/" + categoryId + "/category.json";
		if (server.getResourceManager().getResource(id(namespace, resourcePath)).isPresent()) {
			return true;
		}
		for (var directory : externalCategoryDirectories(server, namespace, categoryId)) {
			if (Files.isRegularFile(directory.resolve("category.json"))) {
				return true;
			}
		}
		return Files.isRegularFile(categoryDirectory(server, namespace, categoryId).resolve("category.json"));
	}

	private static List<Path> externalCategoryDirectories(MinecraftServer server, String namespace, String categoryId) {
		var directories = new ArrayList<Path>();
		directories.add(kubeJsDataDirectory(server).resolve(namespace).resolve("puffish_skills")
				.resolve("categories").resolve(categoryId));
		if (namespace.equals("puffish_skills")) {
			directories.add(pufferfishConfigDirectory().resolve("categories").resolve(categoryId));
		}
		return directories;
	}

	private static boolean hasExternalFile(List<Path> directories, String fileName) {
		for (var directory : directories) {
			if (Files.isRegularFile(directory.resolve(fileName))) {
				return true;
			}
		}
		return false;
	}

	private static Path kubeJsDataDirectory(MinecraftServer server) {
		return server.getRunDirectory().toPath().resolve("kubejs").resolve("data");
	}

	/** True when the KubeJS mod is loaded; its data directory then takes write priority. */
	private static boolean isKubeJsLoaded() {
		return ModList.get().isLoaded("kubejs");
	}

	/**
	 * Root that directly contains the mod namespace folders. KubeJS exposes
	 * {@code kubejs/data/<namespace>/...} as a bare data-pack data root (no nested
	 * {@code data/} directory and no {@code pack.mcmeta}); without KubeJS we fall back to
	 * the generated pack under the world's {@code datapacks} directory.
	 */
	private static Path dataRoot(MinecraftServer server) {
		return isKubeJsLoaded()
				? kubeJsDataDirectory(server)
				: server.getSavePath(WorldSavePath.DATAPACKS).resolve(PACK_DIRECTORY).resolve("data");
	}

	/**
	 * Root of the standalone generated pack, or {@code null} when writing into KubeJS's data
	 * root (which KubeJS already mounts, so it needs no pack.mcmeta of its own).
	 */
	private static Path generatedPackRoot(MinecraftServer server) {
		return isKubeJsLoaded()
				? null
				: server.getSavePath(WorldSavePath.DATAPACKS).resolve(PACK_DIRECTORY);
	}

	private static Path pufferfishConfigDirectory() {
		return FMLPaths.CONFIGDIR.get().resolve("puffish_skills");
	}

	public static CompletableFuture<Void> save(EditorDocument document, MinecraftServer server) throws IOException {
		return save(document, server, true);
	}

	public static CompletableFuture<Void> save(EditorDocument document, MinecraftServer server, boolean reloadResources) throws IOException {
		if (document.isDraft()) {
			throw new IOException("这是临时草稿；请先导入分类或创建新分类后再保存");
		}
		validateNamespace(document.getNamespace());
		validateCategoryId(document.getCategoryId());
		var errors = document.validate();
		if (!errors.isEmpty()) {
			throw new IOException(String.join("；", errors));
		}
		writeDocument(document, server);
		return reloadResources ? reloadResources(server) : CompletableFuture.completedFuture(null);
	}

	public static CompletableFuture<Void> reloadResources(MinecraftServer server) throws IOException {
		var packManager = server.getDataPackManager();
		packManager.scanPacks();
		if (isKubeJsLoaded()) {
			// KubeJS already mounts kubejs/data as an always-on pack; there is no
			// file/puffish_skills_enhanced pack to re-enable, so a plain reload suffices.
			return server.reloadResources(new ArrayList<>(packManager.getEnabledNames()));
		}
		if (!packManager.getNames().contains(PACK_ID)) {
			throw new IOException("Minecraft 未能识别编辑器数据包；请检查 pack.mcmeta");
		}
		var enabled = new ArrayList<>(packManager.getEnabledNames());
		enabled.remove(PACK_ID);
		enabled.add(0, PACK_ID);
		return server.reloadResources(enabled);
	}

	public static CompletableFuture<Void> deleteCategory(String namespace, String categoryId, MinecraftServer server) throws IOException {
		validateNamespace(namespace);
		validateCategoryId(categoryId);
		var root = generatedPackRoot(server);
		var configPath = dataRoot(server).resolve(namespace).resolve("puffish_skills").resolve("config.json");
		var config = readMergedPackConfig(server, namespace, configPath);
		var categories = config.has("categories") && config.get("categories").isJsonArray()
				? config.getAsJsonArray("categories") : new JsonArray();
		var removed = false;
		for (int i = categories.size() - 1; i >= 0; i--) {
			var entry = categories.get(i);
			if (entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString()
					&& entry.getAsString().equals(categoryId)) {
				categories.remove(i);
				removed = true;
			}
		}
		if (!removed) {
			throw new IOException("找不到分类：" + namespace + ":" + categoryId);
		}
		config.add("categories", categories);
		if (!config.has("version")) {
			config.addProperty("version", CONFIG_VERSION);
		}
		writeAtomic(configPath, GSON.toJson(config));
		writePackMetadata(root);
		return reloadResources(server);
	}

	private static void writeDocument(EditorDocument document, MinecraftServer server) throws IOException {
		var root = generatedPackRoot(server);
		var configPath = dataRoot(server).resolve(document.getNamespace())
				.resolve("puffish_skills").resolve("config.json");
		var config = readMergedPackConfig(server, document.getNamespace(), configPath);
		var version = CONFIG_VERSION;
		if (config.has("version")) {
			var versionElement = config.get("version");
			if (!versionElement.isJsonPrimitive() || !versionElement.getAsJsonPrimitive().isNumber()) {
				throw new IOException("config.json 的 version 必须是整数");
			}
			try {
				var numericVersion = versionElement.getAsDouble();
				if (!Double.isFinite(numericVersion) || numericVersion != Math.rint(numericVersion)
						|| numericVersion > Integer.MAX_VALUE) {
					throw new IOException("config.json 的 version 必须是整数");
				}
				version = (int) numericVersion;
			} catch (NumberFormatException exception) {
				throw new IOException("config.json 的 version 必须是整数", exception);
			}
		}
		if (version < 1) {
			throw new IOException("config.json 的版本号无效");
		}
		if (version > CONFIG_VERSION) {
			throw new IOException("该命名空间的数据包配置版本高于当前编辑器支持的版本");
		}
		config.addProperty("version", version);
		var categories = config.has("categories") ? config.getAsJsonArray("categories") : new JsonArray();
		if (!contains(categories, document.getCategoryId())) {
			categories.add(document.getCategoryId());
		}
		config.add("categories", categories);

		var categoryDirectory = categoryDirectory(server, document.getNamespace(), document.getCategoryId());
		Files.createDirectories(categoryDirectory);
		writeAtomic(categoryDirectory.resolve("category.json"), GSON.toJson(document.getCategory()));
		writeAtomic(categoryDirectory.resolve("definitions.json"), GSON.toJson(document.getDefinitions()));
		writeAtomic(categoryDirectory.resolve("skills.json"), GSON.toJson(document.getSkills()));
		writeAtomic(categoryDirectory.resolve("connections.json"), GSON.toJson(document.getConnectionData()));
		for (var file : List.of("experience.json", "exchange.json")) {
			var target = categoryDirectory.resolve(file);
			if (document.getOptionalFiles().has(file)) {
				writeAtomic(target, GSON.toJson(document.getOptionalFiles().get(file)));
			}
		}
		writeAtomic(configPath, GSON.toJson(config));
		writePackMetadata(root);
	}

	private static void writePackMetadata(Path root) throws IOException {
		if (root == null) {
			// Under KubeJS the files land in kubejs/data, which KubeJS already mounts;
			// there is no standalone pack directory, so no pack.mcmeta is written.
			return;
		}
		var packMetadata = new JsonObject();
		var pack = new JsonObject();
		pack.addProperty("pack_format", DATA_PACK_FORMAT);
		pack.addProperty("description", "可视化技能树编辑器生成的数据包");
		packMetadata.add("pack", pack);
		writeAtomic(root.resolve("pack.mcmeta"), GSON.toJson(packMetadata));
	}

	private static JsonObject readMergedPackConfig(MinecraftServer server, String namespace, Path generatedConfig) throws IOException {
		var resource = server.getResourceManager().getResource(id(namespace, "puffish_skills/config.json"));
		var kubeJsConfig = kubeJsDataDirectory(server).resolve(namespace).resolve("puffish_skills/config.json");
		var standaloneConfig = namespace.equals("puffish_skills")
				? pufferfishConfigDirectory().resolve("config.json")
				: null;
		var config = resource.isPresent()
				? readResourceObject(resource.get(), "config.json")
				: Files.isRegularFile(kubeJsConfig)
						? readObject(kubeJsConfig)
						: standaloneConfig != null && Files.isRegularFile(standaloneConfig)
							? readObject(standaloneConfig)
							: new JsonObject();
		if (standaloneConfig != null && !resource.isPresent() && !Files.isRegularFile(kubeJsConfig)) {
			// show_warnings is only valid in the standalone config file, not a data pack.
			config.remove("show_warnings");
		}
		var categories = new JsonArray();
		if (Files.exists(generatedConfig)) {
			var generated = readObject(generatedConfig);
			appendCategories(categories, generated);
			for (var entry : generated.entrySet()) {
				if (!entry.getKey().equals("categories")) {
					config.add(entry.getKey(), entry.getValue().deepCopy());
				}
			}
		} else {
			appendCategories(categories, config);
			if (Files.isRegularFile(kubeJsConfig)) {
				appendCategories(categories, readObject(kubeJsConfig));
			}
			if (standaloneConfig != null && Files.isRegularFile(standaloneConfig)) {
				appendCategories(categories, readObject(standaloneConfig));
			}
		}
		config.add("categories", categories);
		return config;
	}

	private static void appendCategories(JsonArray target, JsonObject config) throws IOException {
		if (!config.has("categories")) {
			return;
		}
		if (!config.get("categories").isJsonArray()) {
			throw new IOException("config.json 的 categories 必须是数组");
		}
		for (var category : config.getAsJsonArray("categories")) {
			if (!category.isJsonPrimitive() || !category.getAsJsonPrimitive().isString()) {
				throw new IOException("config.json 的分类 ID 必须是字符串");
			}
			var value = category.getAsString();
			if (!contains(target, value)) {
				target.add(value);
			}
		}
	}

	private static boolean contains(JsonArray array, String value) {
		for (var element : array) {
			if (element.isJsonPrimitive() && element.getAsString().equals(value)) {
				return true;
			}
		}
		return false;
	}

	private static JsonObject readResourceObject(Resource resource, String fileName) throws IOException {
		try (var reader = resource.getReader()) {
			var element = JsonParser.parseReader(reader);
			if (!element.isJsonObject()) {
				throw new IOException("配置必须是 JSON 对象：" + fileName);
			}
			return element.getAsJsonObject();
		} catch (RuntimeException exception) {
			throw new IOException("无法解析数据包文件：" + fileName, exception);
		}
	}

	private static JsonObject readObject(Path path) throws IOException {
		try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			var element = JsonParser.parseReader(reader);
			if (!element.isJsonObject()) {
				throw new IOException("配置必须是 JSON 对象：" + path.getFileName());
			}
			return element.getAsJsonObject();
		} catch (RuntimeException exception) {
			throw new IOException("无法解析配置文件：" + path.getFileName(), exception);
		}
	}

	private static JsonObject readObjectOrResource(Path local, Optional<Resource> resource, List<Path> externalDirectories,
			String fileName) throws IOException {
		if (Files.exists(local)) {
			return readObject(local);
		}
		if (resource.isPresent()) {
			return readResourceObject(resource.get(), fileName);
		}
		for (var directory : externalDirectories) {
			var externalFile = directory.resolve(fileName);
			if (Files.isRegularFile(externalFile)) {
				return readObject(externalFile);
			}
		}
		throw new IOException("找不到技能数据包文件：" + fileName);
	}

	private static void writeAtomic(Path target, String contents) throws IOException {
		Files.createDirectories(target.getParent());
		var temporary = target.resolveSibling(target.getFileName() + "." + UUID.randomUUID() + ".tmp");
		Files.writeString(temporary, contents + System.lineSeparator(), StandardCharsets.UTF_8);
		try {
			Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException exception) {
			Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private static Identifier id(String namespace, String path) {
		return Objects.requireNonNull(Identifier.of(namespace, path));
	}

	private static Path categoryDirectory(MinecraftServer server, String namespace, String categoryId) {
		return dataRoot(server).resolve(namespace)
				.resolve("puffish_skills").resolve("categories").resolve(categoryId);
	}

	private static void validateNamespace(String namespace) throws IOException {
		if (namespace == null || !namespace.matches("[a-z0-9_.-]{1,64}")) {
			throw new IOException("命名空间只能包含小写字母、数字、下划线、点和连字符");
		}
	}

	private static void validateCategoryId(String categoryId) throws IOException {
		if (categoryId == null || categoryId.length() > 128 || categoryId.startsWith("/") || categoryId.contains("\\")) {
			throw new IOException("分类 ID 格式无效");
		}
		for (var segment : categoryId.split("/", -1)) {
			if (segment.isEmpty() || segment.equals(".") || segment.equals("..") || !segment.matches("[a-z0-9_.-]+")) {
				throw new IOException("分类 ID 只能包含小写字母、数字、下划线、点、连字符和路径分隔符");
			}
		}
	}
}
