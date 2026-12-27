package dev.icebreaker;

import static dev.icebreaker.IceUi.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Effects around others and in the air: target effect, flight paths, kill effects, fireflies and wings. */
final class Effects {
	private static final RandomSource RANDOM = RandomSource.create();
	private static final int GREEN = 0x6DE4A8, RED = 0xE04646, SPARKS = 90, TRAIL = 12, MOST_FLIGHTS = 12, LONG = 11, SHORT = 8;
	private static final float[][] ROUND = Visuals.star(16, 1);
	private static final double[][][] FEATHERS = feathers();
	private static final Map<Integer, Long> HIT = new HashMap<>();
	private static final Set<Integer> DEAD = new HashSet<>();
	private static final List<Kill> KILLS = new ArrayList<>();
	private static final List<Fly> FLIES = new ArrayList<>();
	private static List<Flight> flying = List.of(), shown = List.of();
	private static ClientLevel level;
	private static LivingEntity target;
	private static Entity attacked;
	private static long attackedUntil, lastFrame;
	private static float targetShown;
	private static Vec3 eye = Vec3.ZERO;

	private record Flight(int id, List<Vec3> points, Direction face, boolean living, float ticks) {
	}

	private record Spark(Vec3 start, Vec3 velocity, double delay, double life, double size, double phase) {
	}

	private record Kill(int style, Vec3 feet, double height, double width, long start, double seconds, List<Spark> sparks) {
	}

	private static final class Fly {
		private final List<Vec3> trail = new ArrayList<>();
		private final double phase = RANDOM.nextDouble() * 100;
		private Vec3 pos, velocity = Vec3.ZERO;

		private Fly(Vec3 pos) {
			this.pos = pos;
			trail.add(pos);
		}
	}

	private Effects() {
	}

	static void attack(Entity entity) {
		HIT.put(entity.getId(), Util.getMillis());
		attacked = entity;
		attackedUntil = Util.getMillis() + 3000;
	}

	static void tick(Minecraft mc) {
		if (level != mc.level) {
			level = mc.level;
			HIT.clear();
			DEAD.clear();
			KILLS.clear();
			FLIES.clear();
			target = null;
			attacked = null;
		}
		if (mc.player == null || mc.isPaused()) return;
		tickKills(mc);
		tickFlies(mc);
		List<Flight> paths = new ArrayList<>();
		if (Config.instance.flightPaths && Config.instance.flightAir) {
			for (Entity entity : level.entitiesForRendering()) {
				if (paths.size() == MOST_FLIGHTS) break;
				if (!(entity instanceof ThrowableItemProjectile || entity instanceof AbstractArrow) || entity.getDeltaMovement().lengthSqr() < 0.0001) continue;
				Flight flight = fly(mc, entity.getId(), entity.position(), entity.getDeltaMovement(), entity.getGravity(), entity instanceof ThrowableItemProjectile, entity);
				if (flight != null) paths.add(flight);
			}
		}
		flying = paths;
	}

	static void render(Minecraft mc, Camera camera) {
		if (mc.player == null || level != mc.level) return;
		long now = Util.getMillis();
		float dt = Math.min(0.1F, (now - lastFrame) / 1000F), partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		lastFrame = now;
		eye = camera.position();
		Vec3 right = new Vec3(camera.leftVector()).scale(-1), up = new Vec3(camera.upVector());
		renderTarget(mc, now, partial, dt, right, up);
		renderFlights(mc, partial);
		renderKills(now, right, up);
		renderFlies(now, partial, right, up);
		renderWings(mc, partial);
	}

	/** A soft round light that faces the camera, made of enough see-through discs that no edge of them shows. */
	private static void light(GizmoPrimitives primitives, Vec3 at, Vec3 right, Vec3 up, double size, double strength, int color) {
		int layers = Math.clamp((int) (size / at.distanceTo(eye) * 450), 5, 24);
		double before = 0;
		for (int i = 0; i < layers; i++) {
			double reach = 1 - (i + 0.5) / layers, opacity = Math.clamp(strength, 0, 1) * 0.95 * (Math.exp(-4 * reach * reach) - Math.exp(-4));
			Visuals.sprite(primitives, at, right, up, ROUND, size * reach, ARGB.color((float) (1 - (1 - opacity) / (1 - before)), color));
			before = opacity;
		}
	}

