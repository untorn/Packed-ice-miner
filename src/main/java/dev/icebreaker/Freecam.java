package dev.icebreaker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

public final class Freecam {
	private static LocalPlayer owner;
	private static Vec3 position;
	private static Vec3 velocity;
	private static long lastFrame;
	private static float yaw, pitch;
	private static Input held;

	private Freecam() {
	}

	public static boolean active() {
		return owner != null && owner == Minecraft.getInstance().player && owner.level() == Minecraft.getInstance().level;
	}

	static void tick(Minecraft mc) {
		if (owner != null && (!active() || !owner.isAlive())) {
			setEnabled(mc, false);
		}
		if (PackedIceMiner.pressed(PackedIceMiner.FREECAM_KEY)) {
			if (mc.gui.screen() == null) {
				setEnabled(mc, !active());
			}
		}
		if (active() && (mc.gui.screen() != null || !mc.isWindowActive())) {
			held = Input.EMPTY;
		}
	}

	static void setEnabled(Minecraft mc, boolean enabled) {
		if (!enabled) {
			owner = null;
			held = Input.EMPTY;
			Config.save();
			return;
		}
		if (mc.player == null || !mc.player.isAlive()) {
			return;
		}
		FreeLook.disable(mc);
		Spectate.setEnabled(mc, false);
		owner = mc.player;
		position = owner.getEyePosition();
		velocity = Vec3.ZERO;
		lastFrame = System.nanoTime();
		yaw = owner.getYRot();
		pitch = owner.getXRot();
		Options keys = mc.options;
		held = Config.instance.keepInput && mc.gui.screen() == null ? new Input(keys.keyUp.isDown(), keys.keyDown.isDown(),
			keys.keyLeft.isDown(), keys.keyRight.isDown(), keys.keyJump.isDown(), keys.keyShift.isDown(), keys.keySprint.isDown()) : Input.EMPTY;
	}

	public static Input bodyInput() {
		return held;
	}

	public static Vec3 update(Minecraft mc) {
		long now = System.nanoTime();
		double dt = Math.min((now - lastFrame) * 1.0E-9, 0.05);
		lastFrame = now;
		if (mc.gui.screen() != null || mc.isPaused() || !mc.isWindowActive()) {
			velocity = Vec3.ZERO;
			return position;
		}
		Options keys = mc.options;
		int forward = (keys.keyUp.isDown() ? 1 : 0) - (keys.keyDown.isDown() ? 1 : 0);
		int right = (keys.keyRight.isDown() ? 1 : 0) - (keys.keyLeft.isDown() ? 1 : 0);
		int up = (keys.keyJump.isDown() ? 1 : 0) - (keys.keyShift.isDown() ? 1 : 0);
		double angle = Math.toRadians(yaw);
		double sin = Math.sin(angle);
		double cos = Math.cos(angle);
		Config config = Config.instance;
		// 10 blocks/s matches creative flight; sprint doubles it.
		double speed = (keys.keySprint.isDown() ? 20 : 10) * config.flySpeed / Math.max(1, Math.sqrt(forward * forward + right * right + up * up));
		Vec3 goal = new Vec3(-sin * forward - cos * right, up * config.verticalSpeed, cos * forward - sin * right).scale(speed);
		velocity = config.smoothing ? velocity.lerp(goal, 1 - Math.exp(-Math.log(1000) * dt)) : goal;
		position = position.add(velocity.scale(dt));
		return position;
	}

	/** Mouse input, scaled like vanilla's Entity.turn. */
	public static void turn(double dx, double dy) {
		double scale = 0.15 * Config.instance.flySensitivity;
		yaw = Mth.wrapDegrees((float) (yaw + dx * scale));
		pitch = Math.clamp((float) (pitch + dy * scale), -90, 90);
	}

	public static float yaw() {
		return yaw;
	}

	public static float pitch() {
		return pitch;
	}

	public static boolean scroll(double delta) {
		Config config = Config.instance;
		if (!active() || !config.scrollSpeed) {
			return false;
		}
		double change = config.flySpeed * (Math.pow(1.15, delta) - 1);
		config.flySpeed = Math.clamp(Math.round((config.flySpeed + Math.copySign(Math.max(0.1, Math.abs(change)), delta)) * 10) / 10.0, 0.1, 50);
		Hud.notify("Freecam speed " + config.flySpeed + "x", Hud.ON);
		return true;
	}
}
