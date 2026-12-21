package dev.icebreaker;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import com.mojang.blaze3d.platform.InputConstants;

public final class VisualChecks {
	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
		System.out.println("[VisualChecks] ok: " + message);
	}

	public static void run(ClientGameTestContext context, TestServerContext server) {
		String original = context.computeOnClient(mc -> Config.export());
		server.runCommand("time set 6000");
		server.runCommand("setblock 0 102 -2 packed_ice");
		context.waitTicks(10);
		context.takeScreenshot("visuals-off");
		context.runOnClient(mc -> {
			Config c = Config.instance;
			c.blockOutline = c.jumpCircle = c.trails = c.particles = c.handView = c.noRender = c.crosshair = c.ambience = c.chinaHat = true;
			c.outlineStyle = 2;
			c.outlineColors = 3;
			c.particleCount = 40;
			c.particleRadius = 6;
			c.particlesRunning = true;
			c.customFog = true;
			c.crosshairSize = 8;
			c.ambienceTime = 3;
			c.ambienceWeather = 2;
		});
		context.waitTicks(70);
		context.takeScreenshot("visuals-first-person");
		check(context.computeOnClient(mc -> mc.level.getOverworldClockTime() % 24000 > 17000 && mc.level.getRainLevel(1) == 1 && mc.level.getThunderLevel(1) == 0), "Ambience changes the client's time and weather");
		check(server.computeOnServer(s -> s.overworld().getOverworldClockTime() % 24000 < 7000 && s.overworld().getRainLevel(1) == 0), "the server keeps its own time and weather");
		check(context.computeOnClient(mc -> Visuals.particles()) > 20, "particles spawn around the player");
		context.runOnClient(mc -> {
			Config.instance.ambienceWeather = 1;
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		context.getInput().holdKeyFor(InputConstants.KEY_SPACE, 2);
		context.waitTicks(6);
		check(context.computeOnClient(mc -> Visuals.waves()) == 0, "no wave in the air when set to Land");
		context.waitTicks(9);
		context.takeScreenshot("visuals-shockwave");
		check(context.computeOnClient(mc -> Visuals.waves()) == 1, "landing makes one wave");
		context.runOnClient(mc -> {
			Config.instance.jumpStyle = 1;
			Config.instance.particleShape = 1;
		});
		server.runCommand("tp @a -6 101 6 180 15");
		context.waitTicks(5);
		context.getInput().holdKeyFor(InputConstants.KEY_D, 20);
		context.getInput().holdKey(InputConstants.KEY_D);
		context.getInput().holdKeyFor(InputConstants.KEY_SPACE, 2);
		context.waitTicks(14);
		context.takeScreenshot("visuals-ripple-trail");
		context.getInput().releaseKey(InputConstants.KEY_D);
		check(context.computeOnClient(mc -> Visuals.trail()) > 5, "trail follows the player");
		check(context.computeOnClient(mc -> Visuals.hides(Config.instance.hideFire)), "No Render hides fire");
		context.runOnClient(mc -> {
			Config.instance.iosLook = false;
			Hud.notify("Classic look", Hud.ON);
		});
		context.waitTicks(10);
		context.takeScreenshot("classic-notification");
		server.runCommand("setblock 0 102 -2 air");
		server.runCommand("tp @a 0.5 101 0.5 180 35");
		context.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			Config.paste(original);
		});
		context.waitTicks(3);
		check(context.computeOnClient(mc -> Visuals.waves() + Visuals.particles() + Visuals.trail() == 0
			&& mc.level.getRainLevel(1) == 0), "turning them off clears everything");
	}
}
