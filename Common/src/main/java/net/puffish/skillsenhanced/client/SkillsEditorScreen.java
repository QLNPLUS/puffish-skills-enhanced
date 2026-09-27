package net.puffish.skillsenhanced.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.puffish.skillsenhanced.editor.EditorDocument;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** In-game node canvas for editing a Pufferfish's Skills category. */
public final class SkillsEditorScreen extends Screen {
	private static final int NODE_SIZE = 34;
	private static final int CANVAS_TOP = 34;
	private static final int CANVAS_BOTTOM = 32;

	private final EditorDocument document;
	private final Consumer<EditorDocument> saveHandler;
	private double panX;
	private double panY;
	private double scale = 1.0;
	private String draggingSkill;
	private double dragOffsetX;
	private double dragOffsetY;
	private boolean draggingCanvas;
	private double lastMouseX;
	private double lastMouseY;
	private boolean connectionMode;
	private boolean exclusiveConnection;
	private boolean bidirectional = true;
	private String firstConnectionSkill;
	private String status = "左键拖动技能；右键编辑属性";

	public SkillsEditorScreen(EditorDocument document, Consumer<EditorDocument> saveHandler) {
		super(Text.literal("技能树编辑器"));
		this.document = document;
		this.saveHandler = saveHandler;
	}

	@Override
	protected void init() {
		clearChildren();
		addDrawableChild(ButtonWidget.builder(Text.literal("新增技能"), button -> createSkill())
				.dimensions(8, 7, 68, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("分类设置"), button -> openScreen(new CategoryPropertiesScreen(document, this)))
				.dimensions(80, 7, 72, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal(connectionMode ? "结束连线" : "连线"), button -> {
			connectionMode = !connectionMode;
			firstConnectionSkill = null;
			status = connectionMode ? "依次点击两个技能创建连线" : "连线模式已关闭";
			init();
		}).dimensions(158, 7, 58, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal(exclusiveConnection ? "排斥" : "普通"), button -> {
			exclusiveConnection = !exclusiveConnection;
			status = exclusiveConnection ? "新连线类型：排斥" : "新连线类型：普通";
			init();
		}).dimensions(222, 7, 46, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal(bidirectional ? "双向" : "单向"), button -> {
			bidirectional = !bidirectional;
			status = bidirectional ? "新连线方向：双向" : "新连线方向：单向";
			init();
		}).dimensions(274, 7, 46, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("保存并重载"), button -> save())
				.dimensions(width - 144, 7, 88, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("关闭"), button -> close())
				.dimensions(width - 50, 7, 42, 20).build());
	}

	private void createSkill() {
		var id = "skill_" + (document.getSkills().size() + 1);
		var point = toWorld(width / 2.0, (CANVAS_TOP + height - CANVAS_BOTTOM) / 2.0);
		var addedId = document.addSkill(id, "新技能", snap(point[0]), snap(point[1]));
		status = "已创建 " + addedId + "；右键节点编辑属性";
	}

	public void setStatus(String status) {
		this.status = status;
	}

	private void openScreen(Screen screen) {
		if (client != null) {
			client.setScreen(screen);
		}
	}

	private int snap(double coordinate) {
		return (int) Math.round(coordinate / 16.0) * 16;
	}

	private void save() {
		var problems = document.validate();
		if (!problems.isEmpty()) {
			status = "无法保存：" + problems.get(0);
			return;
		}
		saveHandler.accept(document);
		status = "保存请求已发送，等待服务端重载";
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		renderBackground(context);
		context.fill(0, CANVAS_TOP, width, height - CANVAS_BOTTOM, 0x99101018);
		drawConnections(context);
		drawSkills(context, mouseX, mouseY);
		context.fill(0, 0, width, CANVAS_TOP, 0xff242832);
		context.drawTextWithShadow(textRenderer, Text.literal(document.getTitle() + "  ["
				+ document.getNamespace() + ":" + document.getCategoryId() + "]"), 332, 12, 0xffeeeeee);
		context.fill(0, height - CANVAS_BOTTOM, width, height, 0xff242832);
		context.drawTextWithShadow(textRenderer, Text.literal(status), 10, height - 21, 0xffeeeeee);
		context.drawTextWithShadow(textRenderer, Text.literal(String.format("%.0f%%", scale * 100)), width - 52, height - 21, 0xffbbbbbb);
		super.render(context, mouseX, mouseY, delta);
	}

	private void drawConnections(DrawContext context) {
		for (var connection : document.getConnections()) {
			if (!document.getSkills().has(connection.a()) || !document.getSkills().has(connection.b())) {
				continue;
			}
			var a = toScreen(document.getSkillX(connection.a()), document.getSkillY(connection.a()));
			var b = toScreen(document.getSkillX(connection.b()), document.getSkillY(connection.b()));
			var color = connection.exclusive() ? 0xffff6565 : 0xff8bd3ff;
			drawLine(context, a[0], a[1], b[0], b[1], color);
		}
		if (firstConnectionSkill != null && document.getSkills().has(firstConnectionSkill)) {
			var point = toScreen(document.getSkillX(firstConnectionSkill), document.getSkillY(firstConnectionSkill));
			context.fill(point[0] - 22, point[1] - 22, point[0] + 23, point[1] + 23, 0x4444ddff);
		}
	}

