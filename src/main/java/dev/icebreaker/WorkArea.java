package dev.icebreaker;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class WorkArea {
	static BlockPos first, second;
	static BoundingBox box;
	private static Integer layer;
	private static BlockPos focus;
	private static int remaining, guarded;
	private static boolean hasNonIce;

	private WorkArea() {
	}

	static String corner(boolean start) {
		BlockPos pos = start ? first : second;
		return pos == null ? "Unset" : pos.toShortString();
	}

	/** Where the player or the free camera looks. */
	static Vec3 look(Minecraft mc) {
		return Freecam.active() ? Vec3.directionFromRotation(Freecam.pitch(), Freecam.yaw()) : mc.player.getLookAngle();
	}

	/** The block the player or the free camera looks at, or null. */
	static BlockHitResult aim(Minecraft mc) {
		if (mc.player == null || mc.level == null) return null;
		Vec3 eye = Freecam.active() ? mc.gameRenderer.getMainCamera().position() : mc.player.getEyePosition();
		var hit = mc.level.clip(new ClipContext(eye, eye.add(look(mc).scale(128)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
		return hit.getType() == HitResult.Type.BLOCK ? hit : null;
	}

	private static BlockPos target(Minecraft mc) {
		if (mc.player == null || mc.level == null) return null;
		var hit = aim(mc);
		if (hit != null) return hit.getBlockPos();
		Hud.notify("Look at a block within 128 blocks", Hud.WARN);
		return null;
	}

	static void copyCoords(Minecraft mc) {
		BlockPos at = target(mc);
		if (at == null) return;
		String coords = at.getX() + " " + at.getY() + " " + at.getZ();
		mc.keyboardHandler.setClipboard(coords);
		Hud.notify("Copied " + coords, Hud.ON);
	}

	static void select(Minecraft mc, boolean start) {
		BlockPos at = target(mc);
		if (at != null && set(mc, start ? at : first, start ? second : at)) Hud.notify((start ? "A " : "B ") + corner(start), Hud.ON);
	}

	static boolean set(Minecraft mc, BlockPos a, BlockPos b) {
		if (IceMiner.isEnabled()) IceMiner.setEnabled(mc, false);
		first = a;
		second = b;
		box = first == null || second == null ? null : BoundingBox.fromCorners(first, second);
		if (box != null && (long) box.getXSpan() * box.getYSpan() * box.getZSpan() > 1000000) {
			box = null;
			Hud.notify("Area exceeds 1 million blocks", Hud.WARN);
			return false;
		}
		return true;
	}

	static void clear() {
		first = second = focus = null;
		box = null;
		layer = null;
		hasNonIce = false;
		remaining = guarded = 0;
	}

	static int remaining() {
		return remaining;
	}

	static int unreachable() {
		return AutoWalk.unreachable().size();
	}

	static String status() {
		if (Config.instance.areaMiner && box == null) return "Select corners";
		if (Survey.pending()) return Survey.ready() ? "Partial scan" : "Scanning";
		if (Config.instance.layerMining && !Survey.ready()) return "Select area";
		if (remaining == 0 && guarded > 0) return "Fluid guard " + guarded;
		if (layer != null && Config.instance.layerMining) return "Layer " + layer;
		return IceMiner.hasTarget() ? "Mining" : AutoWalk.running() ? AutoWalk.status() : "Idle";
	}

	static boolean guarded(Minecraft mc, BlockPos pos) {
		if (!Config.instance.fluidGuard) return false;
		var state = mc.level.getBlockState(pos);
		if (state.is(Blocks.ICE) || !state.getFluidState().isEmpty()) return true;
		for (Direction side : Direction.values()) {
			if (side == Direction.DOWN) continue;
			BlockPos neighbor = pos.relative(side);
			if (!mc.level.hasChunkAt(neighbor) || !mc.level.getBlockState(neighbor).getFluidState().isEmpty()) return true;
		}
		return false;
	}

	static boolean accepts(Minecraft mc, BlockPos pos) {
		Config c = Config.instance;
		if (c.areaMiner && (box == null || !box.isInside(pos))) return false;
		if (c.layerMining && (!Survey.ready() || Survey.pending() || layer == null || pos.getY() != layer)) return false;
		if (c.iceLast && mc.level.getBlockState(pos).is(Blocks.ICE)
				&& (Survey.pending() || hasNonIce && Survey.extras().contains(pos))) return false;
		return !guarded(mc, pos);
	}

	static int priority(BlockPos pos) {
		return !Config.instance.smartCleanup || focus == null || sameSection(pos, focus) ? 0 : 1;
	}

	private static boolean sameSection(BlockPos a, BlockPos b) {
		int size = Config.instance.sectionSize;
		return Math.floorDiv(a.getX(), size) == Math.floorDiv(b.getX(), size)
			&& Math.floorDiv(a.getZ(), size) == Math.floorDiv(b.getZ(), size);
	}

	static void update(Minecraft mc) {
		Config c = Config.instance;
		remaining = guarded = 0;
		layer = null;
		hasNonIce = false;
		BlockPos old = focus;
		focus = null;
		if (!IceMiner.isEnabled() || !Survey.ready() || !(c.layerMining || c.smartCleanup || c.iceLast || c.hudDiagnostics || c.hudEta)) return;
		double best = Double.MAX_VALUE;
		for (BlockPos pos : Survey.matching()) {
			if (!mc.level.hasChunkAt(pos) || !IceMiner.eligible(mc, pos)) continue;
			if (guarded(mc, pos)) {
				guarded++;
				continue;
			}
			remaining++;
			if (AutoWalk.unreachable().contains(pos)) continue;
			if (c.layerMining) {
				if (layer == null || (c.bottomUp ? pos.getY() < layer : pos.getY() > layer)) {
					layer = pos.getY();
					hasNonIce = false;
					best = Double.MAX_VALUE;
					focus = null;
				}
				if (pos.getY() != layer) continue;
			}
			if (!mc.level.getBlockState(pos).is(Blocks.ICE)) hasNonIce = true;
			if (!c.smartCleanup) continue;
			double score = pos.distToCenterSqr(mc.player.position());
			if (old != null && sameSection(old, pos)) score -= 1000000;
			if (score < best) {
				best = score;
				focus = pos;
			}
		}
	}
}
