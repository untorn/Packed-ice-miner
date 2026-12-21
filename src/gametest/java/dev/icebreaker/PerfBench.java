package dev.icebreaker;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;

public final class PerfBench {
	private static double[] frames(ClientGameTestContext context, TestServerContext server, int ticks, boolean busy) {
		return frames(context, ticks, busy ? t -> {
			if (t % 2 == 0) server.runCommand("fill -17 101 -44 -17 101 -14 " + (t % 4 == 0 ? "redstone_block" : "air"));
			server.runCommand("summon tnt -6 124 -34 {fuse:1}");
			server.runCommand("summon tnt 6 124 -34 {fuse:1}");
		} : t -> {});
	}

	private static double[] frames(ClientGameTestContext context, int ticks, java.util.function.IntConsumer tick) {
		java.util.List<Double> times = new java.util.ArrayList<>();
		for (int t = 0; t < ticks; t++) {
			tick.accept(t);
			context.waitTick();
			boolean warm = t >= ticks / 4;
			context.runOnClient(mc -> {
				for (int i = 0; i < 3; i++) {
					long start = System.nanoTime();
					if (mc.level == null) mc.gameRenderer.render(mc.getDeltaTracker(), true);
					else try (var ignored = mc.levelRenderer.collectPerFrameGizmos()) {
						mc.gameRenderer.render(mc.getDeltaTracker(), true);
					}
					mc.getMainRenderTarget().blitToScreen();
					GL11.glFinish();
					if (warm) times.add((System.nanoTime() - start) / 1e6);
					mc.getWindow().updateDisplay(null);
				}
			});
		}
		times.sort(null);
		return new double[] {times.stream().mapToDouble(d -> d).average().orElse(0), times.get(times.size() * 95 / 100)};
	}

	private static void report(String name, double[] r) {
		System.out.printf(java.util.Locale.ROOT, "[Bench] %-26s mean %.2f ms (%.0f fps)  p95 %.2f ms%n", name, r[0], 1000 / r[0], r[1]);
	}

	private static void set(boolean on, Consumer<Config> only) {
		Config c = Config.instance;
		c.farmMode = on;
		c.farmTnt = c.farmItems = c.farmXp = c.farmFalling = c.farmExplosions = c.farmBlocks = c.farmNotes = c.farmPistons = c.farmSounds = only == null;
		c.farmRedstone = only == null ? 2 : 0;
		if (only != null) only.accept(c);
	}

