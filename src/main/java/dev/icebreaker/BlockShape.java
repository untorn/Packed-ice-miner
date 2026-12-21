package dev.icebreaker;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The outside of a set of blocks, merged into as few sides and lines as possible. */
final class BlockShape {
	private static final int[][] AXES = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
	/** Keeps the sides from flickering against the blocks they lie on. */
	private static final double GAP = 0.002;

	private record Side(Vec3 a, Vec3 b, Vec3 c, Vec3 d, AABB bounds) {
	}

	private record Line(Vec3 a, Vec3 b, AABB bounds) {
	}

	private final LongOpenHashSet blocks;
	private final List<Side> sides = new ArrayList<>();
	private final List<Line> lines = new ArrayList<>();

	BlockShape(LongOpenHashSet blocks) {
		this.blocks = blocks;
		LongOpenHashSet[] edges = {new LongOpenHashSet(), new LongOpenHashSet(), new LongOpenHashSet()};
		for (int axis = 0; axis < 3; axis++) {
			int[] u = AXES[(axis + 1) % 3], v = AXES[(axis + 2) % 3];
			for (int step = -1; step <= 1; step += 2) {
				LongOpenHashSet open = new LongOpenHashSet();
				for (long pos : blocks) {
					if (blocks.contains(move(pos, AXES[axis], step))) continue;
					open.add(pos);
					long corner = step > 0 ? move(pos, AXES[axis], 1) : pos;
					edge(edges, (axis + 1) % 3, corner);
					edge(edges, (axis + 1) % 3, move(corner, v, 1));
					edge(edges, (axis + 2) % 3, corner);
					edge(edges, (axis + 2) % 3, move(corner, u, 1));
				}
				merge(open, AXES[axis], u, v, step);
			}
		}
		for (int axis = 0; axis < 3; axis++) {
			for (long pos : edges[axis].toLongArray()) {
				if (!edges[axis].contains(pos)) continue;
				long start = first(edges[axis], pos, AXES[axis]);
				int length = length(edges[axis], start, AXES[axis]);
				for (int i = 0; i < length; i++) edges[axis].remove(move(start, AXES[axis], i));
				Vec3 a = corner(start), b = a.add(scale(AXES[axis], length));
				lines.add(new Line(a, b, new AABB(a, b)));
			}
		}
	}

	int sides() {
		return sides.size();
	}

	int lines() {
		return lines.size();
	}

	void draw(GizmoPrimitives primitives, GizmoStyle style, float alpha, Frustum view) {
		if (style.hasFill()) {
			int fill = style.multipliedFill(alpha);
			for (Side side : sides) {
				if (view.isVisible(side.bounds)) primitives.addQuad(side.a, side.b, side.c, side.d, fill);
			}
		}
		int stroke = style.multipliedStroke(alpha);
		for (Line line : lines) {
			if (view.isVisible(line.bounds)) primitives.addLine(line.a, line.b, stroke, style.strokeWidth());
		}
	}

	/** Adds the edge that starts at this corner, unless the blocks around it form a flat surface there. */
	private void edge(LongOpenHashSet[] edges, int axis, long corner) {
		int[] u = AXES[(axis + 1) % 3], v = AXES[(axis + 2) % 3];
		boolean here = blocks.contains(corner), left = blocks.contains(move(corner, u, -1));
		boolean below = blocks.contains(move(corner, v, -1)), across = blocks.contains(move(move(corner, u, -1), v, -1));
		if ((here != left || below != across) && (here != below || left != across)) edges[axis].add(corner);
	}

	private void merge(LongOpenHashSet open, int[] axis, int[] u, int[] v, int step) {
		for (long pos : open.toLongArray()) {
			if (!open.contains(pos)) continue;
			long start = first(open, pos, u);
			int width = length(open, start, u), height = 1;
			while (row(open, move(start, v, -1), u, width)) {
				start = move(start, v, -1);
				height++;
			}
			while (row(open, move(start, v, height), u, width)) height++;
			for (int i = 0; i < width; i++) {
				for (int j = 0; j < height; j++) open.remove(move(move(start, u, i), v, j));
			}
			Vec3 a = corner(start).add(scale(axis, step > 0 ? 1 + GAP : -GAP));
			Vec3 b = a.add(scale(u, width)), c = b.add(scale(v, height)), d = a.add(scale(v, height));
			sides.add(step > 0 ? new Side(a, b, c, d, new AABB(a, c)) : new Side(a, d, c, b, new AABB(a, c)));
		}
	}

	private static long first(LongOpenHashSet set, long pos, int[] axis) {
		while (set.contains(move(pos, axis, -1))) pos = move(pos, axis, -1);
		return pos;
	}

	private static int length(LongOpenHashSet set, long start, int[] axis) {
		int length = 1;
		while (set.contains(move(start, axis, length))) length++;
		return length;
	}

	private static boolean row(LongOpenHashSet set, long start, int[] axis, int length) {
		for (int i = 0; i < length; i++) {
			if (!set.contains(move(start, axis, i))) return false;
		}
		return true;
	}

	private static long move(long pos, int[] axis, int steps) {
		return BlockPos.offset(pos, axis[0] * steps, axis[1] * steps, axis[2] * steps);
	}

	private static Vec3 corner(long pos) {
		return new Vec3(BlockPos.getX(pos), BlockPos.getY(pos), BlockPos.getZ(pos));
	}

	private static Vec3 scale(int[] axis, double length) {
		return new Vec3(axis[0] * length, axis[1] * length, axis[2] * length);
	}
}
