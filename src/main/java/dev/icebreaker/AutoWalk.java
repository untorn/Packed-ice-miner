package dev.icebreaker;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public final class AutoWalk {
	private static final ArrayDeque<Vec3> route = new ArrayDeque<>();
	private static final Map<BlockPos, Integer> deferred = new HashMap<>();
	private static final Map<BlockPos, Integer> blocked = new HashMap<>();
	private static LocalPlayer owner;
	private static BlockPos target;
	private static Search search;
	private static Input movement = Input.EMPTY;
	private static IceMiner.Aim previous, turn;
	private static String status = "Off";
	private static int retry, stalled, attempts;
	private static double bestDistance;

	private AutoWalk() {
	}

	public static String status() {
		return status;
	}

	public static boolean running() {
		return Config.instance.autoWalk && IceMiner.isEnabled() && owner != null;
	}

	public static boolean steering() {
		return running() && (search != null || !route.isEmpty());
	}

	static java.util.Set<BlockPos> unreachable() {
		return deferred.keySet();
	}

	public static List<Vec3> path() {
		return steering() ? List.copyOf(route) : List.of();
	}

	static BlockPos destination() {
		return running() && !route.isEmpty() ? target : null;
	}

	public static void stop() {
		owner = null;
		deferred.clear();
		blocked.clear();
		retry = 0;
		reset("Off");
	}

	private static void reset(String message) {
		route.clear();
		search = null;
		target = null;
		previous = turn = null;
		movement = Input.EMPTY;
		status = message;
		stalled = attempts = 0;
		bestDistance = Double.MAX_VALUE;
	}

	private static boolean manual(Options keys) {
		return keys.keyUp.isDown() || keys.keyDown.isDown() || keys.keyLeft.isDown() || keys.keyRight.isDown()
			|| keys.keyJump.isDown() || keys.keyShift.isDown() || keys.keySprint.isDown();
	}

	public static Input input(Input original) {
		if (!running()) {
			return original;
		}
		if (original.forward() || original.backward() || original.left() || original.right() || original.jump() || original.shift() || original.sprint()) {
			IceMiner.setEnabled(Minecraft.getInstance(), false);
			return original;
		}
		return movement;
	}

	public static void camera(Minecraft mc) {
		if (turn == null || !steering() || mc.player != owner || mc.gui.screen() != null || manual(mc.options)) {
			return;
		}
		float t = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		owner.setYRot(previous.yawTowards(turn, t));
		owner.setXRot(previous.pitchTowards(turn, t));
	}

	static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (!Config.instance.autoWalk || !IceMiner.isEnabled() || player == null || mc.level == null) {
			if (owner != null) {
				stop();
			}
			return;
		}
		if ((owner != null && owner != player) || !player.isAlive() || player.isSpectator()) {
			IceMiner.setEnabled(mc, false);
			return;
		}
		owner = player;
		movement = Input.EMPTY;
		if (Support.busy() || mc.gui.screen() != null || mc.isPaused() || Freecam.active() || FreeLook.movesPlayer()
			|| player.isUsingItem() || player.isPassenger() || player.getAbilities().flying) {
			reset("Paused");
			return;
		}
		if (manual(mc.options)) {
			IceMiner.setEnabled(mc, false);
			return;
		}
		deferred.entrySet().removeIf(e -> e.getValue() <= player.tickCount || !Survey.extras().contains(e.getKey()));
		if (IceMiner.hasTarget()) {
			reset("Mining");
			return;
		}
		if (!Survey.ready()) {
			reset(Survey.pending() ? "Scanning" : "No schematic");
			return;
		}
		if (target != null && (!Survey.extras().contains(target) || !IceMiner.shouldMine(mc, target))) {
			reset("Checking");
		}
		if (target == null) {
			if (!player.onGround() || player.tickCount < retry) {
				return;
			}
			int tick = player.tickCount;
			blocked.values().removeIf(expiry -> expiry <= tick);
			double nearest = Double.MAX_VALUE;
			for (BlockPos pos : Survey.matching()) {
				double distance = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
				distance += WorkArea.priority(pos) * 1000000.0;
				if (distance < nearest && !deferred.containsKey(pos) && IceMiner.shouldMine(mc, pos)) {
					nearest = distance;
					target = pos;
				}
			}
			if (target == null) {
				status = Survey.pending() ? "Waiting for chunks" : Survey.extras().isEmpty() ? "Clean" : deferred.isEmpty() ? "Filtered" : "No safe route";
				retry = tick + 10;
				return;
			}
		}
		if (player.onGround() && reachable(mc, player.getEyePosition())) {
			if (steering()) {
				route.clear();
				search = null;
				previous = turn = null;
			}
			status = "In reach";
			return;
		}
		if (route.isEmpty()) {
			if (!player.onGround()) {
				return;
			}
			if (search == null) {
				search = new Search(player.position());
			}
			status = "Planning";
			if (!search.advance(mc)) {
				return;
			}
			search = null;
			if (route.isEmpty()) {
				deferred.put(target, player.tickCount + Config.instance.retrySeconds * 20);
				reset("No safe route");
				return;
			}
		}
		follow(mc);
	}

	private static boolean reachable(Minecraft mc, Vec3 eye) {
		double range = owner.blockInteractionRange();
		return new AABB(target).distanceToSqr(eye) < range * range && IceMiner.visiblePoint(mc, eye, target) != null;
	}

	private static void follow(Minecraft mc) {
		Vec3 pos = owner.position();
		Config config = Config.instance;
		while (route.size() > 1 && pos.distanceToSqr(route.getFirst()) < 0.40) {
			route.removeFirst();
			bestDistance = Double.MAX_VALUE;
			stalled = 0;
		}
		if (config.smoothPath && owner.onGround() && stalled < 15) {
			Vec3 shortcut = null;
			for (Vec3 point : route) {
				if (point.distanceToSqr(pos) > 9 || Math.abs(point.y - pos.y) > 0.01 || !clearLine(mc, pos, point)) break;
				shortcut = point;
			}
			if (shortcut != null && shortcut != route.getFirst()) {
				while (route.getFirst() != shortcut) route.removeFirst();
				bestDistance = Double.MAX_VALUE;
				stalled = 0;
			}
		}
		Vec3 next = route.getFirst();
		double distance = next.distanceTo(pos);
		if (distance < bestDistance - 0.05) {
			bestDistance = distance;
			stalled = 0;
		}
		if (++stalled > 28 || distance > 3.6 || !safe(mc, next)
			|| owner.onGround() && distance > 1.6 && Math.abs(pos.y - next.y) < 0.01 && !clearLine(mc, pos, next)) {
			blocked.put(BlockPos.containing(next), owner.tickCount + 60);
			route.clear();
			turn = null;
			stalled = 0;
			bestDistance = Double.MAX_VALUE;
			if (++attempts >= config.routeRetries) {
				deferred.put(target, owner.tickCount + config.retrySeconds * 20);
				reset("Trying another block");
			} else {
				status = "Rerouting";
			}
			return;
		}

		Vec3 ahead = next;
		double look = config.walkStyle == 2 ? 1.4 : config.walkStyle == 1 ? 3.5 : 2.6;
		for (Vec3 waypoint : route) {
			if (waypoint.distanceToSqr(pos) > look * look || Math.abs(waypoint.y - pos.y) > 0.01 || !clearLine(mc, pos, waypoint)) {
				break;
			}
			ahead = waypoint;
		}
		Vec3 heading = ahead.subtract(pos);
		float yaw = (float) Math.toDegrees(Math.atan2(-heading.x, heading.z));
		float pitch = (float) Math.clamp(11 - (next.y - pos.y) * 12, -18, 35);
		if (turn == null) {
			turn = new IceMiner.Aim(owner.getYRot(), owner.getXRot(), 0, 0);
		}
		previous = turn;
		float delta = Mth.wrapDegrees(yaw - turn.yaw());
		float maxTurn = (float) (35 - 2.3 * config.turnSmooth);
		int ticks = Math.max(2, Mth.ceil(Math.abs(delta) / maxTurn + config.cameraSmooth * 0.4));
		turn = previous.step(new Vec2(pitch, yaw), ticks);
		owner.setYRot(turn.yaw());
		owner.setXRot(turn.pitch());
		boolean straight = Math.abs(Mth.wrapDegrees(yaw - turn.yaw())) < (config.walkStyle == 2 ? 14 : 25);
		boolean rise = next.y - pos.y > 0.6;
		BlockPos support = BlockPos.containing(next.add(0, -0.01, 0));
		boolean stairs = mc.level.getBlockState(support).is(BlockTags.STAIRS);
		boolean jump = owner.onGround() && straight && rise && (!stairs || owner.horizontalCollision) && heading.horizontalDistance() < 1.6;
		boolean cautious = config.walkStyle == 2 && !rise && next.y >= pos.y && route.size() <= 2;
		boolean sprint = config.sprint && straight && !cautious && next.y >= pos.y - 0.1
			&& (route.size() > 2 || config.smoothPath && distance > 1.8) && Math.abs(delta) < 15 && (!rise || jump || stairs);
		movement = new Input(straight, false, false, false, jump, cautious, sprint);
		status = jump ? "Jumping" : !straight ? "Turning" : owner.isSprinting() ? "Sprinting" : "Walking";
	}

	private static boolean clearLine(Minecraft mc, Vec3 from, Vec3 to) {
		int samples = Mth.ceil(from.distanceTo(to) * 3);
		for (int i = 1; i <= samples; i++) {
			if (!safe(mc, from.lerp(to, (double) i / samples))) {
				return false;
			}
		}
		return true;
	}

	private static boolean hazard(BlockState state) {
		return !state.getFluidState().isEmpty() || state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK)
			|| state.is(Blocks.CACTUS) || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)
			|| state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE);
	}

	private static AABB body(Vec3 point) {
		return new AABB(point.x - 0.30, point.y + 0.001, point.z - 0.30, point.x + 0.30, point.y + 1.8, point.z + 0.30);
	}

	private static boolean safe(Minecraft mc, Vec3 point) {
		BlockPos feet = BlockPos.containing(point);
		if (!mc.level.getChunkSource().hasChunk(feet.getX() >> 4, feet.getZ() >> 4) || blocked.containsKey(feet) || hazard(mc.level.getBlockState(feet))
			|| hazard(mc.level.getBlockState(feet.above())) || hazard(mc.level.getBlockState(BlockPos.containing(point.add(0, -0.01, 0))))) {
			return false;
		}
		return mc.level.noCollision(owner, body(point)) && !mc.level.noBlockCollision(owner, body(point).move(0, -0.08, 0));
	}

	private static Vec3 landing(Minecraft mc, Vec3 from, int dx, int dz) {
		double x = Mth.floor(from.x) + dx + 0.5;
		double z = Mth.floor(from.z) + dz + 0.5;
		BlockPos floor = BlockPos.containing(x, from.y + 1.125, z);
		if (!mc.level.getChunkSource().hasChunk(floor.getX() >> 4, floor.getZ() >> 4)) {
			return null;
		}
		int drop = Config.instance.noDrops ? 0 : Config.instance.walkStyle == 2 ? 1 : 3;
		for (int i = 0; i <= drop + 2; i++, floor = floor.below()) {
			BlockState state = mc.level.getBlockState(floor);
			if (hazard(state)) {
				return null;
			}
			var shape = state.getCollisionShape(mc.level, floor);
			if (shape.isEmpty()) {
				continue;
			}
			double y = floor.getY() + shape.max(Direction.Axis.Y);
			double rise = y - from.y;
			if (rise > 1.125 || rise < -drop || dx != 0 && dz != 0 && Math.abs(rise) > 0.6) {
				return null;
			}
			Vec3 to = new Vec3(x, y, z);
			if (!safe(mc, to)) {
				return null;
			}
			double high = Math.max(y, from.y);
			AABB passage = body(from).move(0, high - from.y, 0).minmax(body(to).move(0, high - y, 0));
			if (rise > 0.6) {
				passage = passage.expandTowards(0, Math.max(0, 1.26 - rise), 0);
			}
			if (!mc.level.noBlockCollision(owner, passage)) {
				return null;
			}
			if (dx != 0 && dz != 0 && (!safe(mc, new Vec3(from.x, from.y, z)) || !safe(mc, new Vec3(x, from.y, from.z)))) {
				return null;
			}
			return to;
		}
		return null;
	}

	private record Node(Vec3 position, Node previous, double cost, double score) {
	}

	private static final class Search {
		private final PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::score));
		private final Map<Vec3, Double> cost = new HashMap<>();
		private final Vec3 start;
		private boolean levelOnly = true;
		private int expanded;

		Search(Vec3 start) {
			this.start = start;
			begin();
		}

		private void begin() {
			open.clear();
			cost.clear();
			open.add(new Node(start, null, 0, 0));
			cost.put(start, 0.0);
		}

		boolean advance(Minecraft mc) {
			Vec3 goal = Vec3.atCenterOf(target);
			for (int i = 0; i < 96; i++) {
				if (levelOnly && (open.isEmpty() || expanded >= 384)) {
					levelOnly = false;
					begin();
				}
				if (open.isEmpty() || expanded >= 4096) {
					return true;
				}
				Node node = open.remove();
				Vec3 current = node.position;
				if (node.cost > cost.get(current)) {
					continue;
				}
				expanded++;
				if (node.previous != null && reachable(mc, current.add(0, owner.getEyeHeight(), 0))) {
					for (; node.previous != null; node = node.previous) {
						route.addFirst(node.position);
					}
					return true;
				}
				for (int dx = -1; dx <= 1; dx++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (dx == 0 && dz == 0) {
							continue;
						}
						Vec3 next = landing(mc, current, dx, dz);
						if (next == null || levelOnly && Math.abs(next.y - start.y) > 0.01) {
							continue;
						}
						double length = node.cost + current.distanceTo(next) + Math.abs(current.y - next.y) * (next.y < current.y ? 6.0 : 1.5);
						if (node.previous != null && current.subtract(node.previous.position).normalize().dot(next.subtract(current).normalize()) < 0.99) {
							length += Config.instance.smoothPath ? 0.55 : 0.22;
						}
						if (length >= cost.getOrDefault(next, Double.MAX_VALUE)) {
							continue;
						}
						cost.put(next, length);
						open.add(new Node(next, node, length, length + next.distanceTo(goal)));
					}
				}
			}
			return false;
		}
	}
}
