package dev.icebreaker;

import static dev.icebreaker.IceUi.*;
import static dev.icebreaker.MenuDraw.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** A box as big as a build, to find the right place for it. Only you see it, and clicks with its item never reach the server. */
public final class BuildOutline {
	private static final int TOP = 0xff6de4a8, BOTTOM = 0xffffb993;
	private static final int SAVE_TICKS = 40;
	private static boolean following, used;
	private static int unsaved;
	private static float shown;
	private static long lastFrame;

	private BuildOutline() {
	}

	/** The typed size, or null while it is not three numbers. */
	static Vec3i size() {
		String[] parts = Config.instance.buildSize.strip().split("\\D+");
		if (parts.length != 3) return null;
		for (String part : parts) {
			if (!part.matches("[1-9]\\d{0,3}")) return null;
		}
		return new Vec3i(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
	}

	static BoundingBox box() {
		Config c = Config.instance;
		Vec3i size = size();
		return !c.buildOutline || !c.buildPlaced || size == null ? null : new BoundingBox(c.buildX, c.buildY, c.buildZ,
			c.buildX + size.getX() - 1, c.buildY + size.getY() - 1, c.buildZ + size.getZ() - 1);
	}

	static BlockPos top(BoundingBox box) {
		return new BlockPos(box.minX(), box.maxY(), box.minZ());
	}

	/** Diagonally opposite of the top corner. */
	static BlockPos bottom(BoundingBox box) {
		return new BlockPos(box.maxX(), box.minY(), box.maxZ());
	}

	static String coords(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	static String corner(boolean top) {
		BoundingBox box = box();
		return box == null ? "-" : coords(top ? top(box) : bottom(box));
	}

	static String itemName() {
		Identifier id = Identifier.tryParse(Config.instance.buildItem);
		return id == null || !BuiltInRegistries.ITEM.containsKey(id) ? "None" : new ItemStack(BuiltInRegistries.ITEM.getValue(id)).getHoverName().getString();
	}

	static boolean useHeldItem(Minecraft mc) {
		ItemStack held = mc.player.getMainHandItem();
		if (held.isEmpty()) return false;
		Config.instance.buildItem = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
		return true;
	}

	public static boolean holding(Minecraft mc) {
		return Config.instance.buildOutline && mc.player != null && !mc.player.getMainHandItem().isEmpty()
			&& BuiltInRegistries.ITEM.getKey(mc.player.getMainHandItem().getItem()).toString().equals(Config.instance.buildItem);
	}

	private static boolean following() {
		return following && Config.instance.buildMove == 1;
	}

	static void toggle(Minecraft mc) {
		Config c = Config.instance;
		c.buildOutline = !c.buildOutline;
		if (c.buildOutline && !c.buildPlaced) spawn(mc);
	}

	static boolean spawn(Minecraft mc) {
		following = true;
		return place(mc, mc.player.blockPosition().relative(mc.player.getDirection()));
	}

	/** Puts the near left bottom corner there: the build reaches forward and to your right. */
	private static boolean place(Minecraft mc, BlockPos corner) {
		Config c = Config.instance;
		Vec3i size = size();
		if (size == null) return false;
		Direction forward = Direction.fromYRot(Freecam.active() ? Freecam.yaw() : mc.player.getYRot()), right = forward.getClockWise();
		c.buildX = forward.getStepX() + right.getStepX() < 0 ? corner.getX() - size.getX() + 1 : corner.getX();
		c.buildY = corner.getY();
		c.buildZ = forward.getStepZ() + right.getStepZ() < 0 ? corner.getZ() - size.getZ() + 1 : corner.getZ();
		c.buildPlaced = true;
		unsaved = SAVE_TICKS;
		return true;
	}

	private static BlockPos aim(Minecraft mc) {
		BlockHitResult hit = WorkArea.aim(mc);
		return hit == null ? null : hit.getBlockPos().relative(hit.getDirection());
	}

	static void tick(Minecraft mc) {
		// Holding the button counts as one click.
		if (!mc.options.keyUse.isDown()) used = false;
		if (PackedIceMiner.pressed(PackedIceMiner.CORNERS_KEY) && mc.gui.screen() == null) copyCorners(mc);
		if (following() && holding(mc) && mc.gui.screen() == null) {
			BlockPos corner = aim(mc);
			if (corner != null) place(mc, corner);
		}
		if (unsaved > 0 && --unsaved == 0) Config.save();
	}

	static void copyCorners(Minecraft mc) {
		BoundingBox box = box();
		if (box == null) {
			Hud.notify("No build outline to copy", Hud.WARN);
			return;
		}
		mc.keyboardHandler.setClipboard(coords(top(box)) + " " + coords(bottom(box)));
		Hud.notify("Copied both corners", Hud.ON);
	}

	/** Returns whether the click was for the outline. */
	public static boolean click(Minecraft mc, boolean use) {
		if (!holding(mc)) return false;
		if (!use || used) return true;
		used = true;
		if (size() == null) {
			Hud.notify("Type the build's size first", Hud.WARN);
		} else if (Config.instance.buildMove == 1) {
			following = !following;
			Hud.notify(following ? "Outline follows your aim" : "Outline locked", Hud.ON);
		} else {
			BlockPos corner = aim(mc);
			if (corner == null) Hud.notify("Look at a block within 128 blocks", Hud.WARN);
			else place(mc, corner);
		}
		return true;
	}

	/** Moves the outline one block to where you look, or back. */
	public static boolean scroll(Minecraft mc, double delta) {
		Config c = Config.instance;
		if (!c.buildScroll || following() || !holding(mc) || box() == null) return false;
		Vec3 look = WorkArea.look(mc);
		Direction way = Direction.getApproximateNearest(look.x, look.y, look.z);
		int step = delta > 0 ? 1 : -1;
		c.buildX += way.getStepX() * step;
		c.buildY += way.getStepY() * step;
		c.buildZ += way.getStepZ() * step;
		unsaved = SAVE_TICKS;
		return true;
	}

	static void render(Minecraft mc) {
		BoundingBox box = box();
		if (box == null || mc.player == null) return;
		Vec3 eye = mc.gameRenderer.mainCamera().position();
		double sight = mc.options.getEffectiveRenderDistance() * 16 * 0.8;
		AABB bounds = AABB.of(box);
		for (int i = 0; i < 8; i++) {
			for (int side = 1; side < 8; side *= 2) {
				if ((i & side) == 0) edge(point(bounds, i), point(bounds, i | side), eye, sight);
			}
		}
		drawCorner(top(box), TOP, eye, sight);
		drawCorner(bottom(box), BOTTOM, eye, sight);
	}

	private static Vec3 point(AABB box, int i) {
		return new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ);
	}

	/** Pulls a far point closer along your line of sight. It looks the same, but fog can not hide it. */
	private static Vec3 clear(Vec3 point, Vec3 eye, double sight) {
		double distance = point.distanceTo(eye);
		return distance <= sight ? point : eye.lerp(point, sight / distance);
	}

	/** In parts, so only the far ones are pulled closer. */
	private static void edge(Vec3 from, Vec3 to, Vec3 eye, double sight) {
		int parts = Math.clamp(Mth.ceil(from.distanceTo(to) / 8), 1, 64);
		Vec3 last = clear(from, eye, sight);
		for (int i = 1; i <= parts; i++) {
			Vec3 next = clear(from.lerp(to, i / (double) parts), eye, sight);
			Gizmos.line(last, next, 0xff000000 | Config.instance.buildColor, 2).setAlwaysOnTop();
			last = next;
		}
	}

	private static void drawCorner(BlockPos pos, int color, Vec3 eye, double sight) {
		Vec3 center = Vec3.atCenterOf(pos), shown = clear(center, eye, sight);
		double size = shown.distanceTo(eye) / center.distanceTo(eye);
		Gizmos.cuboid(AABB.ofSize(shown, size, size, size), GizmoStyle.strokeAndFill(color, 2.5F, color & 0x50ffffff)).setAlwaysOnTop();
	}

	/** The coordinates next to both corners. */
	static void drawLabels(GuiGraphicsExtractor g) {
		BoundingBox box = box();
		if (box == null || !Config.instance.buildLabels) return;
		label(g, top(box), new Part(TOP, "Top", coords(top(box))));
		label(g, bottom(box), new Part(BOTTOM, "Bottom", coords(bottom(box))));
	}

	private static void label(GuiGraphicsExtractor g, BlockPos pos, Part part) {
		var renderer = Minecraft.getInstance().gameRenderer;
		Vec3 corner = Vec3.atCenterOf(pos), way = corner.subtract(renderer.mainCamera().position());
		if (way.dot(new Vec3(renderer.mainCamera().forwardVector())) <= 0.1) return;
		Vec3 at = renderer.projectPointToScreen(corner);
		// Above the corner, however close it is.
		float gap = (float) Math.min(60, g.guiHeight() / way.length()) + 3;
		pill(g, (float) (at.x + 1) / 2 * g.guiWidth(), (float) (1 - at.y) / 2 * g.guiHeight() - gap, 0.8F, 1, part);
	}

	/** Both corners and the size above the hotbar while you hold the item. */
	static void draw(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		BoundingBox box = box();
		long now = Util.getMillis();
		float step = (now - lastFrame) / 160F;
		lastFrame = now;
		shown = Math.clamp(shown + (box != null && holding(mc) && !(mc.gui.screen() instanceof ClickGui) ? step : -step), 0, 1);
		if (shown == 0 || box == null) return;
		float alpha = transition(shown);
		pill(g, g.guiWidth() / 2F, g.guiHeight() - 76 + 6 * (1 - alpha), 1, alpha, new Part(TOP, "Top", coords(top(box))), new Part(BOTTOM, "Bottom", coords(bottom(box))),
			new Part(0, box.getXSpan() + " x " + box.getYSpan() + " x " + box.getZSpan(), ""));
	}

	private record Part(int dot, String name, String value) {
		float width() {
			return (dot == 0 ? 0 : 16) + BOLD.width(name, 14) + (value.isEmpty() ? 0 : 6 + BOLD.width(value, 14));
		}
	}

	private static void pill(GuiGraphicsExtractor g, float middle, float bottom, float size, float alpha, Part... parts) {
		float w = 12 + 20 * parts.length;
		for (Part part : parts) w += part.width();
		float unit = Math.min((g.guiWidth() - 16) / w, size * (float) Config.instance.hudScale / Minecraft.getInstance().getWindow().getGuiScale());
		g.pose().pushMatrix();
		g.pose().translate(middle - w * unit / 2, bottom - 38 * unit);
		g.pose().scale(unit);
		panel(g, 0, 0, w, 38, background() & (ios() ? 0xd9ffffff : 0xefffffff), ios() ? 0x30ffffff : 587202559, alpha);
		float x = 16;
		for (Part part : parts) {
			float at = x;
			if (part.dot != 0) {
				shape(g, at, 14, 10, 10, 5, false, fade(part.dot, alpha));
				at += 16;
			}
			BOLD.draw(g, part.name, at, 11, 14, fade(MUTED, alpha));
			BOLD.draw(g, part.value, at + BOLD.width(part.name, 14) + 6, 11, 14, fade(-1, alpha));
			x += part.width() + 20;
		}
		g.pose().popMatrix();
	}
}
