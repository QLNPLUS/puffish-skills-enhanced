package net.puffish.skillsenhanced.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resource.Resource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.puffish.skillsenhanced.editor.EditorDocument;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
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
		if (server.getResourceManager().getResource(id(namespace,
				"puffish_skills/categories/" + categoryId + "/category.json")).isPresent()) {
			throw new IOException("分类已存在：" + namespace + ":" + categoryId + "；请使用 open 编辑它");
		}
		if (Files.exists(categoryDirectory(server, namespace, categoryId).resolve("category.json"))) {
			throw new IOException("编辑器数据包中已存在分类：" + namespace + ":" + categoryId + "；请使用 open 编辑它");
		}
		return EditorDocument.create(namespace, categoryId, categoryId);
	}

	public static EditorDocument load(String namespace, String categoryId, MinecraftServer server) throws IOException {
		validateNamespace(namespace);
		validateCategoryId(categoryId);
		var resources = server.getResourceManager();
		var generatedDirectory = categoryDirectory(server, namespace, categoryId);
		var directory = "puffish_skills/categories/" + categoryId + "/";
		var category = readObjectOrResource(generatedDirectory.resolve("category.json"),
				resources.getResource(id(namespace, directory + "category.json")), "category.json");
		var definitions = readObjectOrResource(generatedDirectory.resolve("definitions.json"),
				resources.getResource(id(namespace, directory + "definitions.json")), "definitions.json");
		var skills = readObjectOrResource(generatedDirectory.resolve("skills.json"),
				resources.getResource(id(namespace, directory + "skills.json")), "skills.json");
		var connections = readObjectOrResource(generatedDirectory.resolve("connections.json"),
				resources.getResource(id(namespace, directory + "connections.json")), "connections.json");
		var optional = new JsonObject();
		for (var file : List.of("experience.json", "exchange.json")) {
			var generatedFile = generatedDirectory.resolve(file);
			var resource = resources.getResource(id(namespace, directory + file));
			if (Files.exists(generatedFile) || resource.isPresent()) {
				optional.add(file, readObjectOrResource(generatedFile, resource, file));
			}
		}
		return new EditorDocument(namespace, categoryId, category, definitions, skills, connections, optional);
	}

	public static List<String> listCategories(MinecraftServer server) throws IOException {
		var categories = new LinkedHashSet<String>();
		var resources = server.getResourceManager();
		for (var entry : resources.findResources("puffish_skills", candidate -> candidate.getPath().equals("config.json")).entrySet()) {
			var config = readResourceObject(entry.getValue(), "config.json");
			if (!config.has("categories") || !config.get("categories").isJsonArray()) {
				continue;
			}
			var namespace = entry.getKey().getNamespace();
			for (var element : config.getAsJsonArray("categories")) {
				if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
					continue;
				}
				var categoryId = element.getAsString();
				try {
					validateNamespace(namespace);
					validateCategoryId(categoryId);
					if (resources.getResource(id(namespace,
							"puffish_skills/categories/" + categoryId + "/category.json")).isPresent()) {
						categories.add(namespace + ":" + categoryId);
					}
				} catch (IOException ignored) {
					// Ignore invalid IDs in unrelated data packs; the editor cannot import them safely.
				}
			}
		}
		var result = new ArrayList<>(categories);
		result.sort(String::compareTo);
		return result;
	}

	public static CompletableFuture<Void> save(EditorDocument document, MinecraftServer server) throws IOException {
		validateNamespace(document.getNamespace());
		validateCategoryId(document.getCategoryId());
		var errors = document.validate();
		if (!errors.isEmpty()) {
			throw new IOException(String.join("；", errors));
		}
		writeDocument(document, server);

		var packManager = server.getDataPackManager();
		packManager.scanPacks();
		if (!packManager.getNames().contains(PACK_ID)) {
			throw new IOException("已写入编辑器数据包，但 Minecraft 未能识别它；请检查 pack.mcmeta");
		}
		var enabled = new ArrayList<>(packManager.getEnabledNames());
		enabled.remove(PACK_ID);
		enabled.add(0, PACK_ID);
		return server.reloadResources(enabled);
	}

	private static void writeDocument(EditorDocument document, MinecraftServer server) throws IOException {
		var root = server.getSavePath(WorldSavePath.DATAPACKS).resolve(PACK_DIRECTORY);
		var configPath = root.resolve("data").resolve(document.getNamespace())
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
		var packMetadata = new JsonObject();
		var pack = new JsonObject();
		pack.addProperty("pack_format", DATA_PACK_FORMAT);
		pack.addProperty("description", "Pufferfish's Skills Enhanced editor output");
		packMetadata.add("pack", pack);
		writeAtomic(root.resolve("pack.mcmeta"), GSON.toJson(packMetadata));
	}

	private static JsonObject readMergedPackConfig(MinecraftServer server, String namespace, Path generatedConfig) throws IOException {
		var resource = server.getResourceManager().getResource(id(namespace, "puffish_skills/config.json"));
		var config = resource.isPresent() ? readResourceObject(resource.get(), "config.json") : new JsonObject();
		var categories = new JsonArray();
		appendCategories(categories, config);
		if (Files.exists(generatedConfig)) {
			var generated = readObject(generatedConfig);
			appendCategories(categories, generated);
			for (var entry : generated.entrySet()) {
				if (!entry.getKey().equals("categories")) {
					config.add(entry.getKey(), entry.getValue().deepCopy());
				}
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

	private static JsonObject readObjectOrResource(Path local, Optional<Resource> resource, String fileName) throws IOException {
		if (Files.exists(local)) {
			return readObject(local);
		}
		if (resource.isPresent()) {
			return readResourceObject(resource.get(), fileName);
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
		return server.getSavePath(WorldSavePath.DATAPACKS).resolve(PACK_DIRECTORY).resolve("data").resolve(namespace)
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