	private static void ring(GizmoPrimitives primitives, Vec3 center, double radius, int color, float width) {
		Vec3 previous = center.add(radius, 0, 0);
		for (int i = 1; i <= 40; i++) {
			double angle = Math.PI * 2 * i / 40;
			Vec3 next = center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
			primitives.addLine(previous, next, color, width);
			previous = next;
		}
	}

	// ------------------------------------------------------------ target effect
	private static void renderTarget(Minecraft mc, long now, float partial, float dt, Vec3 right, Vec3 up) {
		Config config = Config.instance;
		Entity aimed = config.targetPick == 0 ? now < attackedUntil ? attacked : null : mc.hitResult instanceof EntityHitResult hit ? hit.getEntity() : null;
		boolean active = config.targetEffect && aimed instanceof LivingEntity living && living.isAlive();
		if (active) target = (LivingEntity) aimed;
		targetShown = Math.clamp(targetShown + (active ? 5 : -3) * dt, 0, 1);
		if (targetShown == 0) target = null;
		if (target == null) return;
		Vec3 feet = target.getPosition(partial);
		double time = now / 1000.0 * 5.5 * config.targetSpeed, height = target.getBbHeight(), radius = target.getBbWidth() / 2 + 0.35;
		float strength = targetShown * targetShown * (3 - 2 * targetShown);
		int color = ARGB.srgbLerp(Mth.sin(Math.max(0, target.hurtTime - partial) * Mth.PI / 20), config.targetTheme ? accent() : ARGB.opaque(config.targetColor), ARGB.opaque(RED));
		Gizmos.addGizmo((primitives, alpha) -> {
			if (config.targetStyle == 1) {
				double y = height * (0.5 - 0.5 * Math.cos(time * 0.5)), way = Math.sin(time * 0.5);
				Vec3 center = feet.add(0, y, 0);
				ring(primitives, center, radius, ARGB.color(strength, color), 3);
				Vec3 previous = center.add(radius, 0, 0);
				for (int i = 1; i <= 40; i++) {
					double angle = Math.PI * 2 * i / 40;
					Vec3 next = center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
					for (int band = 0; band < 10; band++) {
						Vec3 from = new Vec3(0, -way * 0.045 * band, 0), to = new Vec3(0, -way * 0.045 * (band + 1), 0);
						BreakVisuals.face(primitives, previous.add(from), next.add(from), next.add(to), previous.add(to), ARGB.color(strength * 0.3F * (1 - band / 10F), color));
					}
					previous = next;
				}
			} else if (config.targetStyle == 2) {
				for (int i = 0; i < 8; i++) {
					double angle = time * 0.35 + Math.PI * i / 4;
					Vec3 at = feet.add(Math.cos(angle) * (radius + 0.1), height * (0.5 + 0.4 * Math.sin(time * 0.3 + i * 1.7)), Math.sin(angle) * (radius + 0.1));
					cube(primitives, at, 0.07 * strength, angle * 1.5, ARGB.color(strength, color));
				}
			} else {
				for (int arm = 0; arm < 3; arm++) {
					for (int i = 0; i < 24; i++) {
						double angle = time + i * 0.06, twist = 9 * arm * arm;
						Vec3 at = feet.add((radius + 0.1) * Math.sin(angle + twist), (0.4 + 0.3 * Math.sin(time + i * 0.12) + 0.6 * arm) * height / 1.8, (radius + 0.1) * Math.cos(angle - twist));
						light(primitives, at, right, up, 0.06 + i * 0.005, strength * (0.15 + i / 27.0), color);
					}
				}
			}
		});
	}

