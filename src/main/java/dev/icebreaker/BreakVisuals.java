package dev.icebreaker;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** Timings and opacities were measured from the reference video. */
public final class BreakVisuals {
	private static final int FILL = 0xFF4545;
	private static final int OUTLINE = 0xFF6868;
	private static final float ACTIVATE_MS = 40.0F;
	private static final float HOLD_MS = 100.0F;
	private static final float FADE_MS = 320.0F;
	private static final float GLIDE_MS = 55.0F;
	// Per face. The near and far face of a cube overlap, which gives about 0.29 and 0.6 in total.
	private static final float AFTERIMAGE_FILL = 0.16F;
	private static final float TARGET_FILL = 0.37F;
	private static final float AFTERIMAGE_OUTLINE = 0.85F;
	private static final float TARGET_OUTLINE = 0.95F;
	private static final float OUTLINE_WIDTH = 2.5F;
	private static final float CIRCLE_RADIUS = 5.0F;
	private static final int CIRCLE_SEGMENTS = 128;

	private static final Map<BlockPos, Long> AFTERIMAGES = new LinkedHashMap<>();
	private static Vec3 targetCorner;
	private static float targetAlpha;
	private static long lastFrame;
	private static final Group EXTRAS = new Group(), HIGHLIGHTS = new Group();

	private BreakVisuals() {
	}

	static void onBroken(BlockPos pos) {
		if (Config.instance.breakEffects) {
			AFTERIMAGES.put(pos, Util.getMillis());
		}
	}

	static void clear() {
		AFTERIMAGES.clear();
		targetCorner = null;
		targetAlpha = 0;
	}

	public static int activeAfterimages() {
		return AFTERIMAGES.size();
	}

	static void render(Minecraft mc, Frustum view) {
		if (mc.player == null) {
			return;
		}
		renderSurvey(mc, view);
		long now = Util.getMillis();
		float elapsed = now - lastFrame;
		lastFrame = now;

		Iterator<Map.Entry<BlockPos, Long>> iterator = AFTERIMAGES.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<BlockPos, Long> entry = iterator.next();
			float age = now - entry.getValue();
			float left = 1.0F - Math.max(0.0F, age - HOLD_MS) / FADE_MS;
			if (left <= 0.0F) {
				iterator.remove();
				continue;
			}
			float appear = 1.0F - Mth.square(1.0F - Math.min(1.0F, age / ACTIVATE_MS));
			cube(Vec3.atLowerCornerOf(entry.getKey()), appear * AFTERIMAGE_FILL * (float) Math.pow(left, 1.3), appear * AFTERIMAGE_OUTLINE * left);
		}

		updateTarget(elapsed);
		if (targetCorner != null) {
			cube(targetCorner, targetAlpha * TARGET_FILL, targetAlpha * TARGET_OUTLINE);
		}

