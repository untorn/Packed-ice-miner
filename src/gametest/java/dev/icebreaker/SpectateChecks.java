package dev.icebreaker;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.platform.InputConstants;

public final class SpectateChecks {
	private static final int ID = 987654;

	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
		System.out.println("[SpectateChecks] ok: " + message);
	}

	private static Vec3 camera(Minecraft mc) {
		return mc.gameRenderer.mainCamera().position();
	}

	private static void view(ClientGameTestContext context, int view, boolean free) {
		context.runOnClient(mc -> {
			Config.instance.spectateView = view;
			Config.instance.spectateFree = free;
		});
		context.waitTicks(4);
	}

	public static void run(ClientGameTestContext context, TestServerContext server) {
		String original = context.computeOnClient(mc -> Config.export());
		Vec3 home = context.computeOnClient(mc -> mc.player.position());
		context.runOnClient(mc -> {
			Config.instance.spectateName = "";
			Spectate.setEnabled(mc, true);
			check(!Spectate.enabled(), "needs a player name");
			Config.instance.spectateName = "watched_player";
			Config.instance.spectateSmooth = false;
			Config.instance.spectateWalls = true;
			Spectate.setEnabled(mc, true);
			check(Spectate.enabled() && !Spectate.viewing(), "waits for a missing player");
		});
		context.runOnClient(mc -> {
			RemotePlayer other = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "Watched_Player"));
			other.setId(ID);
			other.setNoGravity(true);
			other.snapTo(mc.player.getX() + 6, mc.player.getY() + 1, mc.player.getZ() + 3, 70, 15);
			other.setYHeadRot(70);
			other.setOldPosAndRot();
			mc.level.addEntity(other);
		});
		context.waitTicks(4);
		view(context, 0, false);
		context.runOnClient(mc -> {
			Entity other = mc.level.getEntity(ID);
			var camera = mc.gameRenderer.mainCamera();
			check(Spectate.viewing(), "finds the player when they appear, ignoring capitals");
			check(camera(mc).distanceTo(other.getEyePosition()) < 0.05, "first person looks from their eyes");
			check(Math.abs(camera.yRot() - 70) < 1 && Math.abs(camera.xRot() - 15) < 1, "locked camera follows where they look");
			check(Spectate.hides(other), "their body is hidden in first person");
		});
		context.takeScreenshot("spectate-first");
		view(context, 1, false);
		context.runOnClient(mc -> check(Math.abs(camera(mc).distanceTo(mc.level.getEntity(ID).getEyePosition()) - 4) < 0.1
			&& !Spectate.hides(mc.level.getEntity(ID)), "third person stays at the chosen distance"));
		context.takeScreenshot("spectate-third");
		view(context, 2, false);
		context.runOnClient(mc -> {
			Vec3 toCamera = camera(mc).subtract(mc.level.getEntity(ID).getEyePosition()).normalize();
			check(toCamera.dot(Vec3.directionFromRotation(15, 70)) > 0.99, "front view faces them");
		});
		context.takeScreenshot("spectate-front");
		view(context, 1, true);
		float yaw = context.computeOnClient(mc -> mc.gameRenderer.mainCamera().yRot());
		float own = context.computeOnClient(mc -> mc.player.getYRot());
		// Vanilla ignores the first move after grabbing the mouse.
		context.getInput().moveCursor(1, 0);
		context.waitTick();
		context.getInput().moveCursor(200, 0);
		context.getInput().holdKeyFor(InputConstants.KEY_W, 8);
		context.waitTicks(3);
		context.runOnClient(mc -> {
			check(Math.abs(mc.gameRenderer.mainCamera().yRot() - yaw) > 3, "free camera turns with the mouse");
			check(mc.player.getYRot() == own && mc.player.position().distanceTo(home) < 0.05, "your own player stays still");
			Config.instance.spectateSmooth = true;
			mc.level.getEntity(ID).snapTo(home.x + 3, home.y + 1, home.z + 3);
		});
		context.waitTicks(30);
		context.runOnClient(mc -> {
			check(Math.abs(camera(mc).distanceTo(mc.level.getEntity(ID).getEyePosition()) - 4) < 0.2, "smooth camera catches up");
		});
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> !mc.player.isSwinging()), "clicks do nothing while watching");
		context.runOnClient(mc -> Config.instance.spectateControl = true);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> mc.player.isSwinging()), "clicks work with Control My Player");
		server.runCommand("damage @p 1");
		context.waitTicks(4);
		context.runOnClient(mc -> {
			check(!Spectate.enabled(), "damage brings your view back");
			Config.instance.spectateControl = false;
		});
		context.waitTicks(12);
		context.runOnClient(mc -> {
			Spectate.setEnabled(mc, true);
			check(Spectate.viewing(), "it can be turned on again");
			mc.level.removeEntity(ID, Entity.RemovalReason.DISCARDED);
		});
		context.waitTicks(3);
		context.runOnClient(mc -> {
			check(Spectate.enabled() && !Spectate.viewing() && camera(mc).distanceTo(mc.player.getEyePosition()) < 0.1,
				"camera returns when they leave range");
			Freecam.setEnabled(mc, true);
			check(!Spectate.enabled(), "Freecam replaces Spectate");
			Freecam.setEnabled(mc, false);
			mc.gui.setScreen(new ClickGui());
		});
		context.waitTicks(15);
		context.runOnClient(mc -> Config.instance.spectateName = "");
		dev.icebreaker.test.IceMinerTest.openSpectate(context);
		context.getInput().typeChars("Steve_1");
		context.waitTicks(15);
		context.takeScreenshot("spectate-menu");
		context.runOnClient(mc -> {
			check(Config.instance.spectateName.equals("Steve_1"), "name typed in the menu");
			mc.gui.setScreen(null);
			Config.paste(original);
			check(Config.export().equals(original), "Spectate settings restored");
		});
	}
}