	private static void cube(GizmoPrimitives primitives, Vec3 at, double half, double turn, int color) {
		Vec3[] v = new Vec3[8];
		for (int i = 0; i < 8; i++) {
			double x = (i & 1) == 0 ? -half : half, z = (i & 4) == 0 ? -half : half;
			v[i] = at.add(x * Math.cos(turn) - z * Math.sin(turn), (i & 2) == 0 ? -half : half, x * Math.sin(turn) + z * Math.cos(turn));
		}
		for (int[] f : new int[][] {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}}) {
			BreakVisuals.face(primitives, v[f[0]], v[f[1]], v[f[2]], v[f[3]], fade(color, 0.35F));
		}
		for (int i = 0; i < 8; i++) {
			for (int axis = 1; axis < 8; axis <<= 1) {
				if ((i & axis) == 0) primitives.addLine(v[i], v[i | axis], color, 2);
			}
		}
	}

	// ------------------------------------------------------------ flight paths
	/** Where something in the air will fly, a tick at a time like the game moves it. */
	// shortcut: water slows things down more than this knows, add it if paths under water matter.
	private static Flight fly(Minecraft mc, int id, Vec3 pos, Vec3 velocity, double gravity, boolean thrown, Entity owner) {
		List<Vec3> points = new ArrayList<>();
		points.add(pos);
		for (int tick = 0; tick < 200 && pos.y > level.getMinY() - 16; tick++) {
			// Pearls and the like fall and slow down before they move, arrows after.
			if (thrown) velocity = velocity.add(0, -gravity, 0).scale(0.99);
			Vec3 next = pos.add(velocity);
			var block = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
			if (block.getType() != HitResult.Type.MISS) next = block.getLocation();
			var entity = ProjectileUtil.getEntityHitResult(level, owner, pos, next, new AABB(pos, next).inflate(1),
				other -> other != mc.player && other != owner && other.isAlive() && other.isPickable() && !other.isSpectator(), 0.3F);
			if (entity != null) next = entity.getLocation();
			points.add(next);
			if (entity != null || block.getType() != HitResult.Type.MISS) {
				return new Flight(id, points, entity != null ? Direction.UP : block.getDirection(), entity != null && entity.getEntity() instanceof LivingEntity,
					tick + (float) (pos.distanceTo(next) / Math.max(0.001, velocity.length())));
			}
			pos = next;
			if (!thrown) velocity = velocity.scale(0.99).add(0, -gravity, 0);
		}
		return points.size() < 3 ? null : new Flight(id, points, null, false, 0);
	}

	/** The path of what you are about to throw or shoot, if anything. */
	private static Flight held(Minecraft mc, float partial) {
		Config config = Config.instance;
		Player player = mc.player;
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(hand);
			boolean thrown = false, using = player.isUsingItem() && player.getUsedItemHand() == hand;
			double speed, gravity = 0.05;
			if (config.flightThrown && (stack.is(Items.ENDER_PEARL) || stack.is(Items.SNOWBALL) || stack.is(Items.EGG) || stack.is(Items.BLUE_EGG) || stack.is(Items.BROWN_EGG))) {
				speed = 1.5;
				gravity = 0.03;
				thrown = true;
			} else if (config.flightArrows && stack.is(Items.BOW) && using) {
				speed = 3 * BowItem.getPowerForTime(player.getTicksUsingItem());
			} else if (config.flightArrows && stack.is(Items.CROSSBOW) && CrossbowItem.isCharged(stack) && !stack.get(DataComponents.CHARGED_PROJECTILES).contains(Items.FIREWORK_ROCKET)) {
				speed = 3.15;
			} else if (config.flightArrows && stack.is(Items.TRIDENT) && using) {
				speed = 2.5;
			} else {
				continue;
			}
			if (speed < 0.3) continue;
			Vec3 look = player.getViewVector(partial), motion = player.getDeltaMovement();
			Flight flight = fly(mc, -1, player.getEyePosition(partial).add(0, -0.1, 0),
				look.scale(speed).add(motion.x, player.onGround() ? 0 : motion.y, motion.z), gravity, thrown, player);
			if (flight == null) continue;
			// The line comes out of the hand and joins the real path a little further on.
			double side = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT) ? 0.32 : -0.32;
			Vec3 offset = Vec3.directionFromRotation(0, player.getViewYRot(partial) + 90).scale(side).add(0, -0.08, 0).add(look.scale(0.45));
			List<Vec3> points = new ArrayList<>();
			int blend = Math.min(3, flight.points.size() - 1);
			for (int i = 0; i < blend * 6; i++) {
				points.add(flight.points.get(i / 6).lerp(flight.points.get(i / 6 + 1), i % 6 / 6.0).add(offset.scale(Mth.square(1 - i / (blend * 6.0)))));
			}
			points.addAll(flight.points.subList(blend, flight.points.size()));
			return new Flight(-1, points, flight.face, flight.living, flight.ticks);
		}
		return null;
	}

	private static void renderFlights(Minecraft mc, float partial) {
		Config config = Config.instance;
		shown = List.of();
		if (!config.flightPaths) return;
		List<Flight> flights = new ArrayList<>(flying);
		Flight held = held(mc, partial);
		if (held != null) flights.add(held);
		shown = flights;
		for (Flight flight : flights) {
			Entity entity = flight.id < 0 ? null : level.getEntity(flight.id);
			if (flight.id >= 0 && entity == null) continue;
			List<Vec3> points = new ArrayList<>(flight.points);
			if (entity != null) points.set(0, entity.getPosition(partial));
			int color = flight.living ? GREEN : config.flightTheme ? accent() : config.flightColor;
			Gizmos.addGizmo((primitives, alpha) -> {
				for (int i = 1; i < points.size(); i++) {
					float strength = Math.min(1, 0.25F + i / 12F);
					primitives.addLine(points.get(i - 1), points.get(i), ARGB.color(strength * 0.2F, color), 8);
					primitives.addLine(points.get(i - 1), points.get(i), ARGB.color(strength, color), 2.5F);
				}
				if (flight.face == null) return;
				Vec3 out = flight.face.getUnitVec3(), a = flight.face.getAxis() == Direction.Axis.Y ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0), b = out.cross(a);
				Vec3 center = points.getLast().add(out.scale(0.02)), previous = null;
				for (int i = 0; i <= 28; i++) {
					double angle = Math.PI * 2 * i / 28;
					Vec3 next = center.add(a.scale(Math.cos(angle) * 0.24)).add(b.scale(Math.sin(angle) * 0.24));
					if (previous != null) {
						BreakVisuals.face(primitives, center, previous, next, center, ARGB.color(0.25F, color));
						primitives.addLine(previous, next, ARGB.opaque(color), 3);
					}
					previous = next;
				}
			});
		}
	}

	/** How long until it lands, below the place. */
	static void draw(GuiGraphicsExtractor g) {
		Config config = Config.instance;
		if (!config.flightPaths || !config.flightTime || level == null) return;
		for (Flight flight : shown) {
			if (flight.face == null) continue;
			float[] at = onScreen(g, flight.points.getLast());
			if (at != null) BuildOutline.pill(g, at[0], at[1] + 54F * (float) config.hudScale / Minecraft.getInstance().getWindow().getGuiScale(), 1, 1, new BuildOutline.Part(ARGB.opaque(flight.living ? GREEN : config.flightTheme ? accent() : config.flightColor),
				String.format(Locale.ROOT, "%.1f s", flight.ticks / 20), ""));
		}
	}

	// ------------------------------------------------------------ kill effects
	private static double random(double min, double max) {
		return min + RANDOM.nextDouble() * (max - min);
	}

	private static void tickKills(Minecraft mc) {
		Config config = Config.instance;
		long now = Util.getMillis();
		HIT.values().removeIf(time -> now - time > 6000);
		DEAD.removeIf(id -> level.getEntity(id) == null);
		if (!config.killEffect) return;
		for (Entity entity : level.entitiesForRendering()) {
			if (entity == mc.player || !(entity instanceof LivingEntity living) || !living.isDeadOrDying() || config.killPlayers && !(entity instanceof Player)
				|| config.killMine && !HIT.containsKey(entity.getId()) || entity.distanceToSqr(mc.player) > 4096 || !DEAD.add(entity.getId())) continue;
			KILLS.add(kill(config.killStyle, entity.position(), Math.max(0.5, entity.getBbHeight()), Math.max(0.3, entity.getBbWidth()), config.killTime));
		}
	}

	private static Kill kill(int style, Vec3 feet, double height, double width, double scale) {
		List<Spark> sparks = new ArrayList<>();
		for (int i = 0; i < SPARKS; i++) {
			double angle = random(0, Math.PI * 2), reach = width * random(0.1, 0.6), y = height * RANDOM.nextDouble();
			Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle)), start = feet.add(way.scale(reach)).add(0, y, 0);
			sparks.add(switch (style) {
				case 1 -> {
					// The line starts at the head and lets go of the sparks on its way down.
					double when = RANDOM.nextDouble();
					yield new Spark(feet.add(way.scale(reach)).add(0, height * (1 - smooth(when)), 0), way.scale(0.25).add(0, random(0.35, 0.95), 0), when * scale, random(0.45, 0.9) * scale, random(0.07, 0.15), angle);
				}
				// Angle, height and distance from the middle; the velocity turns and lifts it.
				case 2 -> new Spark(new Vec3(angle, y * 0.6, width * random(0.6, 1.5)), new Vec3(random(3.5, 7), random(0.5, 1.4), 0), random(0, 0.5) * scale, random(1.1, 1.6) * scale, random(0.07, 0.15), angle);
				case 3 -> new Spark(start, new Vec3(random(-0.15, 0.15), random(-0.6, -0.2), random(-0.15, 0.15)), random(0, 1.4) * scale, random(0.6, 1.1) * scale, random(0.06, 0.13), angle);
				default -> new Spark(start, way.scale(random(0.15, 0.45)).add(0, random(0.45, 1.15), 0), random(0, 0.5) * scale, random(0.8, 1.5) * scale, random(0.08, 0.18), angle);
			});
		}
		return new Kill(style, feet, height, width, Util.getMillis(), (style >= 2 ? 2.1 : 2) * scale, sparks);
	}

	private static double smooth(double t) {
		return t * t * (3 - 2 * t);
	}

	private static void renderKills(long now, Vec3 right, Vec3 up) {
		Config config = Config.instance;
		KILLS.removeIf(kill -> now - kill.start > kill.seconds * 1000);
		int base = config.killTheme ? accent() : ARGB.opaque(config.killColor), second = ARGB.srgbLerp(0.45F, base, -1);
		for (Kill kill : List.copyOf(KILLS)) {
			double time = (now - kill.start) / 1000.0, share = time / kill.seconds;
			Gizmos.addGizmo((primitives, alpha) -> {
				double lift = 2.4 * smooth(share);
				for (Spark spark : kill.sparks) {
					double t = time - spark.delay, q = t / spark.life;
					if (q <= 0 || q >= 1) continue;
					Vec3 at = spark.start.add(spark.velocity.scale(t));
					double strength = Math.sin(Math.PI * Math.min(1, q * 1.2 + 0.1)), size = spark.size * (1 - q * 0.5);
					if (kill.style == 0) at = at.add(Math.sin(t * 3 + spark.phase) * 0.12, 0, Math.cos(t * 3 + spark.phase) * 0.12);
					if (kill.style == 2) {
						double angle = spark.start.x + spark.velocity.x * t, radius = spark.start.z * (1 - 0.75 * q);
						at = kill.feet.add(Math.cos(angle) * radius, spark.start.y + spark.velocity.y * t * (1 + q), Math.sin(angle) * radius);
						size = spark.size;
					}
					if (kill.style == 3) at = at.add(0, 2.4 * smooth(Math.min(1, spark.delay / kill.seconds)), 0);
					light(primitives, at, right, up, size, strength, spark.phase % 1 < 0.5 ? base : second);
				}
				if (kill.style == 1 && share < 0.5) {
					Vec3 line = kill.feet.add(0, kill.height * (1 - smooth(share * 2)), 0);
					ring(primitives, line, kill.width * 0.75, ARGB.color(0.25F, base), 9);
					ring(primitives, line, kill.width * 0.75, base, 3);
				} else if (kill.style == 2 && share > 0.7) {
					double q = (share - 0.7) / 0.3;
					light(primitives, kill.feet.add(0, kill.height + 0.6, 0), right, up, 0.4 + q, Math.sin(Math.PI * q), second);
				} else if (kill.style == 3) {
					float strength = (float) (Math.min(1, share / 0.12) * Math.pow(1 - share, 1.3));
					Vec3 halo = kill.feet.add(0, kill.height + 0.32 + lift, 0);
					ring(primitives, halo, kill.width * 0.5, ARGB.color(strength * 0.25F, base), 9);
					ring(primitives, halo, kill.width * 0.5, ARGB.color(strength, second), 3);
				}
			});
		}
	}

	// ------------------------------------------------------------ fireflies
	private static void tickFlies(Minecraft mc) {
		Config config = Config.instance;
		int count = config.fireflies ? config.fireflyCount : 0;
		Vec3 middle = mc.player.position().add(0, 1.5, 0);
		double radius = config.fireflyRadius;
		FLIES.removeIf(fly -> fly.pos.distanceTo(middle) > radius * 1.6);
		while (FLIES.size() > count) FLIES.removeLast();
		for (int tries = 0; FLIES.size() < count && tries < 8; tries++) {
			double angle = random(0, Math.PI * 2), distance = random(1.5, radius);
			Vec3 at = middle.add(Math.cos(angle) * distance, random(-1, 3.5), Math.sin(angle) * distance);
			if (!Visuals.solid(at)) FLIES.add(new Fly(at));
		}
		for (Fly fly : FLIES) {
			Vec3 home = middle.subtract(fly.pos), push = new Vec3(random(-1, 1), random(-0.7, 0.7), random(-1, 1)).scale(0.012);
			if (home.length() > radius || Math.abs(home.y) > 3.5) push = push.add(home.normalize().scale(0.006));
			fly.velocity = fly.velocity.scale(0.94).add(push);
			Vec3 next = fly.pos.add(fly.velocity);
			if (Visuals.solid(next)) fly.velocity = fly.velocity.scale(-1);
			else fly.pos = next;
			fly.trail.add(fly.pos);
			if (fly.trail.size() > TRAIL) fly.trail.removeFirst();
		}
	}

	private static void renderFlies(long now, float partial, Vec3 right, Vec3 up) {
		if (FLIES.isEmpty()) return;
		Config config = Config.instance;
		int color = config.fireflyTheme ? accent() : config.fireflyColor, core = ARGB.srgbLerp(0.6F, ARGB.opaque(color), -1);
		List<List<Vec3>> trails = FLIES.stream().map(fly -> List.copyOf(fly.trail)).toList();
		List<Double> phases = FLIES.stream().map(fly -> fly.phase).toList();
		Gizmos.addGizmo((primitives, alpha) -> {
			for (int f = 0; f < trails.size(); f++) {
				List<Vec3> trail = trails.get(f);
				double blink = 0.6 + 0.4 * Math.sin(now / 1000.0 * 2.2 + phases.get(f));
				int last = trail.size() - 1;
				Vec3 head = last == 0 ? trail.getFirst() : trail.get(last - 1).lerp(trail.get(last), partial);
				for (int i = 1; i <= last; i++) {
					primitives.addLine(trail.get(i - 1), i == last ? head : trail.get(i), ARGB.color((float) (0.55 * blink * i / last), color), 2);
				}
				light(primitives, head, right, up, 0.18, blink * 0.7, color);
				light(primitives, head, right, up, 0.06, blink, core);
			}
		});
	}

	// ------------------------------------------------------------ wings
	private static void renderWings(Minecraft mc, float partial) {
		Config config = Config.instance;
		if (!config.wings) return;
		for (Player player : level.players()) {
			if (player == mc.player ? !Visuals.showsBody(mc) : !config.wingsEveryone) continue;
			if (player.isInvisible() || player.isSpectator() || player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)
				|| player.getPose() != Pose.STANDING && player.getPose() != Pose.CROUCHING) continue;
			boolean aiming = player == mc.player && IceMiner.isAiming() && IceMiner.silent();
			float yaw = aiming ? IceMiner.bodyYaw(partial) : Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
			Vec3 back = Vec3.directionFromRotation(0, yaw).scale(-1), side = Vec3.directionFromRotation(0, yaw + 90);
			double time = player.tickCount + partial, speed = Math.min(1, player.getDeltaMovement().horizontalDistance() * 4);
			double open = Math.toRadians(player.onGround() ? 24 + 7 * Math.sin(time * 0.12) + speed * 14 : 22 + 26 * Math.sin(time * 0.5));
			boolean sneaking = player.getPose() == Pose.CROUCHING;
			Vec3 root = player.getPosition(partial).add(0, player.getBbHeight() * (sneaking ? 0.68 : 0.7), 0).add(back.scale(sneaking ? 0.3 : 0.17));
			double size = config.wingSize;
			int color = config.wingTheme ? accent() : ARGB.opaque(config.wingColor);
			Gizmos.addGizmo((primitives, alpha) -> {
				for (int hand = -1; hand <= 1; hand += 2) {
					for (int f = 0; f < FEATHERS.length; f++) {
						Vec3[] v = new Vec3[FEATHERS[f].length];
						// Every feather lies a little behind the one before it.
						for (int i = 0; i < v.length; i++) v[i] = place(root.add(back.scale(f * 0.003)), side.scale(hand), back, FEATHERS[f][i], open, size);
						boolean longOne = f < LONG;
						for (int i = 0; i < v.length / 2 - 1; i++) {
							BreakVisuals.face(primitives, v[i], v[i + 1], v[v.length - 2 - i], v[v.length - 1 - i], ARGB.color((float) config.wingFill, color));
						}
						for (int i = 0; longOne && i < v.length - 1; i++) primitives.addLine(v[i], v[i + 1], ARGB.color(0.5F, color), 1.5F);
					}
					Vec3 previous = null;
					for (int i = 0; i <= 12; i++) {
						Vec3 next = place(root, side.scale(hand), back, arm(i / 12.0), open, size);
						if (previous != null) {
							primitives.addLine(previous, next, ARGB.color(0.2F, color), 8);
							primitives.addLine(previous, next, ARGB.srgbLerp(0.4F, color, -1), 2.5F);
						}
						previous = next;
					}
				}
			});
		}
	}

	private static Vec3 place(Vec3 root, Vec3 out, Vec3 back, double[] at, double open, double size) {
		return root.add(out.scale(at[0] * Math.cos(open) * size)).add(back.scale((at[0] * Math.sin(open) + 0.12 * at[0] * at[0]) * size)).add(0, at[1] * size, 0);
	}

	/** The upper edge of a wing, from the back to its tip. */
	private static double[] arm(double t) {
		double a = (1 - t) * (1 - t), b = 2 * t * (1 - t), c = t * t;
		return new double[] {a * 0.05 + b * 0.3 + c, a * -0.05 + b * 0.95 + c * 0.62};
	}

	/** Long feathers and a row of short ones on top, each as its outline from the arm to the tip and back. */
	private static double[][][] feathers() {
		double[] along = {0, 0.12, 0.3, 0.5, 0.7, 0.86, 0.96, 1};
		double[][][] feathers = new double[LONG + SHORT][along.length * 2][];
		for (int f = 0; f < feathers.length; f++) {
			boolean longOne = f < LONG;
			double tip = 1 - (longOne ? f / (LONG - 1.0) : (f - LONG) / (SHORT - 1.0)), angle = Math.toRadians(-97 + 62 * Math.pow(tip, 1.6));
			double length = (0.5 + 0.42 * tip) * (longOne ? 1 : 0.5), width = longOne ? 0.088 : 0.07, x = Math.cos(angle), y = Math.sin(angle);
			double[] base = arm(0.14 + 0.86 * tip);
			for (int i = 0; i < along.length; i++) {
				double half = i == 0 || i == along.length - 1 ? 0 : width * Math.pow(Math.sin(Math.PI * Math.pow(along[i], 0.8)), 0.6), far = length * along[i];
				feathers[f][i] = new double[] {base[0] + x * far - y * half, base[1] + y * far + x * half};
				feathers[f][along.length * 2 - 1 - i] = new double[] {base[0] + x * far + y * half, base[1] + y * far - x * half};
			}
		}
		return feathers;
	}
}
