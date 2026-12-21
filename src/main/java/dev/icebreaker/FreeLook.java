package dev.icebreaker;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

public final class FreeLook {
	private static LocalPlayer owner;
	private static CameraType previous;
	private static boolean held;
	private static float yaw, pitch;

	private FreeLook() {
	}

	public static boolean active() {
		return owner != null && owner == Minecraft.getInstance().player && owner.level() == Minecraft.getInstance().level;
	}

	static void tick(Minecraft mc) {
		if (owner != null && (!active() || !owner.isAlive() || held && !PackedIceMiner.FREELOOK_KEY.isDown())) {
			disable(mc);
		}
		Config config = Config.instance;
		if (PackedIceMiner.pressed(PackedIceMiner.FREELOOK_KEY) && mc.screen == null
			&& (!config.lookHold || PackedIceMiner.FREELOOK_KEY.isDown())) {
			setEnabled(mc, !active());
			held = active() && config.lookHold;
		}
		if (!active() || mc.screen != null || !config.arrowControl || !mc.isWindowActive()) {
			return;
		}
		var window = mc.getWindow();
		float dx = (float) config.arrowSpeed * ((InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT) ? 1 : 0)
			- (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT) ? 1 : 0));
		float dy = (float) config.arrowSpeed * ((InputConstants.isKeyDown(window, GLFW.GLFW_KEY_DOWN) ? 1 : 0)
			- (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_UP) ? 1 : 0));
		if (config.lookCamera) {
			owner.setYRot(owner.getYRot() + dx);
			owner.setXRot(Mth.clamp(owner.getXRot() + dy, -90, 90));
		} else {
			yaw += dx;
			pitch = Mth.clamp(pitch + dy, -90, 90);
		}
	}

	static void setEnabled(Minecraft mc, boolean enabled) {
		if (!enabled) {
			disable(mc);
			return;
		}
		if (mc.player == null || !mc.player.isAlive()) {
			return;
		}
		if (Freecam.active()) {
			Freecam.setEnabled(mc, false);
		}
		Spectate.setEnabled(mc, false);
		owner = mc.player;
		yaw = owner.getYRot();
		pitch = owner.getXRot();
		if (Config.instance.thirdPerson) {
			previous = mc.options.getCameraType();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
	}

	static void disable(Minecraft mc) {
		if (owner == null) {
			return;
		}
		owner = null;
		held = false;
		if (previous != null) {
			mc.options.setCameraType(previous);
			previous = null;
		}
		Config.save();
	}

	public static boolean rotatesView() {
		return active() && (Config.instance.lookCamera || Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_BACK);
	}

	public static float yaw() {
		return yaw;
	}

	public static float pitch() {
		return pitch;
	}

	/** Mouse input, scaled like vanilla's Entity.turn. */
	public static void turn(double dx, double dy) {
		double scale = 0.15 * Config.instance.lookSensitivity;
		yaw += (float) (dx * scale);
		pitch = Mth.clamp(pitch + (float) (dy * scale), -90, 90);
	}

	/** True while the mouse turns the player instead of the camera, so automation must not steer it. */
	public static boolean movesPlayer() {
		return active() && !Config.instance.lookCamera;
	}

	public static boolean scroll(double delta) {
		Config config = Config.instance;
		if (!active() || !config.scrollDistance) {
			return false;
		}
		config.lookDistance = Mth.clamp(Math.round(config.lookDistance * 2 - delta) / 2.0, 1, 20);
		Hud.notify("FreeLook distance " + config.lookDistance, Hud.ON);
		return true;
	}
}
