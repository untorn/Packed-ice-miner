package dev.icebreaker;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.icebreaker.mixin.MultiPlayerGameModeAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public final class IceMiner {
	private static final float DEGREES_PER_TRAVEL_TICK = 45.0F;
	/** Goal jumps above this many degrees per tick get eased again, even after lock-on. */
	private static final float MAX_LOCKED_TURN = 22.0F;
	private static final float ARC_MIN_DEGREES = 30.0F;
	private static final float ARC = 0.06F;
	private static final double MOVING_SPEED = 0.01;
	private static final int SAFE_FALL = 3;
	private static final int RESTORED_WITHIN_TICKS = 20;
	private static final int MAX_REFUSALS = 3;
	private static final int REFUSED_PAUSE_TICKS = 200;
	private static final int TOOL_SYNC_TICKS = 10;
	
	private static final double[] FACE_OFFSETS = {0, -0.499, 0.499, -0.25, 0.25, -0.375, 0.375, -0.125, 0.125};

	private static boolean enabled;
	private static boolean aiming;
	private static BlockPos mining;
	/** This tick's dig relies on the aim, so the aim goes out even if the player starts to move before the look is sent. */
	private static boolean dug;
	private static int toolWait;
	private static boolean breaking;
	private static int blocksMined;
	private static long activeTicks;
	private static final LinkedHashMap<Block, Integer> HISTORY = new LinkedHashMap<>();
	private static final Map<BlockPos, Block> UNCONFIRMED = new HashMap<>();
	private static LocalPlayer owner;
	private static int lastHurt;
	private static BlockPos target;
	private static Vec3 aimPoint;
	private static Aim aim = new Aim(0, 0, 0, 0);
	private static Aim prevAim = aim;
	private static Aim shownAim = aim;
	private static float bodyYaw, prevBodyYaw;
	private static float drift;
	/** This tick starts a sprint jump, whose boost follows the sent yaw: the look is sent instead, so it goes where the camera points. */
	private static boolean jumpingOff;
	private static int travelTicks;
	private static final Map<BlockPos, Broken> BROKEN = new HashMap<>();

	private IceMiner() {
	}

	public static boolean isEnabled() {
		return enabled;
	}

	static boolean emptyWhitelist() {
		Config config = Config.instance;
		return requiresList() && config.whitelist.isEmpty();
	}

	private static void stop(String reason) {
		enabled = false;
		AutoWalk.stop();
		Hud.notify("Miner off: " + reason, Hud.WARN);
	}

	private static void stopForEmptyWhitelist() {
		stop("add a block to Allow in Block Rules");
	}

	/** Why it is not safe to keep mining, or null. */
	private static String danger(LocalPlayer player) {
		Config config = Config.instance;
		DamageSource source = player.hurtTime > lastHurt ? player.getLastDamageSource() : null;
		// Falls and fire have no attacker; your own pearls and explosions name you.
		if (config.stopAttacked && source != null && source.getEntity() != null && source.getEntity() != player) return "you were attacked";
		if (config.stopLowHealth && player.getHealth() <= config.stopHearts * 2) return "low health";
		return config.stopFull && player.getInventory().getFreeSlot() < 0 ? "inventory full" : null;
	}

	public static void setEnabled(Minecraft mc, boolean value) {
		if (value && emptyWhitelist()) {
			stopForEmptyWhitelist();
			return;
		}
		enabled = value && mc.player != null && mc.gameMode != null && mc.level != null && (schematicMode() || equipTool(mc, Blocks.PACKED_ICE.defaultBlockState()));
		if (!enabled) {
			AutoWalk.stop();
		}
		if (mc.player != null && enabled == value) {
			Hud.notify("Packed Ice Miner " + (enabled ? "enabled" : "disabled"), enabled ? Hud.ON : Hud.OFF);
		}
	}

	public static boolean hasTarget() {
		return target != null;
	}

	public static int blocksMined() {
		return blocksMined;
	}

	public static void resetStats() {
		blocksMined = 0;
		activeTicks = 0;
		HISTORY.clear();
		UNCONFIRMED.clear();
	}

	static Map<Block, Integer> history() {
		return HISTORY.reversed();
	}

	static int perMinute() {
		return (int) (blocksMined * 1200L / Math.max(20L, activeTicks));
	}

	public static BlockPos target() {
		return target;
	}

	public static boolean isBreaking() {
		return breaking;
	}

	public static boolean isAiming() {
		return aiming;
	}

	public static boolean silent() {
		return Config.instance.silentAim && !Config.instance.autoWalk;
	}

	public static boolean useSilentAim() {
		return aiming && !jumpingOff && !Freecam.active() && !FreeLook.movesPlayer() && silent() && (dug || !movingStops(Minecraft.getInstance()));
	}

	public static float cameraYaw(float partial) {
		return prevAim.yawTowards(aim, partial);
	}

	public static float cameraPitch(float partial) {
		return prevAim.pitchTowards(aim, partial);
	}

	public static float sentYaw() {
		return aim.yaw;
	}

	public static float sentPitch() {
		return aim.pitch;
	}

	/** One tick behind the sent aim, because the rendered player position is too. */
	public static float yaw(float partial) {
		return shownAim.yawTowards(prevAim, partial);
	}

	public static float pitch(float partial) {
		return shownAim.pitchTowards(prevAim, partial);
	}

	public static float bodyYaw(float partial) {
		return Mth.lerp(partial, prevBodyYaw, bodyYaw);
	}

	static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player != owner) {
			if (owner != null) {
				enabled = false;
				AutoWalk.stop();
			}
			owner = player;
			resetStats();
			BreakVisuals.clear();
			aiming = false;
			mining = null;
			target = null;
			aimPoint = null;
			BROKEN.clear();
		}
		if (player == null || mc.level == null || mc.gameMode == null) {
			enabled = false;
			return;
		}
		if (mc.isPaused()) {
			return;
		}

		if (enabled && mc.screen == null && emptyWhitelist()) {
			stopForEmptyWhitelist();
		}
		String danger = enabled ? danger(player) : null;
		if (danger != null) {
			stop(danger);
		}
		lastHurt = player.hurtTime;
		if (isWorking(mc)) {
			activeTicks++;
		}
		UNCONFIRMED.entrySet().removeIf(entry -> {
			Broken last = BROKEN.get(entry.getKey());
			if (last == null || player.tickCount - last.tick > RESTORED_WITHIN_TICKS) {
				return true;
			}
			if (mc.level.getBlockState(entry.getKey()).is(entry.getValue())) {
				blocksMined--;
				HISTORY.computeIfPresent(entry.getValue(), (block, n) -> n == 1 ? null : n - 1);
				return true;
			}
			return false;
		});

		if (!aiming || jumpingOff) {
			aim = prevAim = new Aim(player.getYRot(), player.getXRot(), 0, 0);
			bodyYaw = player.yBodyRot;
			travelTicks = 0;
		}
		shownAim = prevAim;
		prevAim = aim;
		prevBodyYaw = bodyYaw;

		boolean moving = movingStops(mc);
		boolean working = isWorking(mc) && !moving && !AutoWalk.steering();
		if (working && target != null && deferIce(mc, target)) {
			target = null;
		}

		Vec3 eye = player.getEyePosition();
		BlockPos oldTarget = target;
		Vec3 oldPoint = aimPoint;
		if (!working || !enabled || !findTarget(mc, eye)) {
			target = null;
			aimPoint = null;
		}

		if (target != null) {
			aiming = true;
			moveAim(rotationTo(eye, aimPoint), !aimPoint.equals(oldPoint));
		} else if (aiming && !silent()) {
			aiming = false;
		} else if (aiming) {
			Vec2 goal = new Vec2(player.getXRot(), player.getYRot());
			if (moving || Freecam.active() || FreeLook.movesPlayer() || oldTarget == null && distance(goal) < 0.5F) {
				aiming = false;
			} else {
				moveAim(goal, oldTarget != null);
			}
		}
	}

	/** Runs before the position goes out, like a vanilla click. After it, the server sees the dig out of order. */
	static void dig(Minecraft mc) {
		if (owner == null || mc.player != owner || mc.level == null || mc.gameMode == null || mc.isPaused()) {
			return;
		}
		if (mining != null && !mining.equals(target)) {
			mc.gameMode.stopDestroyBlock();
			mining = null;
		}
		dug = false;
		LocalPlayer player = mc.player;
		jumpingOff = moveFix() && mc.options.keyUp.isDown() && !mc.options.keyDown.isDown() && mc.options.keyJump.isDown()
			&& player.onGround() && (mc.options.keySprint.isDown() || player.isSprinting());
		if (target == null || jumpingOff || !isWorking(mc) || movingStops(mc) || AutoWalk.steering()) {
			return;
		}
		if (!silent()) {
			player.setYRot(aim.yaw);
			player.setXRot(aim.pitch);
		}
		if (shouldMine(mc, target) && equipTool(mc, mc.level.getBlockState(target)) && toolReady(mc)) {
			mine(mc);
		}
	}

	private static boolean isWorking(Minecraft mc) {
		LocalPlayer player = mc.player;
		return enabled && !Support.busy() && player != null && mc.gameMode != null && mc.level != null && !Freecam.active() && !FreeLook.movesPlayer() && mc.screen == null && player.isAlive() && !player.isSpectator() && !player.isUsingItem();
	}

	public static boolean isMoving(Minecraft mc) {
		LocalPlayer player = mc.player;
		Input keys = player.input.keyPresses;
		return mc.options.keyUp.isDown() || mc.options.keyDown.isDown() || mc.options.keyLeft.isDown()
			|| mc.options.keyRight.isDown() || mc.options.keyJump.isDown()
			|| keys.forward() || keys.backward() || keys.left() || keys.right() || keys.jump() || !player.onGround()
			|| Mth.lengthSquared(player.getX() - player.xo, player.getZ() - player.zo) > MOVING_SPEED * MOVING_SPEED;
	}

	private static boolean moveFix() {
		return Config.instance.moveFix && silent();
	}

	/** Without Move Fix, any movement releases the aim. Swimming, gliding and riding steer by the look itself, so they always do. */
	private static boolean movingStops(Minecraft mc) {
		LocalPlayer player = mc.player;
		return isMoving(mc) && (!moveFix() || player.isSwimming() || player.isFallFlying() || player.isPassenger());
	}

	/** The yaw that walking and jumping push along: with Move Fix the one the server gets, like in vanilla. */
	public static float moveYaw(Object entity, float original) {
		return moveFix() && entity == Minecraft.getInstance().player && useSilentAim() ? aim.yaw : original;
	}

	/** Presses the keys that, seen from the sent yaw, still walk where the camera points. */
	public static Input moveInput(Input keys) {
		int forward = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0);
		int right = (keys.right() ? 1 : 0) - (keys.left() ? 1 : 0);
		LocalPlayer player = Minecraft.getInstance().player;
		if (!moveFix() || !useSilentAim() || forward == 0 && right == 0) {
			drift = 0;
			return keys;
		}
		// Keys only reach every 45 degrees. The rest carries over to the next tick, so the path stays straight.
		float wanted = Mth.wrapDegrees(player.getYRot() - aim.yaw + (float) (Mth.atan2(right, forward) * Mth.RAD_TO_DEG) + drift);
		int step = Math.round(wanted / 45);
		drift = wanted - step * 45;
		int side = Math.abs(step);
		return new Input(side <= 1, side >= 3, step < 0 && side < 4, step > 0 && side < 4, keys.jump(), keys.shift(), keys.sprint());
	}

	/** While the player moves, only holds the attack key on ice under the real crosshair. Vanilla does the rest. */
	public static void continueAttack(Minecraft mc, boolean attacking, Operation<Void> vanilla) {
		// Vanilla aborts the current block every tick the attack key is up.
		boolean moving = mc.player != null && movingStops(mc);
		if (hasTarget() && !moving && isWorking(mc)) {
			return;
		}
		if (moving && aiming) {
			aiming = false;
			target = null;
			aimPoint = null;
			mining = null;
		}
		if (!isWorking(mc) || AutoWalk.steering() || !moving || !(mc.hitResult instanceof BlockHitResult hit)
			|| hit.getType() != HitResult.Type.BLOCK || !shouldMine(mc, hit.getBlockPos())
			|| deferIce(mc, hit.getBlockPos()) || !equipTool(mc, mc.level.getBlockState(hit.getBlockPos()))) {
			vanilla.call(attacking);
			return;
		}
		BlockPos pos = hit.getBlockPos();
		Block before = mc.level.getBlockState(pos).getBlock();
		breaking = Config.instance.breakEffects;
		vanilla.call(toolReady(mc));
		breaking = false;
		countIfBroken(mc, pos, before);
	}

	private static void countIfBroken(Minecraft mc, BlockPos pos, Block before) {
		if (!mc.level.getBlockState(pos).is(before)) {
			blocksMined++;
			HISTORY.merge(before, 1, Integer::sum);
			HISTORY.putLast(before, HISTORY.get(before));
			UNCONFIRMED.put(pos.immutable(), before);
			Survey.forget(pos);
			rememberBroken(pos);
			BreakVisuals.onBroken(pos);
		}
	}

	/** Mines only what the aim that goes out this tick is really pointing at, like a held mouse button. */
	private static void mine(Minecraft mc) {
		Vec3 eye = mc.player.getEyePosition();
		Vec3 direction = mc.player.calculateViewVector(aim.pitch, aim.yaw);
		Vec3 end = eye.add(direction.scale(mc.player.blockInteractionRange()));
		BlockHitResult hit = clip(mc, eye, end);
		if (hit.getType() != HitResult.Type.BLOCK) {
			return;
		}
		BlockPos pos = hit.getBlockPos();
		// Vanilla only counts this delay down while attacking a block, so count it during the turn as well.
		boolean waiting = ((MultiPlayerGameModeAccessor) mc.gameMode).packedIceMiner$destroyDelay() > 0;
		if (!waiting) {
			if (!shouldMine(mc, pos)) {
				return;
			}
			// Blocks crossed on the way are only worth mining if they break at once.
			if (!pos.equals(target)
				&& (Config.instance.autoWalk || schematicMode() || mc.gameMode.isDestroying() || isUnderfoot(mc, pos) || mc.level.getBlockState(pos).getDestroyProgress(mc.player, mc.level, pos) < 1.0F)) {
				return;
			}
		}
		Block before = mc.level.getBlockState(pos).getBlock();
		mining = target;
		dug = true;
		breaking = Config.instance.breakEffects;
		boolean swing = waiting || mc.gameMode.isDestroying()
			? mc.gameMode.continueDestroyBlock(pos, hit.getDirection())
			: mc.gameMode.startDestroyBlock(pos, hit.getDirection());
		breaking = false;
		if (swing) {
			mc.player.swing(InteractionHand.MAIN_HAND);
		}
		if (!waiting) {
			countIfBroken(mc, pos, before);
		}
	}

	private static void rememberBroken(BlockPos pos) {
		int now = owner.tickCount;
		BROKEN.values().removeIf(broken -> now - broken.tick > REFUSED_PAUSE_TICKS);
		Broken last = BROKEN.get(pos);
		boolean restored = last != null && now - last.tick <= RESTORED_WITHIN_TICKS;
		BROKEN.put(pos.immutable(), new Broken(now, restored ? last.times + 1 : 1));
	}

	/** The server keeps putting this block back, for example in a claim or spawn protection. */
	private static boolean isRefused(BlockPos pos) {
		Broken last = BROKEN.get(pos);
		return owner != null && last != null && last.times >= MAX_REFUSALS && owner.tickCount - last.tick <= REFUSED_PAUSE_TICKS;
	}

	private static boolean deferIce(Minecraft mc, BlockPos pos) {
		if (Config.instance.mode == 4 || !mc.level.getBlockState(pos).is(Blocks.ICE)) {
			return false;
		}
		Vec3 eye = mc.player.getEyePosition();
		double reach = mc.player.blockInteractionRange();
		for (BlockPos other : BlockPos.betweenClosed(AABB.ofSize(eye, reach * 2, reach * 2, reach * 2))) {
			if (new AABB(other).distanceToSqr(eye) < reach * reach && !mc.level.getBlockState(other).is(Blocks.ICE)
				&& shouldMine(mc, other) && visiblePoint(mc, eye, other) != null) {
				return true;
			}
		}
		return false;
	}

	/** Keeps the current target and aim point while they are valid, otherwise picks the smallest turn. */
	private static boolean findTarget(Minecraft mc, Vec3 eye) {
		if (target != null && shouldMine(mc, target) && (mc.gameMode.isDestroying() || !isUnderfoot(mc, target))) {
			if (canHit(mc, eye, aimPoint, target)) {
				return true;
			}
			Vec3 point = visiblePoint(mc, eye, target);
			if (point != null) {
				aimPoint = point;
				return true;
			}
		}
		double reach = mc.player.blockInteractionRange();
		List<BlockPos> candidates = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(AABB.ofSize(eye, reach * 2, reach * 2, reach * 2))) {
			if (new AABB(pos).distanceToSqr(eye) < reach * reach && shouldMine(mc, pos)) {
				candidates.add(pos.immutable());
			}
		}
		candidates.sort(Comparator.<BlockPos>comparingInt(pos -> mc.level.getBlockState(pos).is(Blocks.ICE) ? 1 : 0)
			.thenComparingInt(WorkArea::priority)
			.thenComparingInt(pos -> isUnderfoot(mc, pos) ? 1 : 0)
			.thenComparingDouble(pos -> Config.instance.autoWalk ? pos.distToCenterSqr(eye) : distance(rotationTo(eye, Vec3.atCenterOf(pos)))));
		for (BlockPos pos : candidates) {
			Vec3 point = visiblePoint(mc, eye, pos);
			if (point != null) {
				target = pos;
				aimPoint = point;
				return true;
			}
		}
		return false;
	}

	private static boolean schematicMode() {
		return Config.instance.mode == 2 || Config.instance.mode == 3;
	}

	static boolean shouldMine(Minecraft mc, BlockPos pos) {
		return eligible(mc, pos) && WorkArea.accepts(mc, pos);
	}

	static boolean eligible(Minecraft mc, BlockPos pos) {
		Config config = Config.instance;
		BlockState state = mc.level.getBlockState(pos);
		if (state.isAir() || state.getDestroySpeed(mc.level, pos) < 0 || state.liquid() || isRefused(pos)) {
			return false;
		}
		if (!matchesFilters(state.getBlock())) {
			return false;
		}
		if (config.areaMiner || config.layerMining || config.autoWalk || schematicMode()) {
			if (!Survey.extraAt(mc, pos)) {
				return false;
			}
		} else if (Survey.protectedAt(pos, state)) {
			return false;
		}
		return !isUnderfoot(mc, pos) || !(config.autoWalk && config.noDrops) && isSafeToDrop(mc, pos);
	}

	static boolean matchesFilters(Block block) {
		if (!matchesMode(block)) return false;
		String id = BuiltInRegistries.BLOCK.getKey(block).toString();
		return !Config.instance.blacklist.contains(id) && (!requiresList() || Config.instance.whitelist.contains(id));
	}

	static boolean requiresList() {
		return Config.instance.useWhitelist || Config.instance.mode == 3;
	}

	static boolean matchesMode(Block block) {
		return switch (Config.instance.mode) {
			case 0 -> block == Blocks.PACKED_ICE;
			case 1 -> block == Blocks.PACKED_ICE || block == Blocks.ICE;
			case 2, 3 -> true;
			case 4 -> block == Blocks.ICE;
			default -> false;
		};
	}

	private static boolean isUnderfoot(Minecraft mc, BlockPos pos) {
		return pos.getY() < mc.player.getY()
			&& mc.player.getBoundingBox().expandTowards(0, -mc.player.blockInteractionRange(), 0).intersects(new AABB(pos));
	}

	/** Breaking the block underfoot must not cause fall damage or a drop into lava. */
	private static boolean isSafeToDrop(Minecraft mc, BlockPos pos) {
		for (int depth = 1; depth <= SAFE_FALL; depth++) {
			BlockPos below = pos.below(depth);
			BlockState state = mc.level.getBlockState(below);
			if (state.getFluidState().is(FluidTags.LAVA)) {
				return false;
			}
			if (state.getFluidState().is(FluidTags.WATER) || !state.getCollisionShape(mc.level, below).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	static Vec3 visiblePoint(Minecraft mc, Vec3 eye, BlockPos pos) {
		Vec3 center = Vec3.atCenterOf(pos);
		if (canHit(mc, eye, center, pos)) {
			if (center.subtract(eye).horizontalDistanceSqr() < 0.0025) {
				return center;
			}
			Vec3 point = center.offsetRandom(mc.player.getRandom(), 0.15F);
			return canHit(mc, eye, point, pos) ? point : center;
		}
		for (int pass = 0; pass < 2; pass++) {
			Vec3 best = null;
			float bestTurn = Float.MAX_VALUE;
			for (Direction face : Direction.values()) {
				Vec3 normal = face.getUnitVec3();
				BlockPos neighbor = pos.relative(face);
				if (eye.subtract(center).dot(normal) <= 0.5 || mc.level.getBlockState(neighbor).isCollisionShapeFullBlock(mc.level, neighbor)) {
					continue;
				}
				Vec3 middle = center.add(normal.scale(0.499));
				int count = pass == 0 ? 1 : FACE_OFFSETS.length;
				for (int i = 0; i < count; i++) {
					for (int j = 0; j < count; j++) {
						if (pass == 1 && i == 0 && j == 0) {
							continue;
						}
						double u = FACE_OFFSETS[i];
						double v = FACE_OFFSETS[j];
						Vec3 point = switch (face.getAxis()) {
							case X -> middle.add(0, u, v);
							case Y -> middle.add(u, 0, v);
							case Z -> middle.add(u, v, 0);
						};
						float turn = distance(rotationTo(eye, point));
						if (turn < bestTurn && canHit(mc, eye, point, pos)) {
							best = point;
							bestTurn = turn;
						}
					}
				}
			}
			if (best != null) {
				return best;
			}
		}
		return null;
	}

	private static boolean canHit(Minecraft mc, Vec3 eye, Vec3 point, BlockPos pos) {
		double reach = mc.player.blockInteractionRange();
		Vec2 rotation = rotationTo(eye, point);
		float yaw = aim.yaw + Mth.wrapDegrees(rotation.y - aim.yaw);
		Vec3 direction = mc.player.calculateViewVector(rotation.x, yaw);
		BlockHitResult hit = clip(mc, eye, eye.add(direction.scale(reach)));
		return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)
			&& hit.getLocation().distanceToSqr(eye) < reach * reach;
	}

	private static BlockHitResult clip(Minecraft mc, Vec3 from, Vec3 to) {
		BlockHitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
		// Like the vanilla crosshair, a mob or player in front of the block is hit first.
		if (hit.getType() == HitResult.Type.BLOCK) {
			Vec3 end = hit.getLocation();
			AABB area = new AABB(from, end).inflate(1.0);
			if (ProjectileUtil.getEntityHitResult(mc.player, from, end, area, EntitySelector.CAN_BE_PICKED, from.distanceToSqr(end)) != null) {
				return BlockHitResult.miss(end, hit.getDirection(), hit.getBlockPos());
			}
		}
		return hit;
	}

	private static Vec2 rotationTo(Vec3 eye, Vec3 point) {
		Vec3 d = point.subtract(eye);
		// Straight up or down has no direction, so keep the current one instead of spinning.
		boolean vertical = d.horizontalDistanceSqr() < 1.0E-10;
		return new Vec2(
			(float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG),
			vertical ? aim.yaw : (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F
		);
	}

	private static float distance(Vec2 rotation) {
		return Mth.length(Mth.wrapDegrees(rotation.y - aim.yaw), rotation.x - aim.pitch);
	}

	private static void moveAim(Vec2 goal, boolean newGoal) {
		float distance = distance(goal);
		if (newGoal || travelTicks <= 1 && distance > MAX_LOCKED_TURN) {
			travelTicks = travelTicks(distance, Config.instance.aimSpeed);
			if (Config.instance.autoWalk) {
				travelTicks = Math.max(travelTicks, Mth.ceil(distance / (38 - 3 * Config.instance.turnSmooth)));
			}
		} else {
			travelTicks = Math.max(travelTicks - 1, 1);
		}
		aim = aim.step(goal, travelTicks);
		// Yaws count full circles. With a different count, letting go of the aim would send a 360 degree snap.
		float circles = Math.round((aim.yaw - owner.getYRot()) / 360.0F) * 360.0F;
		owner.setYRot(owner.getYRot() + circles);
		owner.yRotO += circles;
		owner.yBob += circles;
		owner.yBobO += circles;
		// Same body-follows-head rule as LivingEntity.tickHeadTurn.
		bodyYaw += Mth.wrapDegrees(owner.yBodyRot - bodyYaw) * 0.3F;
		float head = Mth.wrapDegrees(aim.yaw - bodyYaw);
		bodyYaw += head - Mth.clamp(head, -50.0F, 50.0F);
	}

	/** The default speed of 6 takes 2 ticks up to 45 degrees and 3 ticks for 90. */
	public static int travelTicks(float degrees, int speed) {
		return Math.max(1, Mth.ceil((1.0F + degrees / DEGREES_PER_TRAVEL_TICK) * 6.0F / speed));
	}

	/** The server works out Efficiency and sends it after a tool change. Until then, one side breaks blocks that the other still has. */
	private static boolean toolReady(Minecraft mc) {
		int level = EnchantmentHelper.getItemEnchantmentLevel(efficiency(mc), mc.player.getMainHandItem());
		toolWait = mc.player.getAttributeValue(Attributes.MINING_EFFICIENCY) == (level > 0 ? level * level + 1 : 0) ? 0 : toolWait + 1;
		// Some servers change the value themselves, so do not wait for it forever.
		return toolWait == 0 || toolWait > TOOL_SYNC_TICKS;
	}

	private static Holder<Enchantment> efficiency(Minecraft mc) {
		return mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
	}

	private static boolean equipTool(Minecraft mc, BlockState state) {
		Inventory inventory = mc.player.getInventory();
		if (mc.gameMode.isDestroying() && usable(inventory.getSelectedItem())) {
			return true;
		}
		Holder<Enchantment> efficiency = efficiency(mc);
		int selected = inventory.getSelectedSlot();
		int bestSlot = -1;
		float bestSpeed = 0;
		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!usable(stack)) {
				continue;
			}
			int level = EnchantmentHelper.getItemEnchantmentLevel(efficiency, stack);
			float speed = stack.getDestroySpeed(state);
			if (speed > 1 && level > 0) {
				speed += level * level + 1;
			}
			if (state.requiresCorrectToolForDrops() && !stack.isCorrectToolForDrops(state)) {
				speed *= 0.3F;
			}
			if (speed > bestSpeed || speed == bestSpeed && slot == selected) {
				bestSpeed = speed;
				bestSlot = slot;
			}
		}
		if (bestSlot < 0) {
			enabled = false;
			Hud.notify(schematicMode() ? "No usable hotbar slot" : "Miner off: no usable pickaxe in hotbar", Hud.WARN);
			return false;
		}
		inventory.setSelectedSlot(bestSlot);
		return true;
	}

	private static boolean usable(ItemStack stack) {
		return (schematicMode() || stack.is(ItemTags.PICKAXES)) && (!stack.isDamageableItem() || stack.getMaxDamage() - stack.getDamageValue() > Config.instance.durabilityReserve);
	}

	/** When a block was last broken, and how often in a row the server had put it back. */
	private record Broken(int tick, int times) {
	}

	/** Rotation plus turn speed in degrees per tick. Turns are cubic curves, so the speed never jumps. */
	public record Aim(float yaw, float pitch, float yawSpeed, float pitchSpeed) {
		/** Moves one tick along the curve that stops at the goal in the given number of ticks. */
		public Aim step(Vec2 goal, int ticks) {
			float turnYaw = Mth.wrapDegrees(goal.y - yaw);
			float turnPitch = goal.x - pitch;
			if (ticks <= 1) {
				return new Aim(yaw + turnYaw, goal.x, 0, 0);
			}
			float arc = Mth.length(turnYaw, turnPitch) > ARC_MIN_DEGREES ? ARC : 0;
			float endYaw = turnYaw - turnPitch * arc;
			float endPitch = turnPitch + turnYaw * arc;
			float t = 1.0F / ticks;
			return new Aim(
				yaw + curve(endYaw, yawSpeed * ticks, 0, t),
				Mth.clamp(pitch + curve(endPitch, pitchSpeed * ticks, 0, t), -90.0F, 90.0F),
				slope(endYaw, yawSpeed * ticks, 0, t) / ticks,
				slope(endPitch, pitchSpeed * ticks, 0, t) / ticks
			);
		}

		public float yawTowards(Aim next, float partial) {
			return yaw + curve(next.yaw - yaw, yawSpeed, next.yawSpeed, partial);
		}

		public float pitchTowards(Aim next, float partial) {
			return Mth.clamp(pitch + curve(next.pitch - pitch, pitchSpeed, next.pitchSpeed, partial), -90.0F, 90.0F);
		}

		/** Cubic Hermite curve from 0 to distance with the given start and end speeds. */
		private static float curve(float distance, float start, float end, float t) {
			return t * (start + t * (3 * distance - 2 * start - end + t * (start + end - 2 * distance)));
		}

		private static float slope(float distance, float start, float end, float t) {
			return start + t * (2 * (3 * distance - 2 * start - end) + 3 * t * (start + end - 2 * distance));
		}
	}
}
