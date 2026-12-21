package dev.icebreaker;

import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Puts the camera on another player. Works only while the server sends that player, so they must be nearby. */
public final class Spectate {
	private static final int FIRST = 0, FRONT = 2;
	private static boolean enabled;
	private static AbstractClientPlayer target;
	private static Vec3 eye;
	private static float yaw, pitch;
	private static long lastFrame;

	private Spectate() {
	}

	static boolean enabled() {
		return enabled;
	}

	/** True while the camera is on the other player, false while waiting for them to come into range. */
	public static boolean viewing() {
		Minecraft mc = Minecraft.getInstance();
		return enabled && target != null && !target.isRemoved() && mc.player != null && target.level() == mc.level;
	}

	static void tick(Minecraft mc) {
		if (PackedIceMiner.pressed(PackedIceMiner.SPECTATE_KEY) && mc.gui.screen() == null) {
			setEnabled(mc, !enabled);
		}
		if (!enabled) {
			return;
		}
		if (mc.player == null || !mc.player.isAlive()) {
			setEnabled(mc, false);
			return;
		}
		if (viewing() && mc.player.hurtTime > 0) {
			setEnabled(mc, false);
			Hud.notify("You took damage, so your view is back", Hud.WARN);
			return;
		}
		String name = Config.instance.spectateName;
		if (viewing() && target.getGameProfile().name().equalsIgnoreCase(name)) {
			return;
		}
		boolean lost = target != null;
		target = nearby(mc).stream().filter(player -> player.getGameProfile().name().equalsIgnoreCase(name)).findFirst().orElse(null);
		if (target != null) {
			eye = null;
			yaw = target.getYRot();
			pitch = target.getXRot();
			Hud.notify("Spectating " + target.getGameProfile().name(), Hud.ON);
		} else if (lost) {
			Hud.notify(name + " is out of range", Hud.WARN);
		}
	}

	static void setEnabled(Minecraft mc, boolean on) {
		target = null;
		enabled = false;
		if (!on || mc.player == null || !mc.player.isAlive()) {
			return;
		}
		if (Config.instance.spectateName.isEmpty()) {
			Hud.notify("Enter a player name first", Hud.WARN);
			return;
		}
		FreeLook.disable(mc);
		if (Freecam.active()) {
			Freecam.setEnabled(mc, false);
		}
		enabled = true;
		tick(mc);
		if (target == null) {
			Hud.notify("Waiting for " + Config.instance.spectateName + " to be nearby", Hud.WARN);
		}
	}

	/** Other players the server is sending, closest first. */
	static List<AbstractClientPlayer> nearby(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			return List.of();
		}
		return mc.level.players().stream().filter(player -> player != mc.player)
			.sorted(Comparator.comparingDouble(player -> player.distanceToSqr(mc.player))).map(AbstractClientPlayer.class::cast).toList();
	}

	/** Picks the next nearby player, starting with the closest. */
	static void next(Minecraft mc) {
		List<String> names = nearby(mc).stream().map(player -> player.getGameProfile().name()).toList();
		if (!names.isEmpty()) {
			Config.instance.spectateName = names.get((names.indexOf(Config.instance.spectateName) + 1) % names.size());
		}
	}

	/** Moves the view for this frame and returns the point the camera looks from or circles around. */
	public static Vec3 update(float partial) {
		Config config = Config.instance;
		long now = System.nanoTime();
		double dt = Math.min((now - lastFrame) * 1.0E-9, 0.05);
		lastFrame = now;
		Vec3 goal = target.getEyePosition(partial);
		// Teleports jump there instead of gliding across the world.
		boolean snap = !config.spectateSmooth || eye == null || eye.distanceToSqr(goal) > 64;
		float step = snap ? 1 : (float) (1 - Math.exp(-dt * 30 / config.spectateSmoothness));
		eye = snap ? goal : eye.lerp(goal, step);
		if (!config.spectateFree) {
			yaw = Mth.rotLerp(step, yaw, target.getViewYRot(partial));
			pitch = Mth.lerp(step, pitch, target.getViewXRot(partial));
		}
		return eye;
	}

	private static boolean front() {
		return Config.instance.spectateView == FRONT && !Config.instance.spectateFree;
	}

	public static float yaw() {
		return front() ? yaw + 180 : yaw;
	}

	public static float pitch() {
		return front() ? -pitch : pitch;
	}

	public static boolean firstPerson() {
		return Config.instance.spectateView == FIRST;
	}

	/** The watched player's own body would block a first person view. */
	public static boolean hides(Entity entity) {
		return entity == target && viewing() && firstPerson();
	}

	/** Your own player stands still unless you chose to keep controlling it. */
	public static boolean blocksInput() {
		return viewing() && !Config.instance.spectateControl;
	}

	/** Mouse input, scaled like vanilla's Entity.turn. */
	public static void turn(double dx, double dy) {
		if (Config.instance.spectateFree) {
			yaw = Mth.wrapDegrees((float) (yaw + dx * 0.15));
			pitch = Math.clamp((float) (pitch + dy * 0.15), -90, 90);
		}
	}

	public static boolean scroll(double delta) {
		Config config = Config.instance;
		if (!viewing() || firstPerson()) {
			return false;
		}
		config.spectateDistance = Math.clamp(Math.round(config.spectateDistance * 2 - delta) / 2.0, 1, 20);
		Hud.notify("Spectate distance " + config.spectateDistance, Hud.ON);
		return true;
	}
}
