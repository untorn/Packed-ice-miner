package dev.icebreaker;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Cosmetic effects for the Visuals tab. */
public final class Visuals {
	/** Turns a point seen from the camera into its place on the screen, exactly as the world was drawn: with view bobbing and the FOV of this frame. */
	public static final Matrix4f WORLD = new Matrix4f();
	private static final int RIPPLES = 3;
	private static final int RING_SEGMENTS = 48;
	private static final int HAT_SEGMENTS = 32;
	private static final long DAY = 24000;
	private static final RandomSource RANDOM = RandomSource.create();
	private static final float[][][] SHAPES = {star(10, 0.42F), heart(), star(8, 1), star(8, 0.28F)};

	private record Tile(int x, int z, double top, float distance) {}
	private record Wave(Vec3 at, long start, float radius, float seconds, boolean ripple, Map<Long, Tile> tiles) {}
	private record Point(Vec3 pos, long time) {}

	private static final class Particle {
		private Vec3 previous, pos, velocity;
		private final long born = Util.getMillis();
		private final float life, slowdown;
		private final double gravity;

		private Particle(Vec3 pos, Vec3 velocity, float life, float slowdown, double gravity) {
			this.previous = this.pos = pos;
			this.velocity = velocity;
			this.life = life;
			this.slowdown = slowdown;
			this.gravity = gravity;
		}

		private float age() {
			return Math.min(1, (Util.getMillis() - born) / life);
		}
	}

	private static final List<Wave> WAVES = new ArrayList<>();
	private static final List<Point> TRAIL = new ArrayList<>();
	private static final List<Particle> PARTICLES = new ArrayList<>();
	private static ClientLevel level;
	private static AABB outline;
	private static long lastFrame, switched;
	private static int slot;
	private static boolean grounded = true;
	private static int airTicks;
	private static double peak;
	private static double time = -1;

	private Visuals() {
	}

	private static void clear() {
		WAVES.clear();
		TRAIL.clear();
		PARTICLES.clear();
		outline = null;
		grounded = true;
		time = -1;
	}

	static int waves() {
		return WAVES.size();
	}

	static int particles() {
		return PARTICLES.size();
	}

	static int trail() {
		return TRAIL.size();
	}

	static void tick(Minecraft mc) {
		if (mc.level != level) {
			level = mc.level;
			clear();
		}
		if (mc.player == null || mc.isPaused()) return;
		if (slot != mc.player.getInventory().getSelectedSlot()) {
			slot = mc.player.getInventory().getSelectedSlot();
			switched = Util.getMillis();
		}
		tickTime(mc);
		tickJump(mc.player);
		tickParticles(mc);
	}

	static void render(Minecraft mc, Camera camera, LevelRenderState state, boolean outlines) {
		if (mc.player == null) return;
		long now = Util.getMillis();
		float dt = Math.min(0.1F, (now - lastFrame) / 1000F);
		lastFrame = now;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		renderOutline(state, outlines, dt);
		renderWaves(now);
		renderTrail(mc, now, partial);
		renderParticles(camera, partial);
		renderHat(mc, partial);
	}

	/** The menu accent, drifting towards a darker shade along {@code along}. */
	private static int themeColor(double along) {
		double wave = 0.5 + 0.5 * Math.sin(along * 1.6 - Util.getMillis() / 1000.0 * 2.4);
		return ARGB.srgbLerp((float) wave, IceUi.accent(), ARGB.scaleRGB(IceUi.accent(), 0.6F));
	}

	private static int outlineColor(double along) {
		Config config = Config.instance;
		double clock = Util.getMillis() / 1000.0;
		return switch (config.outlineColors) {
			case 1 -> config.outlineColor;
			case 2 -> ARGB.srgbLerp((float) (0.5 + 0.5 * Math.sin(along * 1.6 - clock * 2.4)), config.outlineColor, config.outlineSecondColor);
			case 3 -> java.awt.Color.HSBtoRGB((float) Mth.positiveModulo(along * 0.09 + clock * 0.12, 1), 0.62F, 1);
			default -> themeColor(along);
		};
	}