		if (IceMiner.isEnabled() && Config.instance.rangeCircle) {
			Vec3 center = mc.player.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)).add(0, 0.02, 0), eye = mc.gameRenderer.getMainCamera().position();
			Config config = Config.instance;
			int color = ARGB.color(0.95F, config.rangeTheme ? IceUi.accent() : config.rangeColor);
			Gizmos.addGizmo((primitives, alpha) -> line(primitives, circle(mc.level, center, CIRCLE_RADIUS, CIRCLE_SEGMENTS, eye), color, (float) config.rangeWidth));
		}
	}

	static boolean visibleExtra(Minecraft mc, BlockPos pos) {
		return Survey.extraAt(mc, pos, false) && IceMiner.matchesFilters(mc.level.getBlockState(pos).getBlock());
	}

	/** Blocks that share one highlight. Working out their shape can take longer than a frame, so that happens on another thread. */
	static final class Group {
		private LongOpenHashSet blocks;
		private BlockShape shape;
		private int next, started, shown;

		void set(LongOpenHashSet changed) {
			if (changed.equals(blocks)) return;
			blocks = changed;
			int id = ++started;
			CompletableFuture.supplyAsync(() -> new BlockShape(changed), Util.backgroundExecutor()).thenAcceptAsync(made -> {
				if (id <= shown) return;
				shown = id;
				shape = made;
			}, Minecraft.getInstance());
		}

		void remove(long pos) {
			if (blocks == null || !blocks.contains(pos)) return;
			LongOpenHashSet left = blocks.clone();
			left.remove(pos);
			set(left);
		}

		void clear() {
			blocks = null;
			shape = null;
			shown = started;
			next = 0;
		}

		void draw(GizmoStyle style, Frustum view, boolean throughBlocks) {
			BlockShape shape = this.shape;
			if (shape == null) return;
			Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
			var gizmo = Gizmos.addGizmo((primitives, alpha) -> shape.draw(primitives, style, alpha, view, eye));
			if (throughBlocks) gizmo.setAlwaysOnTop();
		}
	}

	static void forget(BlockPos pos) {
		EXTRAS.remove(pos.asLong());
		HIGHLIGHTS.remove(pos.asLong());
	}

	static void clearSurvey() {
		EXTRAS.clear();
		HIGHLIGHTS.clear();
	}

	private static void draw(Minecraft mc, Group group, Set<BlockPos> found, boolean extras, ExtraTrace trace, GizmoStyle style, Frustum view) {
		int now = mc.player.tickCount;
		// Big groups change little from one tick to the next and take the longest, so they refresh less often.
		if (group.blocks == null || trace != null || now >= group.next || now < group.next - 40) {
			LongOpenHashSet blocks = new LongOpenHashSet(found.size());
			for (BlockPos pos : found) {
				if (extras && !visibleExtra(mc, pos)) continue;
				if (trace != null) trace.mark(pos);
				blocks.add(pos.asLong());
			}
			group.set(blocks);
			group.next = now + Math.min(20, 1 + found.size() / 2000);
		}
		group.draw(style, view, Config.instance.throughBlocks);
	}

	private static void renderSurvey(Minecraft mc, Frustum view) {
		Config config = Config.instance;
		if (config.showArea && config.areaMiner) {
			if (WorkArea.first != null) mark(new AABB(WorkArea.first), style(0x6de4a8));
			if (WorkArea.second != null) mark(new AABB(WorkArea.second), style(0xffb993));
			if (WorkArea.box != null) mark(new AABB(WorkArea.first).minmax(new AABB(WorkArea.second)), GizmoStyle.stroke(IceUi.accent(), 2));
		}
		if (config.showUnreachable) {
			for (BlockPos pos : AutoWalk.unreachable()) mark(new AABB(pos), style(0xff4040));
		}
		ExtraTrace trace = ExtraTrace.begin();
		if (config.renderExtras) {
			draw(mc, EXTRAS, Survey.matching(), true, trace, style(config.extraColor), view);
		}
		if (trace != null) trace.finish(mc);
		if (config.renderHighlights) {
			draw(mc, HIGHLIGHTS, Survey.highlights(), false, null, style(config.highlightColor), view);
		}
		if (config.renderEntities) {
			GizmoStyle style = style(config.highlightColor);
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			for (var entity : mc.level.entitiesForRendering()) {
				if ((entity instanceof Animal || entity instanceof ItemEntity)
					&& entity.distanceToSqr(mc.player) <= config.highlightRange * config.highlightRange) {
					mark(entity.getBoundingBox().move(entity.getPosition(partial).subtract(entity.position())), style);
				}
			}
		}
		if (config.showPath && AutoWalk.destination() != null) {
			Vec3 prev = mc.player.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)).add(0, 0.09, 0);
			for (Vec3 node : AutoWalk.path()) {
				Vec3 next = node.add(0, 0.09, 0);
				Gizmos.line(prev, next, 0xEA231C31, 6).setAlwaysOnTop();
				Gizmos.line(prev, next, IceUi.ACCENT, 3).setAlwaysOnTop();
				Gizmos.point(next, IceUi.PEACH, 5).setAlwaysOnTop();
				prev = next;
			}
			Vec3 goal = Vec3.atCenterOf(AutoWalk.destination());
			Gizmos.line(prev, goal, IceUi.PEACH, 2.5F).setAlwaysOnTop();
			Gizmos.point(goal, IceUi.PEACH, 8).setAlwaysOnTop();
		}
	}

	private static GizmoStyle style(int color) {
		Config config = Config.instance;
		return GizmoStyle.strokeAndFill(ARGB.color((float) config.opacity, color), (float) config.lineWidth,
			config.filled ? ARGB.color((float) config.opacity * 0.22F, color) : 0);
	}

	private static void mark(AABB bounds, GizmoStyle style) {
		var gizmo = Gizmos.cuboid(bounds.inflate(0.002), style);
		if (Config.instance.throughBlocks) {
			gizmo.setAlwaysOnTop();
		}
	}

	/** The brighter cube that glides from one target block to the next. */
	private static void updateTarget(float elapsed) {
		float follow = 1.0F - (float) Math.exp(-elapsed / GLIDE_MS);
		BlockPos target = Config.instance.breakEffects ? IceMiner.target() : null;
		targetAlpha += ((target != null ? 1.0F : 0.0F) - targetAlpha) * follow;
		if (target != null) {
			Vec3 corner = Vec3.atLowerCornerOf(target);
			targetCorner = targetCorner == null ? corner : targetCorner.lerp(corner, follow);
		} else if (targetAlpha < 0.02F) {
			targetCorner = null;
		}
	}

	private static void cube(Vec3 corner, float fillAlpha, float outlineAlpha) {
		int fill = ARGB.color(fillAlpha, FILL);
		int outline = ARGB.color(outlineAlpha, OUTLINE);
		Gizmos.addGizmo((primitives, alpha) -> {
			Vec3[] v = new Vec3[8];
			for (int i = 0; i < 8; i++) {
				v[i] = corner.add(i & 1, i >> 1 & 1, i >> 2 & 1);
			}
			face(primitives, v[0], v[1], v[3], v[2], fill);
			face(primitives, v[4], v[5], v[7], v[6], fill);
			face(primitives, v[0], v[1], v[5], v[4], fill);
			face(primitives, v[2], v[3], v[7], v[6], fill);
			face(primitives, v[0], v[2], v[6], v[4], fill);
			face(primitives, v[1], v[3], v[7], v[5], fill);
			for (int i = 0; i < 8; i++) {
				for (int axis = 1; axis < 8; axis <<= 1) {
					if ((i & axis) == 0) {
						primitives.addLine(v[i], v[i | axis], outline, OUTLINE_WIDTH);
					}
				}
			}
		});
	}

	/** Vanilla culls back faces here, so both windings are needed to see the far side of the cube. */
	static void face(GizmoPrimitives primitives, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
		primitives.addQuad(a, b, c, d, color);
		primitives.addQuad(d, c, b, a, color);
	}

	/** The same place on the screen but closer to the eye, so the ground can't hide what lies on it; shader packs draw lines without such a gap. */
	static Vec3 nearer(Vec3 point, Vec3 eye) {
		return point.lerp(eye, 0.015);
	}

	/** The top of the ground at a point, looked for around the height of the feet; that height where there is none. */
	static double ground(BlockGetter level, double x, double feet, double z) {
		boolean open = false;
		for (int up = 3; up >= -4; up--) {
			BlockPos pos = BlockPos.containing(x, feet + up, z);
			var shape = level.getBlockState(pos).getCollisionShape(level, pos);
			if (shape.isEmpty()) open = true;
			else if (open) return pos.getY() + shape.max(Direction.Axis.Y) + 0.02;
		}
		return feet;
	}

	/** The corners of a circle that lies on the ground and climbs its steps. */
	static List<Vec3> circle(BlockGetter level, Vec3 center, double radius, int segments, Vec3 eye) {
		List<Vec3> points = new ArrayList<>();
		Vec3 previous = null;
		for (int i = 0; i <= segments; i++) {
			double angle = Mth.TWO_PI * i / segments, x = center.x + Math.cos(angle) * radius, z = center.z + Math.sin(angle) * radius;
			Vec3 next = new Vec3(x, ground(level, x, center.y, z), z);
			// At a step the line goes straight up or down in front of the block.
			if (previous != null && previous.y < next.y) points.add(nearer(new Vec3(previous.x, next.y, previous.z), eye));
			if (previous != null && previous.y > next.y) points.add(nearer(new Vec3(x, previous.y, z), eye));
			points.add(nearer(next, eye));
			previous = next;
		}
		return points;
	}

	static void line(GizmoPrimitives primitives, List<Vec3> points, int color, float width) {
		for (int i = 1; i < points.size(); i++) primitives.addLine(points.get(i - 1), points.get(i), color, width);
	}
}
