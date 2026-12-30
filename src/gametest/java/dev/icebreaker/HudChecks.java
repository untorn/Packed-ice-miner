package dev.icebreaker;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;

/** The HUD editor with the real mouse handling; runs alone with -Dhud=true. */
public final class HudChecks {
	/** A panel as it was; its real size may only be asked for on the game's thread. */
	private record Seen(int x, int y, int width, int height, double size, int pinX, boolean changed) {
		static Seen of(Hud.Box box) {
			return new Seen(box.x, box.y, box.width(), box.height(), box.size, box.pinX, box.changed());
		}
	}

	private static ClientGameTestContext context;

	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
		System.out.println("[HudChecks] ok: " + message);
	}

	private static List<Seen> boxes(Hud.Part part) {
		return context.computeOnClient(mc -> Hud.shown(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()).stream().filter(box -> part == null || box.part == part).map(Seen::of).toList());
	}

	private static Seen box(Hud.Part part) {
		return boxes(part).getFirst();
	}

	private static void to(double x, double y) {
		context.getInput().setCursorPos(x * 2, y * 2);
		context.waitTicks(3);
	}

	private static void drag(Hud.Part part, double x, double y, String shot) {
		Seen box = box(part);
		double grabX = box.width() * 0.4, grabY = box.height() * 0.4;
		to(box.x() + grabX, box.y() + grabY);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		to(box.x() + grabX + 10, box.y() + grabY - 10);
		to(x + grabX, y + grabY);
		if (shot != null) shot(shot);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	private static void shot(String name) {
		context.waitTicks(8);
		context.takeScreenshot("hud-" + name);
	}

	private static void chat() {
		context.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
		context.waitTicks(3);
	}

	public static void run(ClientGameTestContext test) {
		context = test;
		Config.instance = new Config();
		context.getInput().resizeWindow(1920, 1080);
		context.runOnClient(mc -> {
			mc.options.renderDistance().set(3);
			mc.options.simulationDistance().set(5);
			mc.options.framerateLimit().set(40);
			mc.options.guiScale().set(2);
			mc.resizeGui();
			Config.instance.menuTheme = 10;
			Config.instance.menuScale = 1.2;
			Config.instance.hudDurability = Config.instance.hudEta = true;
		});
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("fill -6 100 -6 6 100 6 stone");
			server.runCommand("tp @a 0.5 101 0.5 180 0");
			server.runCommand("give @a diamond_pickaxe");
			world.getConnection().waitForChunksRender(false, 1200);
			context.waitTicks(10);
			context.runOnClient(mc -> {
				Config.instance.notifications = false;
				IceMiner.setEnabled(mc, true);
				check(IceMiner.isEnabled(), "mining, so its panel shows");
			});
			server.runCommand("tellraw @a {\"text\":\"Click this line of the chat to fill in a command\",\"click_event\":{\"action\":\"suggest_command\",\"command\":\"/hello\"}}");
			chat();
			to(480, 330);
			shot("chat");

			Seen start = box(Hud.Part.MAIN);
			to(30, 494);
			check(start.x() + start.width() > 30 && start.y() + start.height() > 494, "the panel lies over the last chat line");
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(3);
			context.runOnClient(mc -> {
				try {
					var input = ChatScreen.class.getDeclaredField("input");
					input.setAccessible(true);
					check(((EditBox) input.get(mc.gui.screen())).getValue().equals("/hello"), "a click without a drag still reaches the link in the chat");
				} catch (ReflectiveOperationException e) {
					throw new AssertionError(e);
				}
			});
			check(Config.instance.hudX == -1, "and moves nothing");
			shot("hover");

			int middle = (960 - start.width()) / 2;
			drag(Hud.Part.MAIN, middle + 3, 200, "drag");
			Seen box = box(Hud.Part.MAIN);
			check(box.x() == middle && Math.abs(box.y() - 200) <= 5, "it snaps to the middle of the screen: " + box.x() + " " + box.y());
			check(Config.instance.hudX == Hud.CENTER, "the middle is what is saved: " + Config.instance.hudX);
			context.runOnClient(mc -> {
				try {
					check(Files.readString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("packed-ice-miner.json")).contains("\"hudX\": " + Hud.CENTER), "it is in the config file");
				} catch (java.io.IOException e) {
					throw new AssertionError(e);
				}
			});

			context.getInput().scroll(1);
			context.waitTicks(1);
			context.getInput().scroll(1);
			context.waitTicks(3);
			box = box(Hud.Part.MAIN);
			check(box.size() == 1.1 && Math.abs(box.x() + box.width() / 2 - 480) <= 1, "two steps of the wheel make it 110% around the middle: " + box.size());
			shot("size");

			int width = box.width();
			to(box.x() + box.width(), box.y() + box.height());
			context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			to(box.x() + box.width() + 25, box.y() + box.height() + 25);
			shot("corner");
			context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(2);
			box = box(Hud.Part.MAIN);
			check(box.size() > 1.2 && box.width() > width, "the corner makes it bigger: " + box.size());

			to(box.x() + 20, box.y() + 20);
			float[] pill = context.computeOnClient(mc -> HudEditor.pill(Hud.shown(960, 540).getFirst()));
			to(pill[0] + 16 + 42 / 2F, pill[1] + 8);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(3);
			check(box(Hud.Part.MAIN).size() == 1 && box(Hud.Part.MAIN).pinX() == Hud.CENTER, "the percentage goes back to 100% and keeps the place");

			drag(Hud.Part.MAIN, 960 - start.width() - 2, 300, "edge");
			box = box(Hud.Part.MAIN);
			check(box.x() + box.width() == 952, "it keeps a margin to the side: " + box.x());
			context.getInput().resizeWindow(1280, 720);
			context.waitTicks(5);
			box = box(Hud.Part.MAIN);
			check(box.x() + box.width() == 632, "it stays at that side in a smaller window: " + box.x());
			context.getInput().resizeWindow(1920, 1080);
			context.waitTicks(5);
			box = box(Hud.Part.MAIN);
			check(box.x() + box.width() == 952, "and in the old one: " + box.x());

			to(box.x() + 20, box.y() + 20);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(3);
			box = box(Hud.Part.MAIN);
			check(!box.changed() && box.x() == start.x() && box.y() == start.y(), "a right click puts it back");

			drag(Hud.Part.MAIN, 200, 120, null);
			drag(Hud.Part.MAIN, start.x() + 2, start.y() - 3, null);
			check(Config.instance.hudX == -1 && Config.instance.hudY == -1, "dropped at its first place it is automatic again");

			context.runOnClient(mc -> Config.instance.hudSplit = Config.instance.hudDiagnostics = true);
			context.waitTicks(3);
			Seen stats = box(Hud.Part.STATS);
			drag(Hud.Part.STATS, stats.x() + 40, stats.y() + 14, "split");
			List<Seen> boxes = boxes(null);
			check(boxes.size() >= 5 && boxes.stream().noneMatch(a -> boxes.stream().anyMatch(b -> a != b && a.x() < b.x() + b.width() && b.x() < a.x() + a.width() && a.y() < b.y() + b.height() && b.y() < a.y() + a.height())),
				"a panel dropped on another one moves beside it");
			shot("beside");

			context.runOnClient(mc -> Config.instance.hudEditor = false);
			drag(Hud.Part.TOOL, 400, 100, "off");
			check(Config.instance.hudToolX == -1, "switched off, the chat moves nothing");
			context.runOnClient(mc -> {
				Config.instance.hudEditor = true;
				Hud.resetLayout();
				IceMiner.setEnabled(mc, false);
				mc.gui.setScreen(null);
			});
			check(Config.instance.hudStatsX == -1, "Reset Layout");
			context.waitTicks(20);
			chat();
			shot("nothing");
			context.runOnClient(mc -> {
				check(Hud.shown(960, 540).isEmpty(), "without a panel there is nothing to edit");
				mc.gui.setScreen(new HudEditor(new ClickGui()));
			});
			context.waitTicks(3);
			drag(Hud.Part.ORDERS, 420, 60, "menu");
			check(Config.instance.dropHudX != -1, "from the menu every panel can be moved");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(3);
			context.runOnClient(mc -> {
				check(mc.gui.screen() instanceof ClickGui, "Esc goes back to the menu");
				mc.gui.setScreen(null);
			});
		}
	}
}
