package dev.icebreaker;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;

/** The key of every module and what stops the miner; runs alone with -Dmodules=true. */
public final class ModuleChecks {
	private static ClientGameTestContext context;
	private static TestServerContext server;

	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
		System.out.println("[ModuleChecks] ok: " + message);
	}

	public static int keys() {
		return PackedIceMiner.MODULE_KEYS.size();
	}

	private static void press(KeyMapping key) {
		context.runOnClient(mc -> KeyMapping.click(InputConstants.getKey(key.saveString())));
		context.waitTicks(2);
	}

	private static void bind(KeyMapping key, String name) {
		context.runOnClient(mc -> {
			key.setKey(name == null ? InputConstants.UNKNOWN : InputConstants.getKey("key.keyboard." + name));
			KeyMapping.resetMapping();
		});
	}

	/** Heals, starts mining, runs a command and tells what the miner says afterwards; "mining" when it goes on. */
	private static String after(String command) {
		context.waitTicks(25);
		server.runCommand("effect give @a instant_health 1 10 true");
		context.waitTicks(5);
		context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
		context.waitTicks(3);
		if (!context.computeOnClient(mc -> IceMiner.isEnabled())) throw new AssertionError("the miner did not start before " + command);
		server.runCommand(command);
		context.waitTicks(8);
		return context.computeOnClient(mc -> IceMiner.isEnabled() ? "mining" : Hud.latest().text());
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
			mc.resizeDisplay();
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			server = world.getServer();
			world.getClientWorld().waitForChunksRender(false, 1200);
			check(PackedIceMiner.MODULE_KEYS.size() + 7 == Config.MODULES.length - 1, "every module but Block Rules has an on/off key");
			PackedIceMiner.MODULE_KEYS.forEach((module, key) -> {
				int index = List.of(Config.MODULES).indexOf(module);
				String name = context.computeOnClient(mc -> net.minecraft.network.chat.Component.translatable(key.getName()).getString());
				bind(key, "k");
				String before = Config.exportModule(index);
				press(key);
				String on = Config.exportModule(index), told = Hud.latest().text();
				press(key);
				if (before.equals(on) || !before.equals(Config.exportModule(index)) || !told.startsWith(name + " o")) throw new AssertionError(module + ": " + told + "\n" + before + "\n" + on);
				bind(key, null);
			});
			check(true, "each key switches its module on and off and says so");

			KeyMapping esp = PackedIceMiner.MODULE_KEYS.get("esp");
			bind(esp, "k");
			String shared = Config.exportModule(List.of(Config.MODULES).indexOf("esp"));
			bind(esp, null);
			context.runOnClient(mc -> Config.paste(shared));
			check(shared.contains("\"key\":\"k\"") && esp.saveString().equals("key.keyboard.k"), "a copied module brings its key");
			context.runOnClient(mc -> mc.setScreen(new ClickGui()));
			context.waitTicks(3);
			press(esp);
			check(!Config.instance.esp, "a key does nothing while a menu is open");
			pictures();
			bind(esp, null);

			server.runCommand("gamemode survival @a");
			server.runCommand("difficulty normal");
			server.runCommand("clear @a");
			server.runCommand("give @a diamond_pickaxe");
			server.runCommand("execute at @a run summon cow ~3 ~ ~ {NoAI:1b,Invulnerable:1b}");
			String hit = "execute as @a run damage @s 2 mob_attack by @e[type=cow,limit=1]", fall = "execute as @a run damage @s 2 fall", hurt = "execute as @a run damage @s 13 fall";
			String said = after(hit);
			check(said.equals("Miner off: you were attacked"), "being hit stops the miner: " + said);
			said = after(fall);
			check(said.equals("mining"), "a small fall does not: " + said);
			said = after(hurt);
			check(said.equals("Miner off: low health"), "low health does: " + said);
			Config.instance.stopAttacked = Config.instance.stopLowHealth = false;
			said = after(hit);
			check(said.equals("mining"), "Stop When Attacked off keeps mining: " + said);
			said = after(hurt);
			check(said.equals("mining"), "Stop At Low Health off keeps mining: " + said);
			said = after("give @a cobblestone 2240");
			check(said.equals("mining"), "a full inventory only stops it when asked to: " + said);
			context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
			server.runCommand("clear @a cobblestone");
			Config.instance.stopFull = true;
			said = after("give @a cobblestone 2176");
			check(said.equals("mining"), "one free slot is not full: " + said);
			said = after("give @a cobblestone 64");
			check(said.equals("Miner off: inventory full"), "a full inventory stops the miner: " + said);
		}
	}

	private static void pictures() {
		String[][] looks = {{"0", "true"}, {"10", "true"}, {"10", "false"}};
		for (int look = 0; look < looks.length; look++) {
			int now = look;
			for (int page : new int[] {-1, 0, 4, 18, 22}) {
				context.runOnClient(mc -> {
					Config.instance.menuTheme = Integer.parseInt(looks[now][0]);
					Config.instance.iosLook = Boolean.parseBoolean(looks[now][1]);
					ClickGui gui = new ClickGui();
					mc.setScreen(gui);
					call(gui, "category", page < 0 ? 6 : 1);
					call(gui, "selectPage", page);
				});
				context.waitTicks(3);
				if (page >= 0) context.runOnClient(mc -> mc.screen.mouseScrolled(mc.getWindow().getGuiScaledWidth() * 0.8, mc.getWindow().getGuiScaledHeight() * 0.5, 0, -100));
				context.waitTicks(25);
				context.takeScreenshot("keys-" + look + "-" + page);
			}
		}
		context.runOnClient(mc -> {
			mc.setScreen(null);
			Config.instance = new Config();
		});
		context.waitTicks(3);
	}

	private static void call(ClickGui gui, String name, int value) {
		try {
			var method = ClickGui.class.getDeclaredMethod(name, int.class);
			method.setAccessible(true);
			method.invoke(gui, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