	public static void run(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
			mc.options.renderDistance().set(10);
			Config.instance.menuTheme = 0;
			mc.getWindow().setWindowed(1920, 1080);
		});
		// The home screen against Minecraft's title screen, before any world is loaded.
		context.runOnClient(mc -> mc.setScreen(new net.minecraft.client.gui.screens.TitleScreen()));
		context.waitTicks(20);
		report("home screen", frames(context, 40, t -> {}));
		context.runOnClient(mc -> {
			Config.instance.homeScreen = false;
			mc.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
		});
		context.waitTicks(20);
		report("title screen", frames(context, 40, t -> {}));
		context.runOnClient(mc -> {
			Config.instance.homeScreen = true;
			mc.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(mc.screen, mc.options));
		});
		context.waitTicks(20);
		report("options, restyled", frames(context, 40, t -> {}));
		context.runOnClient(mc -> Config.instance.menuRestyle = false);
		report("options, vanilla", frames(context, 40, t -> {}));
		context.runOnClient(mc -> Config.instance.menuRestyle = true);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			for (String command : new String[] {"gamemode creative @a", "gamerule spawn_mobs false", "gamerule max_block_modifications 200000", "fill -20 98 -60 20 100 4 stone", "fill -20 101 -60 20 118 4 air",
				"tp @a 0.5 106 0.5 180 18"}) server.runCommand(command);
			world.getClientWorld().waitForChunksRender(false, 1200);
			context.waitTicks(40);
			context.runOnClient(mc -> System.out.println("[Bench] size " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight()));
			report("empty world", frames(context, server, 40, false));
			// Menu cost on an empty scene.
			context.runOnClient(mc -> mc.setScreen(new ClickGui()));
			context.waitTicks(20);
			report("menu, Default", frames(context, server, 40, false));
			for (int theme = 8; theme < 12; theme++) {
				int t = theme;
				for (boolean effects : new boolean[] {false, true}) {
					context.runOnClient(mc -> {
						Config.instance.menuTheme = t;
						Config.instance.menuSnow = effects;
					});
					report("menu, " + IceUi.THEMES[t] + (effects ? " + effects" : ""), frames(context, server, 30, false));
				}
			}
			context.takeScreenshot("bench-menu");
			context.runOnClient(mc -> {
				mc.setScreen(null);
				Config.instance.menuTheme = 0;
			});
			server.runCommand("fill -16 101 -44 -2 101 -14 redstone_wire");
			for (int i = 0; i < 300; i++) server.runCommand("summon tnt " + (-14 + i % 20 * 1.5) + " " + (102.5 + i / 100 * 1.6) + " " + (-16 - i / 20 % 5 * 3) + " {fuse:30000,NoGravity:1b}");
			for (int i = 0; i < 600; i++) server.runCommand("summon item " + (-14 + i % 30) + " " + (102 + i / 300 * 1.2) + " " + (-13 - i / 30 % 10 * 2.5)
				+ " {NoGravity:1b,PickupDelay:32767,Age:-32768,Item:{id:\"cobblestone\",count:64}}");
			context.waitTicks(20);
			context.runOnClient(mc -> set(false, null));
			report("farm, off", frames(context, server, 60, true));
			context.takeScreenshot("bench-off");
			String[] names = {"TNT", "items", "explosions", "block particles", "redstone"};
			java.util.List<Consumer<Config>> only = java.util.List.of(c -> c.farmTnt = true, c -> c.farmItems = true, c -> c.farmExplosions = true, c -> c.farmBlocks = true, c -> c.farmRedstone = 2);
			for (int i = 0; i < names.length; i++) {
				var option = only.get(i);
				context.runOnClient(mc -> set(true, option));
				context.waitTicks(30);
				report("farm, only " + names[i], frames(context, server, 60, true));
			}
			context.runOnClient(mc -> set(true, null));
			context.waitTicks(30);
			report("farm, everything", frames(context, server, 60, true));
			context.takeScreenshot("bench-on");
			context.runOnClient(mc -> set(false, null));
			context.waitTicks(30);
			report("farm, off again", frames(context, server, 60, true));
			// 100 sticky pistons pushing cobblestone up and down every two ticks, next to rails and observers.
			server.runCommand("kill @e[type=!player]");
			server.runCommand("fill -20 101 -60 20 118 4 air");
			server.runCommand("fill -14 101 -40 -5 101 -31 sticky_piston[facing=up]");
			server.runCommand("fill -14 102 -40 -5 102 -31 cobblestone");
			server.runCommand("fill -3 101 -40 -3 101 -31 observer[facing=up]");
			server.runCommand("fill -1 101 -40 -1 101 -31 powered_rail");
			java.util.function.IntConsumer pistons = t -> {
				if (t % 2 == 0) server.runCommand("fill -14 100 -40 -1 100 -31 " + (t % 4 == 0 ? "redstone_block" : "stone"));
			};
			context.waitTicks(20);
			context.runOnClient(mc -> set(false, null));
			report("pistons, off", frames(context, 60, pistons));
			context.runOnClient(mc -> {
				set(true, null);
				Config.instance.farmDelay = false;
			});
			context.waitTicks(30);
			report("pistons, Farm Mode", frames(context, 60, pistons));
			context.runOnClient(mc -> {
				Config.instance.farmRedstone = 3;
				Config.instance.farmDelay = true;
			});
			context.waitTicks(30);
			report("pistons, Hide Farm + delay", frames(context, 60, pistons));
			context.takeScreenshot("bench-pistons");
			Config.instance.homeScreen = false; // the test framework wants to end on the vanilla title screen
			System.out.println("[Bench] done");
		}
	}
}