	private void drawLine(DrawContext context, int x1, int y1, int x2, int y2, int color) {
		var steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
		if (steps == 0) {
			context.fill(x1, y1, x1 + 2, y1 + 2, color);
			return;
		}
		for (int i = 0; i <= steps; i++) {
			var t = (double) i / steps;
			var x = (int) Math.round(x1 + (x2 - x1) * t);
			var y = (int) Math.round(y1 + (y2 - y1) * t);
			context.fill(x, y, x + 2, y + 2, color);
		}
	}

	private void drawSkills(DrawContext context, int mouseX, int mouseY) {
		for (var skillId : document.getSkillIds()) {
			var point = toScreen(document.getSkillX(skillId), document.getSkillY(skillId));
			var left = point[0] - NODE_SIZE / 2;
			var top = point[1] - NODE_SIZE / 2;
			var hovered = mouseX >= left && mouseX <= left + NODE_SIZE && mouseY >= top && mouseY <= top + NODE_SIZE;
			var fill = document.isRootSkill(skillId) ? 0xff416a37 : 0xff394553;
			if (hovered) {
				fill = document.isRootSkill(skillId) ? 0xff5b8b49 : 0xff526b83;
			}
			context.fill(left - 1, top - 1, left + NODE_SIZE + 1, top + NODE_SIZE + 1, 0xffd8c78a);
			context.fill(left, top, left + NODE_SIZE, top + NODE_SIZE, fill);
			context.drawCenteredTextWithShadow(textRenderer, Text.literal(shortLabel(document.getSkillTitle(skillId))), point[0], point[1] - 4, 0xffffffff);
			context.drawCenteredTextWithShadow(textRenderer, Text.literal(skillId), point[0], point[1] + 20, 0xffc8d0d8);
		}
	}

	private String shortLabel(String value) {
		return value.length() > 5 ? value.substring(0, 5) : value;
	}

	private int[] toScreen(int x, int y) {
		var centerX = width / 2.0 + panX;
		var centerY = (CANVAS_TOP + height - CANVAS_BOTTOM) / 2.0 + panY;
		return new int[]{(int) Math.round(centerX + x * scale), (int) Math.round(centerY + y * scale)};
	}

	private double[] toWorld(double screenX, double screenY) {
		var centerX = width / 2.0 + panX;
		var centerY = (CANVAS_TOP + height - CANVAS_BOTTOM) / 2.0 + panY;
		return new double[]{(screenX - centerX) / scale, (screenY - centerY) / scale};
	}

	private String skillAt(double x, double y) {
		for (var skillId : document.getSkillIds()) {
			var point = toScreen(document.getSkillX(skillId), document.getSkillY(skillId));
			if (Math.abs(x - point[0]) <= NODE_SIZE / 2.0 && Math.abs(y - point[1]) <= NODE_SIZE / 2.0) {
				return skillId;
			}
		}
		return null;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (super.mouseClicked(mouseX, mouseY, button)) {
			return true;
		}
		if (mouseY < CANVAS_TOP || mouseY > height - CANVAS_BOTTOM) {
			return false;
		}
		var skillId = skillAt(mouseX, mouseY);
		if (button == GLFW.GLFW_MOUSE_BUTTON_1) {
			if (connectionMode) {
				if (skillId == null) {
					firstConnectionSkill = null;
				} else if (firstConnectionSkill == null) {
					firstConnectionSkill = skillId;
					status = "已选 " + skillId + "；点击第二个技能完成连线";
				} else {
					document.addConnection(firstConnectionSkill, skillId, exclusiveConnection, bidirectional);
					status = "已连接 " + firstConnectionSkill + " → " + skillId;
					firstConnectionSkill = null;
				}
				return true;
			}
			if (skillId == null) {
				draggingCanvas = true;
			} else {
				draggingSkill = skillId;
				var world = toWorld(mouseX, mouseY);
				dragOffsetX = world[0] - document.getSkillX(skillId);
				dragOffsetY = world[1] - document.getSkillY(skillId);
			}
			lastMouseX = mouseX;
			lastMouseY = mouseY;
			return true;
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_2) {
			if (connectionMode && skillId == null) {
				var world = toWorld(mouseX, mouseY);
				if (document.removeConnectionAt((int) world[0], (int) world[1], 7)) {
					status = "已删除所选连线";
					return true;
				}
			}
			if (skillId != null) {
				openScreen(new SkillPropertiesScreen(document, skillId, this));
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (button == GLFW.GLFW_MOUSE_BUTTON_1) {
			draggingSkill = null;
			draggingCanvas = false;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (button != GLFW.GLFW_MOUSE_BUTTON_1) {
			return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
		}
		if (draggingSkill != null) {
			var world = toWorld(mouseX, mouseY);
			document.moveSkill(draggingSkill, snap(world[0] - dragOffsetX), snap(world[1] - dragOffsetY));
			return true;
		}
		if (draggingCanvas) {
			panX += mouseX - lastMouseX;
			panY += mouseY - lastMouseY;
			lastMouseX = mouseX;
			lastMouseY = mouseY;
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		var previousScale = scale;
		scale = Math.max(0.45, Math.min(2.5, scale * Math.pow(1.15, amount)));
		var factor = scale / previousScale;
		var centerX = width / 2.0;
		var centerY = (CANVAS_TOP + height - CANVAS_BOTTOM) / 2.0;
		panX = mouseX - centerX - (mouseX - centerX - panX) * factor;
		panY = mouseY - centerY - (mouseY - centerY - panY) * factor;
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			close();
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_DELETE) {
			status = "右键技能节点可打开属性菜单并删除技能";
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
