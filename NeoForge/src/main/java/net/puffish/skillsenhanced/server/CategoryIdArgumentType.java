package net.puffish.skillsenhanced.server;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.network.chat.Component;

import java.util.Collection;
import java.util.List;

/**
 * Brigadier's {@code word()} argument stops at '/', which makes category IDs with
 * sub-directories impossible to type. This argument reads one whitespace-delimited
 * token and validates it with the same rules as {@link EditorStore}.
 */
public final class CategoryIdArgumentType implements ArgumentType<String> {
	private static final CategoryIdArgumentType INSTANCE = new CategoryIdArgumentType();
	private static final SimpleCommandExceptionType INVALID = new SimpleCommandExceptionType(
			Component.literal("分类 ID 格式无效：只能使用小写字母、数字、下划线、点、连字符和 / 路径分隔符"));

	private CategoryIdArgumentType() { }

	public static CategoryIdArgumentType categoryId() {
		return INSTANCE;
	}

	public static String getCategoryId(CommandContext<?> context, String name) {
		return context.getArgument(name, String.class);
	}

	@Override
	public String parse(StringReader reader) throws CommandSyntaxException {
		var start = reader.getCursor();
		while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
			reader.skip();
		}
		var value = reader.getString().substring(start, reader.getCursor());
		if (!isValid(value)) {
			throw INVALID.createWithContext(reader);
		}
		return value;
	}

	@Override
	public Collection<String> getExamples() {
		return List.of("combat/weapon", "mining");
	}

	private static boolean isValid(String value) {
		if (value == null || value.isEmpty() || value.length() > 128
				|| value.startsWith("/") || value.contains("\\")) {
			return false;
		}
		for (var segment : value.split("/", -1)) {
			if (segment.isEmpty() || segment.equals(".") || segment.equals("..")
					|| !segment.matches("[a-z0-9_.-]+")) {
				return false;
			}
		}
		return true;
	}
}