	private static void renderOutline(LevelRenderState state, boolean visible, float dt) {
		Config config = Config.instance;
		var target = config.blockOutline && visible ? state.blockOutlineRenderState : null;
		if (target == null || target.shape().isEmpty()) {
			outline = null;
			return;
		}
		state.blockOutlineRenderState = null;
		AABB goal = target.shape().bounds().move(target.pos()).inflate(0.002);
		if (outline == null || !config.outlineGlide || outline.getCenter().distanceToSqr(goal.getCenter()) > 64) {
			outline = goal;
		} else {
			double k = 1 - Math.exp(-15 * dt);
			outline = new AABB(outline.getMinPosition().lerp(goal.getMinPosition(), k), outline.getMaxPosition().lerp(goal.getMaxPosition(), k));
		}
		AABB box = outline;
		float pulse = config.outlinePulse ? 0.775F + 0.225F * (float) Math.cos(Util.getMillis() / 1000.0 * Math.PI * 2) : 1;
		float opacity = (float) config.outlineOpacity * pulse;
		var gizmo = Gizmos.addGizmo((primitives, alpha) -> outline(primitives, box, opacity));
		if (config.outlineThrough) gizmo.setAlwaysOnTop();
	}

	private static void outline(GizmoPrimitives primitives, AABB box, float opacity) {
		Config config = Config.instance;
		Vec3[] v = new Vec3[8];
		for (int i = 0; i < 8; i++) {
			v[i] = new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ);
		}
		if (config.outlineFill > 0) {
			int fill = ARGB.color((float) config.outlineFill * opacity, outlineColor(v[0].x + v[0].y + v[0].z));
			int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
			for (int[] f : faces) BreakVisuals.face(primitives, v[f[0]], v[f[1]], v[f[2]], v[f[3]], fill);
		}
		for (int i = 0; i < 8; i++) {
			for (int axis = 1; axis < 8; axis <<= 1) {
				if ((i & axis) != 0) continue;
				Vec3 a = v[i], b = v[i | axis];
				if (config.outlineStyle == 1) {
					edge(primitives, a, a.lerp(b, config.outlineCorner), opacity);
					edge(primitives, b, b.lerp(a, config.outlineCorner), opacity);
					continue;
				}
				for (int part = 0; part < 4; part++) {
					edge(primitives, a.lerp(b, part / 4.0), a.lerp(b, (part + 1) / 4.0), opacity);
				}
			}
		}
	}

	private static void edge(GizmoPrimitives primitives, Vec3 a, Vec3 b, float opacity) {
		int color = outlineColor(a.x + a.y + a.z);
		float width = (float) Config.instance.outlineWidth;
		if (Config.instance.outlineStyle == 2) {
			primitives.addLine(a, b, ARGB.color(opacity * 0.18F, color), width * 5);
			primitives.addLine(a, b, ARGB.color(opacity * 0.35F, color), width * 2.5F);
		}
		primitives.addLine(a, b, ARGB.color(opacity, color), width);
	}

	private static void tickJump(LocalPlayer player) {
		Config config = Config.instance;
		boolean ground = player.onGround();
		if (config.jumpCircle) {
			if (grounded && !ground && player.getDeltaMovement().y > 0.02 && config.jumpTrigger != 0) wave(player, 1);
			if (!grounded && ground && airTicks >= 3 && config.jumpTrigger != 1) {
				wave(player, config.jumpPower ? (float) Mth.clamp(0.8 + (peak - player.getY() - 1.25) / 5, 0.8, 2) : 1);
			}
		}
		if (ground) {
			airTicks = 0;
			peak = player.getY();
		} else {
			airTicks++;
			peak = Math.max(peak, player.getY());
		}
		grounded = ground;
	}

	private static void wave(LocalPlayer player, float power) {
		Config config = Config.instance;
		float size = (float) Math.pow(power, 0.6);
		float radius = (float) config.jumpRadius * size;
		boolean ripple = config.jumpStyle == 1;
		Map<Long, Tile> tiles = new HashMap<>();
		Vec3 at = player.position();
		int reach = ripple ? -1 : Mth.ceil(radius);
		BlockPos origin = BlockPos.containing(at.x, at.y - 0.001, at.z);
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dz = -reach; dz <= reach; dz++) {
				BlockPos pos = origin.offset(dx, 0, dz);
				float distance = (float) Math.hypot(pos.getX() + 0.5 - at.x, pos.getZ() + 0.5 - at.z);
				double top = distance > radius ? Double.NaN : surface(pos);
				if (Math.abs(top - at.y) <= 0.55) tiles.put(column(pos.getX(), pos.getZ()), new Tile(pos.getX(), pos.getZ(), top, distance));
			}
		}
		WAVES.add(new Wave(at, Util.getMillis(), radius, (float) config.jumpTime * (0.85F + 0.15F * size), ripple, tiles));
	}

	private static double surface(BlockPos pos) {
		for (BlockPos p : new BlockPos[] {pos.above(), pos}) {
			var shape = level.getBlockState(p).getCollisionShape(level, p);
			if (!shape.isEmpty()) return p.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
		}
		return Double.NaN;
	}

	private static long column(int x, int z) {
		return BlockPos.asLong(x, 0, z);
	}

	private static void renderWaves(long now) {
		Config config = Config.instance;
		if (!config.jumpCircle) WAVES.clear();
		WAVES.removeIf(wave -> now - wave.start >= (wave.seconds + (wave.ripple ? 0.14F * (RIPPLES - 1) : 0)) * 1000);
		int color = config.jumpTheme ? IceUi.accent() : config.jumpColor;
		Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
		for (Wave wave : WAVES) {
			float seconds = (now - wave.start) / 1000F;
			Gizmos.addGizmo((primitives, alpha) -> {
				if (wave.ripple) ripple(primitives, wave, seconds, color, eye);
				else shockwave(primitives, wave, seconds / wave.seconds, color, eye);
			});
		}
	}

	private static void shockwave(GizmoPrimitives primitives, Wave wave, float progress, int color, Vec3 eye) {
		float front = 0.6F + wave.radius * (1 - Mth.square(1 - progress));
		float fade = progress < 0.55F ? 1 : Mth.square(1 - (progress - 0.55F) / 0.45F);
		for (Tile tile : wave.tiles.values()) {
			if (tile.distance > front) continue;
			float near = Math.max(0, 1 - (front - tile.distance) / 3.2F);
			double y = tile.top + 0.012 + 0.09 * Math.sin(Math.PI * near) * near;
			Vec3[] v = {new Vec3(tile.x, y, tile.z), new Vec3(tile.x + 1, y, tile.z), new Vec3(tile.x + 1, y, tile.z + 1), new Vec3(tile.x, y, tile.z + 1)};
			for (int i = 0; i < 4; i++) v[i] = BreakVisuals.nearer(v[i], eye);
			float fill = (float) Config.instance.jumpFill * fade * (0.05F + 0.42F * (float) Math.pow(near, 1.6));
			if (fill > 0.003F) BreakVisuals.face(primitives, v[0], v[1], v[2], v[3], ARGB.color(fill, color));
			int[][] sides = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
			for (int i = 0; i < 4; i++) {
				Tile next = wave.tiles.get(column(tile.x + sides[i][0], tile.z + sides[i][1]));
				boolean outer = next == null || next.distance > front || Math.abs(next.top - tile.top) > 0.3;
				if (!outer && i > 1) continue;
				float edge = fade * (outer ? 0.35F + 0.65F * near : 0.04F + 0.75F * near * near);
				if (edge > 0.01F) primitives.addLine(v[i], v[(i + 1) % 4], ARGB.color(edge, color), outer ? 4 : 2);
			}
		}
	}

	private static void ripple(GizmoPrimitives primitives, Wave wave, float seconds, int color, Vec3 eye) {
		for (int i = 0; i < RIPPLES; i++) {
			float t = (seconds - 0.14F * i) / wave.seconds;
			if (t < 0 || t > 1) continue;
			double radius = 0.25 + wave.radius * (1 - Math.pow(1 - t, 4)) * (1 - 0.12 * i);
			float alpha = Mth.square(1 - t) * (i == 0 ? 1 : 0.7F);
			List<Vec3> ring = BreakVisuals.circle(level, wave.at, radius, RING_SEGMENTS, eye);
			BreakVisuals.line(primitives, ring, ARGB.color(alpha * 0.35F, color), 10);
			BreakVisuals.line(primitives, ring, ARGB.color(alpha * 0.95F, color), 4);
			BreakVisuals.line(primitives, ring, ARGB.color(alpha * 0.8F, -1), 1.5F);
		}
	}

	private static void renderTrail(Minecraft mc, long now, float partial) {
		Config config = Config.instance;
		if (!config.trails || mc.options.getCameraType().isFirstPerson() && !Freecam.active() && !Spectate.viewing() && !config.trailFirstPerson) {
			TRAIL.clear();
			return;
		}
		float life = (float) config.trailTime * 1000;
		TRAIL.removeIf(point -> now - point.time > life);
		Vec3 head = mc.player.getPosition(partial).add(0, 0.05, 0);
		if (!TRAIL.isEmpty() && TRAIL.getLast().pos.distanceToSqr(head) > 64) TRAIL.clear();
		if (TRAIL.isEmpty() || TRAIL.getLast().pos.distanceToSqr(head) > 0.0016) TRAIL.add(new Point(head, now));
		List<Point> points = List.copyOf(TRAIL);
		Gizmos.addGizmo((primitives, alpha) -> {
			for (int i = 0; i < points.size() - 1; i++) {
				Vec3 a = points.get(i).pos, b = points.get(i + 1).pos;
				float age = Mth.clamp((now - points.get(i).time) / life, 0, 1);
				// Fades out around the player so the ribbon never fills a first person view.
				float near = (float) Mth.clamp((Math.hypot(a.x - head.x, a.z - head.z) - 0.35) / 0.6, 0, 1);
				float opacity = (1 - age) * (float) config.trailOpacity * near * near * (3 - 2 * near);
				if (opacity < 0.004F) continue;
				int start = config.trailTheme ? IceUi.accent() : config.trailColor;
				int end = config.trailTheme ? ARGB.scaleRGB(IceUi.accent(), 0.5F) : config.trailEndColor;
				BreakVisuals.face(primitives, a, b, b.add(0, config.trailHeight, 0), a.add(0, config.trailHeight, 0),
					ARGB.color(opacity, ARGB.srgbLerp(age, start, end)));
			}
		});
	}

	private static double random(double min, double max) {
		return min + RANDOM.nextDouble() * (max - min);
	}

	static boolean solid(Vec3 pos) {
		BlockPos block = BlockPos.containing(pos);
		return level.getBlockState(block).isCollisionShapeFullBlock(level, block);
	}

	private static void spawn(LocalPlayer player, Vec3 pos, Vec3 velocity, double minLife, double maxLife, float slowdown, double gravity) {
		if (!solid(pos) && level.clip(new ClipContext(player.getEyePosition(), pos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
			.getType() == HitResult.Type.MISS) {
			PARTICLES.add(new Particle(pos, velocity, (float) random(minLife, maxLife), slowdown, gravity));
		}
	}

	private static void tickParticles(Minecraft mc) {
		Config config = Config.instance;
		if (!config.particles) {
			PARTICLES.clear();
			return;
		}
		PARTICLES.removeIf(particle -> particle.age() >= 1);
		for (Particle p : PARTICLES) {
			double speed = Math.pow(1 - p.age(), p.slowdown) * 3;
			p.previous = p.pos;
			Vec3 next = p.pos.add(p.velocity.scale(speed));
			if (solid(next)) p.velocity = p.velocity.scale(-0.8);
			else p.pos = next;
			p.velocity = p.velocity.add(0, -p.gravity * 3, 0);
		}
		LocalPlayer player = mc.player;
		if (config.particlesAround) {
			double radius = config.particleRadius;
			for (int i = 0; i < Math.max(1, config.particleCount / 8); i++) {
				double angle = random(0, Math.PI * 2), distance = random(radius * 0.3, radius);
				spawn(player, player.position().add(Math.cos(angle) * distance, player.getBbHeight() * 0.5 + random(-radius * 0.45, radius * 0.6), Math.sin(angle) * distance),
					new Vec3(random(-0.01, 0.01), random(0.004, 0.02), random(-0.01, 0.01)), 2200, 3200, 3, 4.0E-5);
			}
		}
		Vec3 motion = player.getDeltaMovement().multiply(1, 0, 1);
		if (config.particlesRunning && motion.length() > 0.05) {
			Vec3 back = motion.normalize().scale(-1);
			spawn(player, player.position().add(back.scale(0.5 + motion.length() * 1.5))
				.add(random(-0.35, 0.35), random(0.2, player.getBbHeight() + 0.1), random(-0.35, 0.35)),
				back.scale(0.0075).add(random(-0.001, 0.001), random(-0.005, 0.001), random(-0.001, 0.001)), 1500, 2000, 3, 5.0E-5);
		}
	}

	static void attack(LocalPlayer player, Entity target) {
		if (!Config.instance.particles || !Config.instance.particlesAttack) return;
		for (int i = 0; i < 35; i++) {
			spawn(player, target.position().add(random(-0.4, 0.4), random(-0.4, target.getBbHeight() + 0.4), random(-0.4, 0.4)),
				new Vec3(random(-0.12, 0.12), random(-0.01875, 0.105), random(-0.12, 0.12)), 1000, 1200, 0.5F, 7.0E-4);
		}
	}

	/** Points around the origin, counter-clockwise, alternating between the inner and outer radius. */
	static float[][] star(int points, float inner) {
		float[][] shape = new float[points][];
		for (int i = 0; i < points; i++) {
			double angle = Math.PI / 2 + Math.PI * 2 * (i - 1) / points;
			float radius = i % 2 == 0 ? inner : 1;
			shape[i] = new float[] {(float) Math.cos(angle) * radius, (float) Math.sin(angle) * radius};
		}
		return shape;
	}

	private static float[][] heart() {
		return new float[][] {{0, -1}, {0.6F, -0.35F}, {1, 0.25F}, {0.85F, 0.75F}, {0.45F, 0.85F}, {0, 0.45F},
			{-0.45F, 0.85F}, {-0.85F, 0.75F}, {-1, 0.25F}, {-0.6F, -0.35F}};
	}

	private static void renderParticles(Camera camera, float partial) {
		if (PARTICLES.isEmpty()) return;
		Config config = Config.instance;
		Vec3 right = new Vec3(camera.leftVector()).scale(-1);
		Vec3 up = new Vec3(camera.upVector());
		int color = config.particleTheme ? IceUi.accent() : config.particleColor;
		float[][] shape = SHAPES[config.particleShape];
		List<Particle> shown = List.copyOf(PARTICLES);
		Gizmos.addGizmo((primitives, alpha) -> {
			for (Particle particle : shown) {
				Vec3 center = particle.previous.lerp(particle.pos, partial);
				float opacity = 1 - particle.age();
				sprite(primitives, center, right, up, shape, 0.07, ARGB.color(opacity * 0.9F, color));
				if (config.particleGlow) {
					sprite(primitives, center, right, up, SHAPES[2], 0.11, ARGB.color(opacity * 0.16F, color));
					sprite(primitives, center, right, up, SHAPES[2], 0.17, ARGB.color(opacity * 0.1F, color));
				}
			}
		});
	}

	static void sprite(GizmoPrimitives primitives, Vec3 center, Vec3 right, Vec3 up, float[][] shape, double size, int color) {
		Vec3[] v = new Vec3[shape.length];
		for (int i = 0; i < v.length; i++) v[i] = center.add(right.scale(shape[i][0] * size)).add(up.scale(shape[i][1] * size));
		for (int i = 0; i < v.length; i += 2) primitives.addQuad(center, v[i], v[i + 1], v[(i + 2) % v.length], color);
	}

	/** Whether Hand View swings this item its own way. */
	public static boolean swings(InteractionHand hand, ItemStack stack) {
		Config config = Config.instance;
		return config.handView && config.swingStyle > 0 && !stack.isEmpty() && (hand == InteractionHand.MAIN_HAND || config.offHandToo);
	}

	/** Turns the held item around the point where the game places it. */
	public static void swing(PoseStack pose, InteractionHand hand, ItemStack stack, float swing, float side) {
		float spin = (Util.getMillis() - switched) / 700F;
		if (Config.instance.handSpin && hand == InteractionHand.MAIN_HAND && spin < 1 && !stack.isEmpty()) {
			pose.translate(0, 0.1F * Mth.sin(spin * Mth.PI), 0);
			pose.mulPose(Axis.XP.rotationDegrees(360 * spin * spin * (3 - 2 * spin)));
		}
		if (!swings(hand, stack)) return;
		float t = Mth.sin(swing * Mth.HALF_PI), wave = Mth.sin(t * t * Mth.PI) * Mth.sin(Mth.sqrt(t) * Mth.PI);
		switch (Config.instance.swingStyle) {
			case 1 -> {
				pose.mulPose(Axis.XP.rotationDegrees(-108 * wave));
				pose.mulPose(Axis.ZP.rotationDegrees(36 * side * wave));
				pose.mulPose(Axis.YP.rotationDegrees(-36 * side * wave));
			}
			case 2 -> {
				pose.translate(0.14F * side, 0.17F, -0.18F);
				pose.mulPose(Axis.YP.rotationDegrees(60 * side));
				pose.mulPose(Axis.ZP.rotationDegrees(-60 * side));
				pose.mulPose(Axis.XP.rotationDegrees(-90 - 144 * wave));
			}
			case 3 -> {
				pose.translate(-0.15F * side * wave, 0, -0.3F * wave);
				pose.mulPose(Axis.XP.rotationDegrees(-20 * wave));
			}
			default -> pose.mulPose(Axis.XP.rotationDegrees(360 * t));
		}
	}

	/** Whether you see your own player. */
	static boolean showsBody(Minecraft mc) {
		return Freecam.active() ? Config.instance.showBody : Spectate.viewing() || !mc.options.getCameraType().isFirstPerson();
	}

	private static void renderHat(Minecraft mc, float partial) {
		Config config = Config.instance;
		LocalPlayer player = mc.player;
		if (!config.chinaHat || !showsBody(mc) || player.isInvisible() || player.getPose() != Pose.STANDING && player.getPose() != Pose.CROUCHING) return;
		boolean aiming = IceMiner.isAiming() && IceMiner.silent();
		float yaw = aiming ? IceMiner.yaw(partial) : player.getViewYRot(partial);
		float pitch = aiming ? IceMiner.pitch(partial) : player.getViewXRot(partial);
		boolean helmet = !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
		// The head turns around the neck, 0.21 below the eyes, and is 0.47 tall.
		Vec3 up = Vec3.directionFromRotation(pitch - 90, yaw);
		Vec3 forward = Vec3.directionFromRotation(pitch, yaw);
		Vec3 side = forward.cross(up);
		Vec3 base = player.getPosition(partial).add(0, player.getEyeHeight() - 0.21, 0).add(up.scale(helmet ? 0.56 : 0.47));
		double radius = helmet ? 0.6 : 0.52;
		Gizmos.addGizmo((primitives, alpha) -> {
			Vec3 tip = base.add(up.scale(0.29));
			Vec3 previous = base.add(forward.scale(radius));
			for (int i = 1; i <= HAT_SEGMENTS; i++) {
				double angle = Math.PI * 2 * i / HAT_SEGMENTS;
				Vec3 next = base.add(forward.scale(Math.cos(angle) * radius)).add(side.scale(Math.sin(angle) * radius));
				int color = config.hatTheme ? themeColor(Math.sin(angle) * 2) : config.hatColor;
				BreakVisuals.face(primitives, tip, previous, next, tip, ARGB.color(0.78F, color));
				primitives.addLine(previous, next, ARGB.opaque(color), 2);
				previous = next;
			}
		});
	}

	static void crosshair(GuiGraphics g, DeltaTracker delta, HudElement vanilla) {
		Minecraft mc = Minecraft.getInstance();
		Config config = Config.instance;
		if (!config.crosshair || mc.player == null || mc.player.isSpectator() || !mc.options.getCameraType().isFirstPerson()) {
			vanilla.render(g, delta);
			return;
		}
		int color = ARGB.opaque(config.crosshairTheme ? IceUi.accent() : config.crosshairColor);
		float x = g.guiWidth() / 2F, y = g.guiHeight() / 2F, size = (float) config.crosshairSize;
		g.nextStratum();
		if (config.crosshairStyle == 1) {
			float pixel = size / 2 / (float) mc.getWindow().getGuiScale();
			g.pose().pushMatrix();
			g.pose().translate(x - pixel / 2, y - pixel / 2);
			g.pose().scale(pixel, pixel);
			g.fill(0, 0, 1, 1, color);
			g.fill(2, 0, 6, 1, color);
			g.fill(-5, 0, -1, 1, color);
			g.fill(0, 2, 1, 6, color);
			g.fill(0, -5, 1, -1, color);
			g.pose().popMatrix();
		} else if (config.crosshairStyle == 2) {
			MenuDraw.shape(g, x - size / 4, y - size / 4, size / 2, size / 2, size / 4, false, color);
		} else {
			MenuDraw.shape(g, x - size, y - size, size * 2, size * 2, size, true, ARGB.color(0.35F, color));
			float charge = mc.player.getAttackStrengthScale(delta.getGameTimeDeltaPartialTick(true));
			for (int i = 0; i < RING_SEGMENTS * charge; i++) {
				double angle = Mth.TWO_PI * i / RING_SEGMENTS - Math.PI / 2;
				MenuDraw.shape(g, x + (float) Math.cos(angle) * (size - 0.5F) - 0.6F, y + (float) Math.sin(angle) * (size - 0.5F) - 0.6F, 1.2F, 1.2F, 0.6F, false, color);
			}
		}
	}

	/** Whether No Render is on together with one of its options. */
	public static boolean hides(boolean option) {
		return Config.instance.noRender && option;
	}

	private static void tickTime(Minecraft mc) {
		Config config = Config.instance;
		if (!config.ambience || config.ambienceTime == 0) {
			time = -1;
			return;
		}
		double goal = switch (config.ambienceTime) {
			case 1 -> 1000;
			case 2 -> 12300;
			case 3 -> 18000;
			default -> config.customTime;
		};
		if (time < 0) time = mc.level.getDayTime() % DAY;
		time += (goal - time) * 0.1;
	}

	public static long dayTime(long original) {
		return time < 0 ? original : original - original % DAY + (long) time;
	}

	/** Forced rain or thunder strength, or the server's own. */
	public static float weather(float original, boolean thunder) {
		Config config = Config.instance;
		return !config.ambience || config.ambienceWeather == 0 ? original : config.ambienceWeather > (thunder ? 2 : 1) ? 1 : 0;
	}

	public static int fogColor(int original) {
		Config config = Config.instance;
		return config.ambience && config.customFog ? ARGB.opaque(config.fogTheme ? IceUi.accent() : config.fogColor) : original;
	}
}
