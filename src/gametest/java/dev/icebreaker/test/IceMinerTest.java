package dev.icebreaker.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.icebreaker.AutoWalk;
import dev.icebreaker.Survey;
import dev.icebreaker.BreakVisuals;
import dev.icebreaker.ClickGui;
import dev.icebreaker.Config;
import dev.icebreaker.FreeLook;
import dev.icebreaker.Freecam;
import dev.icebreaker.IceMiner;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.schematic.LitematicaSchematic;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.litematica.selection.AreaSelection;
import fi.dy.masa.litematica.selection.Box;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public class IceMinerTest implements FabricClientGameTest {
	private static volatile boolean refuseBreaking;
	private static volatile int refused;
	private static volatile boolean sprinted, jumped;
	private static final BlockPos WANTED = new BlockPos(2, 101, 2);

	/** The restyled title screen and Minecraft's menus behind it; the rest of the test uses the classic one. */
	private static void checkHome(ClientGameTestContext context) {
		context.waitFor(mc -> mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen);
		// Two servers that refuse the connection, so the list shows a name and a status without reaching the internet.
		context.runOnClient(mc -> {
			var servers = new net.minecraft.client.multiplayer.ServerList(mc);
			servers.load();
			servers.add(new net.minecraft.client.multiplayer.ServerData("Frozen Peaks", "127.0.0.1:1", net.minecraft.client.multiplayer.ServerData.Type.OTHER), false);
			servers.add(new net.minecraft.client.multiplayer.ServerData("Ice Factory", "127.0.0.1:2", net.minecraft.client.multiplayer.ServerData.Type.OTHER), false);
			servers.save();
			mc.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
		});
		context.waitTicks(40);
		context.takeScreenshot("home");
		context.runOnClient(mc -> check(mc.screen.children().stream().noneMatch(child -> child instanceof net.minecraft.client.gui.components.AbstractWidget widget
			&& widget.visible && widget.getMessage().equals(net.minecraft.network.chat.Component.translatable("options.accessibility"))), "the home page has no accessibility button"));
		context.clickScreenButton("menu.multiplayer");
		context.runOnClient(mc -> check(mc.screen instanceof net.minecraft.client.gui.screens.multiplayer.SafetyScreen
			|| mc.screen instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen, "Multiplayer on the home screen opens Minecraft's own page"));
		context.runOnClient(mc -> mc.setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(mc.screen)));
		context.waitTicks(20);
		context.takeScreenshot("home-worlds-list");
		context.runOnClient(mc -> mc.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(mc.screen)));
		context.waitTicks(20);
		context.takeScreenshot("home-servers-list");
		context.runOnClient(mc -> {
			var servers = new net.minecraft.client.multiplayer.ServerList(mc);
			servers.load();
			while (servers.size() > 0) servers.remove(servers.get(0));
			servers.save();
		});
		context.runOnClient(mc -> mc.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(mc.screen, mc.options)));
		context.waitTicks(20);
		context.takeScreenshot("home-options");
		context.runOnClient(mc -> dev.icebreaker.UpdateChecks.labels());
		context.runOnClient(mc -> dev.icebreaker.UpdateChecks.waves());
		context.runOnClient(mc -> net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, () -> {}));
		context.waitFor(mc -> mc.screen instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen);
		context.waitTicks(20);
		context.takeScreenshot("home-create-world");
		context.runOnClient(mc -> {
			var box = new net.minecraft.client.gui.components.EditBox(mc.font, 0, 0, 200, 20, net.minecraft.network.chat.Component.empty());
			box.setValue("Will WMi");
			int restyled = box.getScreenX(8);
			for (int i = 0; i <= 8; i++) {
				box.onClick(new MouseButtonEvent(box.getScreenX(i) + 4, 10, new MouseButtonInfo(0, 0)), false);
				check(box.getCursorPosition() == i, "a click in a text box lands on character " + i);
			}
			box.setValue("Will \u6c37");
			check(box.getScreenX(4) == mc.font.width("Will"), "text the menu font lacks keeps Minecraft's font");
			Config.instance.menuRestyle = false;
			box.setValue("Will WMi");
			check(box.getScreenX(8) == mc.font.width("Will WMi") && restyled != box.getScreenX(8), "Restyle Menus off keeps Minecraft's text boxes");
			Config.instance.menuRestyle = true;
		});
		context.runOnClient(mc -> {
			mc.setScreen(null);
			check(mc.screen.getClass() == net.minecraft.client.gui.screens.TitleScreen.class, "the home screen is Minecraft's own title screen");
			Config.instance.homeScreen = false;
			check(!dev.icebreaker.MenuSkin.panorama(null, mc.screen), "turning the home screen off brings back the title screen");
		});
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (Boolean.getBoolean("bench")) { dev.icebreaker.PerfBench.run(context); return; }
		if (Boolean.getBoolean("orders")) { dev.icebreaker.OrderChecks.run(context); return; }
		if (Boolean.getBoolean("hud")) { dev.icebreaker.HudChecks.run(context); return; }
		if (Boolean.getBoolean("modules")) { dev.icebreaker.ModuleChecks.run(context); return; }
		if (Boolean.getBoolean("updates")) { dev.icebreaker.UpdateChecks.chat(context); return; }
		if (Boolean.getBoolean("live_update")) {
			context.runOnClient(mc -> {
				dev.icebreaker.UpdateChecks.live();
				Config.instance.homeScreen = false; // the test framework wants to end on the vanilla title screen
				mc.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
			});
			return;
		}
		checkAimMath();
		Config.instance = new Config();
		Config.instance.silentAim = true;
		Config.instance.mode = 0;
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
			if (refuseBreaking) {
				refused++;
				return false;
			}
			return true;
		});
		// Watched every tick: a jump lasts one, and a screenshot can take longer.
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null) return;
			sprinted |= mc.player.isSprinting();
			jumped |= mc.player.input.keyPresses.jump();
		});
		context.runOnClient(mc -> {
			String copied = Config.export();
			Config.instance.aimSpeed = 3;
			Config.instance.whitelist.add("minecraft:stone");
			check(Config.paste(copied) > 0 && Config.instance.aimSpeed == 6 && Config.instance.silentAim
				&& Config.instance.whitelist.isEmpty(), "pasted config restores copied settings");
			Config.paste("{\"format\":\"icebreaker-module-config-1\",\"module\":\"ice_miner\",\"settings\":{\"aim_speed\":\"99\",\"mode\":\"Ice only\"}}");
			check(Config.instance.aimSpeed == Config.MAX_SPEED && Config.instance.mode == 4
				&& Config.exportModule(0).contains("\"aim_speed\":\"10\"") && Config.exportModule(0).contains("\"mode\":\"Ice only\""),
				"module paste uses names and keeps values in range");
			int fields = (int) java.util.Arrays.stream(Config.class.getFields())
				.filter(f -> !java.lang.reflect.Modifier.isStatic(f.getModifiers()) && !java.util.List.of("version", "autoUpdate", "updateMessages", "lastVersion").contains(f.getName())).count();
			int exported = com.google.gson.JsonParser.parseString(Config.export()).getAsJsonObject().getAsJsonObject("modules")
				.entrySet().stream().mapToInt(e -> e.getValue().getAsJsonObject().size()).sum();
			check(exported == fields + 10 + dev.icebreaker.ModuleChecks.keys(), "full config covers every setting and key: " + exported + " of " + (fields + 10 + dev.icebreaker.ModuleChecks.keys()));
			int rejected = 0;
			for (String bad : new String[] {"not a config",
				"{\"format\":\"icebreaker-module-config-1\",\"module\":\"ice_miner\",\"settings\":{\"aim_speed\":\"5\",\"silent_aim\":\"maybe\"}}"}) {
				try {
					Config.paste(bad);
				} catch (RuntimeException e) {
					rejected++;
				}
			}
			check(rejected == 2 && Config.instance.aimSpeed == Config.MAX_SPEED, "invalid paste changes nothing");
			Config.paste(copied);
		});
		checkHome(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("fill -9 100 -9 9 100 9 obsidian");
			server.runCommand("fill -6 101 -6 6 106 6 air");
			server.runCommand("tp @a 0.5 101 0.5 180 35");
			server.runCommand("clear @a");
			server.runCommand("item replace entity @a hotbar.4 with diamond_pickaxe[enchantments={efficiency:5}]");
			placeIce(server);
			world.getClientWorld().waitForChunksRender(false, 1200);
			context.runOnClient(mc -> mc.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
			context.waitTicks(10);
			context.takeScreenshot("pause");
			context.runOnClient(mc -> {
				mc.setScreen(null);
				mc.reloadResourcePacks();
			});
			context.waitTicks(2);
			context.takeScreenshot("loading");
			context.waitFor(mc -> mc.getOverlay() == null, 1200);

			context.runOnClient(mc -> dev.icebreaker.UpdateChecks.run());
			dev.icebreaker.VisualChecks.run(context, server);
			checkVisualMenu(context);
			dev.icebreaker.FarmChecks.run(context, server);
			dev.icebreaker.SpectateChecks.run(context, server);
			dev.icebreaker.FeatureChecks.run(context, server);
			Config.instance.mode = 2;
			run(context, 12);
			check(isIce(server, WANTED), "all-block mode fails closed without a placement");
			Config.instance.mode = 0;
			context.runOnClient(mc -> {
				AreaSelection area = new AreaSelection();
				area.setName("test");
				area.addSubRegionBox(new Box(WANTED, WANTED, "test"), true);
				LitematicaSchematic schematic = LitematicaSchematic.createEmptySchematic(area, "test");
				schematic.getSubRegionContainer("test").set(0, 0, 0, Blocks.PACKED_ICE.defaultBlockState());
				DataManager.getSchematicPlacementManager().addSchematicPlacement(
					SchematicPlacement.createFor(schematic, WANTED, "test", true, true), false);
			});
			context.waitFor(mc -> SchematicWorldHandler.getSchematicWorld().getBlockState(WANTED).is(Blocks.PACKED_ICE));

			context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
			context.waitForScreen(ClickGui.class);
			context.waitTicks(8);
			context.takeScreenshot("modules");
			selectTab(context, 0);
			clickSetting(context, "Mode", 0.5);
			check(Config.instance.mode == 1, "packed and regular ice mode");
			for (int i = 0; i < 4; i++) {
				clickSetting(context, "Mode", 0.5);
			}
			check(Config.instance.mode == 0, "mode cycles back to packed ice");
			clickSetting(context, "Aim Speed", 0.99);
			check(Config.instance.aimSpeed == 10, "slider reaches maximum");
			clickSetting(context, "Aim Speed", 0.55);
			check(Config.instance.aimSpeed == 6, "slider restores default");
			KeyMapping toggle = KeyMapping.get("key.packed-ice-miner.toggle");
			KeyMapping menu = KeyMapping.get("key.packed-ice-miner.gui");
			bind(context, "Toggle Key", GLFW.GLFW_KEY_R);
			check(toggle.saveString().equals("key.keyboard.r"), "toggle key bound");
			bind(context, "Toggle Key", GLFW.GLFW_KEY_ESCAPE);
			check(toggle.isUnbound(), "escape unbinds");
			bind(context, "Menu Key", GLFW.GLFW_KEY_ESCAPE);
			check(menu.isDefault(), "escape resets menu key");
			bind(context, "Toggle Key", GLFW.GLFW_KEY_R);
			context.waitTicks(6);
			context.takeScreenshot("gui");
			scrollSettings(context, -8);
			context.takeScreenshot("area-settings");
			scrollSettings(context, -100);
			context.takeScreenshot("profile-settings");
			selectTab(context, 1);
			bind(context, "Freecam Key", GLFW.GLFW_KEY_G);
			selectTab(context, 2);
			context.runOnClient(mc -> mc.screen.resize(320, 240));
			context.waitTicks(6);
			context.takeScreenshot("gui-compact");
			context.runOnClient(mc -> mc.screen.resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
			bind(context, "FreeLook Key", GLFW.GLFW_KEY_H);
			selectTab(context, 3);
			clickMenu(context, 925, 119, 0);
			check(Config.instance.walkStyle == 1, "walking style changed");
			clickMenu(context, 850, 119, 0);
			clickSetting(context, "Auto Walk", 0.5);
			check(Config.instance.autoWalk, "walk enabled");
			clickSetting(context, "Auto Walk", 0.5);
			selectTab(context, 4);
			clickSetting(context, "Extra Color", 0.97);
			context.takeScreenshot("picker");
			clickMenu(context, 830, 346, 0);
			check(Config.instance.extraColor == 0xC8A9FF, "highlight color changed");
			Config.instance.extraColor = 0xFF9975;
			clickSetting(context, "Show Extras", 0.5);
			check(Config.instance.renderExtras, "extras enabled");
			selectTab(context, 5);
			context.getInput().typeChars("stone");
			context.waitTicks(3);
			clickMenu(context, 439, 124, 0);
			clickMenu(context, 620, 124, 0);
			clickMenu(context, 733, 124, 0);
			clickMenu(context, 518, 124, 0);
			clickMenu(context, 688, 440, 0);
			context.takeScreenshot("block-editor");
			clickMenu(context, 910, 462, 0);
			check(Config.instance.whitelist.contains("minecraft:stone") && Config.instance.blacklist.contains("minecraft:stone")
				&& Config.instance.included.contains("minecraft:stone") && Config.instance.highlights.contains("minecraft:stone"), "all four block editors");
			Config.instance.whitelist.clear();
			Config.instance.blacklist.clear();
			Config.instance.included.clear();
			selectTab(context, 6);
			clickSetting(context, "Move HUD", 0.5);
			context.waitTicks(4);
			context.takeScreenshot("hud-editor");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(3);
			clickSetting(context, "Reset Layout", 0.5);
			clickMenu(context, 32, 307, 0);
			context.waitTicks(5);
			context.takeScreenshot("themes");
			clickMenu(context, 660, 96, 0);
			check(Config.instance.menuTheme == 3, "theme applied");
			clickMenu(context, 150, 96, 0);
			context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
			context.waitForScreen(null);
			checkCameras(context);
			checkCleanup(context, server);
			placeIce(server);
			server.runCommand("tp @a 0.5 101 0.5 180 35");
			context.waitTicks(54);
			context.getInput().pressKey(GLFW.GLFW_KEY_R);
			context.waitTicks(2);
			check(context.computeOnClient(mc -> IceMiner.isEnabled()), "toggle key turns it on");
			context.waitTicks(8);
			context.takeScreenshot("hud-notification");
			context.getInput().pressKey(GLFW.GLFW_KEY_R);
			context.waitTicks(2);
			check(!context.computeOnClient(mc -> IceMiner.isEnabled()), "toggle key turns it off");
			placeIce(server);
			server.runCommand("tp @a 0.5 101 0.5 180 35");
			context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
			context.waitTicks(20);

			float yaw = context.computeOnClient(mc -> mc.player.getYRot());
			float pitch = context.computeOnClient(mc -> mc.player.getXRot());
			context.runOnClient(mc -> {
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				IceMiner.setEnabled(mc, true);
			});
			check(context.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot()) == 4, "pickaxe equipped");
			context.waitTicks(3);
			check(context.computeOnClient(mc -> IceMiner.isAiming()), "aiming");
			check(server.computeOnServer(s -> {
				ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
				return player.getYRot() != yaw || player.getXRot() != pitch;
			}), "server sees the real aim");
			context.waitFor(mc -> BreakVisuals.activeAfterimages() > 0);
			for (int i = 0; i < 10; i++) {
				context.takeScreenshot("break-" + i);
				context.waitTick();
			}
			int ticks = waitForCleared(context, server);
			System.out.println("[IceMinerTest] 15 blocks cleared in about " + ticks + " more ticks");
			// Silent aim may add whole circles, which look the same.
			float turned = context.computeOnClient(mc -> mc.player.getYRot()) - yaw, tilted = context.computeOnClient(mc -> mc.player.getXRot()) - pitch;
			check(turned % 360 == 0 && tilted == 0, "camera unchanged: turned " + turned + ", tilted " + tilted);
			context.waitTicks(40);
			check(isIce(server, WANTED), "schematic ice kept");
			check(context.computeOnClient(mc -> BreakVisuals.activeAfterimages()) == 0, "afterimages removed");
			check(!context.computeOnClient(mc -> IceMiner.isAiming()), "aim returned");

			Config.instance.silentAim = false;
			placeIce(server);
			context.waitTicks(4);
			check(context.computeOnClient(mc -> mc.player.getYRot()) != yaw, "visible aim turns camera");
			waitForCleared(context, server);

			Config.instance.silentAim = true;
			server.runCommand("clear @a");
			server.runCommand("item replace entity @a hotbar.1 with stone_pickaxe");
			placeIce(server);
			context.waitTicks(3);
			context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
			waitForCleared(context, server);
			context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
			checkPickaxeChoice(context, server);
			checkTargetSafety(context, server);
			checkIceTargets(context, server);
			checkStartMoving(context, server);
			checkMoving(context, server);
			checkMoveFix(context, server);
			timeSpeeds(context, server);
			placeIce(server);
			context.waitTicks(40);
			check(isIce(server, new BlockPos(-2, 101, -2)), "nothing mined while off");
		}
	}

	private static float ui(ClickGui gui, String field) {
		try {
			var f = ClickGui.class.getDeclaredField(field);
			f.setAccessible(true);
			return f.getFloat(gui);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void clickMenu(ClientGameTestContext context, double x, double y, int button) {
		context.runOnClient(mc -> {
			ClickGui gui = (ClickGui) mc.screen;
			float unit = ui(gui, "unit");
			MouseButtonEvent event = new MouseButtonEvent(ui(gui, "ox") + unit * x,
				ui(gui, "oy") + unit * y, new MouseButtonInfo(button, 0));
			gui.mouseClicked(event, false);
			gui.mouseReleased(event);
		});
		context.waitTicks(4);
	}

	private static void scrollSettings(ClientGameTestContext context, double steps) {
		context.runOnClient(mc -> {
			ClickGui gui = (ClickGui) mc.screen;
			float unit = ui(gui, "unit");
			gui.mouseScrolled(ui(gui, "ox") + unit * 1000, ui(gui, "oy") + unit * 200, 0, steps);
			check(ui(gui, "popScroll") > 0, "settings panel scrolls");
		});
		context.waitTicks(12);
	}

	/** A private field, method or record part of the menu. */
	private static Object menu(Object owner, String name) {
		try {
			for (var field : owner.getClass().getDeclaredFields()) {
				if (!field.getName().equals(name)) continue;
				field.setAccessible(true);
				return field.get(owner);
			}
			var method = owner.getClass().getDeclaredMethod(name);
			method.setAccessible(true);
			return method.invoke(owner);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** How far below the first of these settings the middle of one is. */
	private static float below(List<?> rows, String label) {
		float top = 0;
		for (Object row : rows) {
			String type = row.getClass().getSimpleName();
			int height = type.equals("Slider") ? 40 : type.equals("Choice") && (boolean) menu(row, "fits") ? 52 : 30;
			if (label.equals(menu(row, "label"))) return top + (height == 40 ? 26 : height == 52 ? 36 : 15);
			top += height;
		}
		throw new AssertionError("no setting " + label);
	}

	private static void clickSetting(ClientGameTestContext context, String label, double fraction) {
		float below = context.computeOnClient(mc -> {
			ClickGui gui = (ClickGui) mc.screen;
			List<?> rows = (List<?>) ((List<?>) menu(gui, "modules")).get((int) menu(gui, "page"));
			if (label.equals(menu(rows.getFirst(), "label"))) return -1F;
			float at = below(rows.subList(1, rows.size()), label), unit = ui(gui, "unit");
			gui.mouseScrolled(ui(gui, "ox") + unit * 1000, ui(gui, "oy") + unit * 200, 0, (ui(gui, "popScroll") - at + 180) / 34);
			return at;
		});
		context.waitTicks(12);
		float pane = context.computeOnClient(mc -> ui((ClickGui) mc.screen, "paneX"));
		clickMenu(context, pane + 23 + 194 * fraction, below < 0 ? 29 : 88 + below - context.computeOnClient(mc -> ui((ClickGui) mc.screen, "popScroll")), 0);
		if (label.equals("Mode")) {
			clickMenu(context, pane + 100, 138 + 27 * ((Config.instance.mode + 1) % 5), 0);
		}
	}

	/** Clicks a module's card on the page with every module. */
	private static void card(ClientGameTestContext context, int module, int button) {
		clickMenu(context, 32, 131, 0);
		int at = context.computeOnClient(mc -> ((List<?>) menu(mc.screen, "shownModules")).indexOf(module));
		context.runOnClient(mc -> {
			for (int i = 2; i < at / 2; i++) mc.screen.mouseScrolled(0, 0, 0, -1);
		});
		context.waitTicks(12);
		int row = at / 2 - context.computeOnClient(mc -> (int) menu(mc.screen, "moduleRow"));
		clickMenu(context, 200 + 310 * (at % 2), 100 + 68 * row, button);
	}

	public static void openFarm(ClientGameTestContext context) {
		card(context, 17, 1);
		context.waitTicks(15);
	}

	/** Opens the Spectate page and starts typing in its name box. */
	public static void openSpectate(ClientGameTestContext context) {
		card(context, 16, 1);
		context.waitTicks(12);
		clickMenu(context, 930, 103, 0);
	}

	private static void selectTab(ClientGameTestContext context, int tab) {
		card(context, tab, 1);
		context.waitTicks(6);
		context.takeScreenshot("gui-" + tab);
	}

	private static void checkVisualMenu(ClientGameTestContext context) {
		String original = context.computeOnClient(mc -> Config.export());
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
		context.waitForScreen(ClickGui.class);
		context.waitTicks(20);
		context.takeScreenshot("menu-miner");
		clickMenu(context, 32, 131, 0);
		context.waitTicks(15);
		context.takeScreenshot("menu-all");
		context.runOnClient(mc -> mc.screen.mouseScrolled(0, 0, 0, -1));
		context.runOnClient(mc -> mc.screen.mouseScrolled(0, 0, 0, -1));
		context.waitTicks(12);
		context.takeScreenshot("menu-all-scrolled");
		clickMenu(context, 32, 263, 0);
		clickMenu(context, 200, 100, 0);
		check(Config.instance.blockOutline, "Block Outline turns on from the Visuals tab");
		for (int i : new int[] {7, 8, 9, 10, 11, 13, 14, 15, 18}) {
			card(context, i, 1);
			context.waitTicks(12);
			context.takeScreenshot("visual-page-" + i);
		}
		card(context, 18, 0);
		check(!Config.instance.iosLook, "iOS Look turns off from its card");
		context.waitTicks(12);
		context.takeScreenshot("classic-visuals");
		card(context, 7, 1);
		context.waitTicks(12);
		context.takeScreenshot("classic-page");
		card(context, 7, 1);
		clickMenu(context, 32, 351, 0);
		context.waitTicks(20);
		context.takeScreenshot("classic-settings");
		context.runOnClient(mc -> {
			Config.instance.menuTheme = 9;
			Config.instance.menuBend = true;
		});
		context.waitTicks(12);
		context.takeScreenshot("classic-holiday");
		context.runOnClient(mc -> {
			Config.instance.menuTheme = 0;
			Config.instance.menuBend = false;
		});
		card(context, 18, 0);
		check(Config.instance.iosLook, "iOS Look turns back on");
		clickMenu(context, 32, 351, 0);
		context.waitTicks(20);
		context.takeScreenshot("settings");
		boolean sounds = Config.instance.menuSounds;
		float reset = 104 + context.computeOnClient(mc -> below((List<?>) ((List<?>) menu(mc.screen, "general")).getFirst(), "Reset All Settings"));
		clickMenu(context, 200, 119, 0);
		check(Config.instance.menuSounds != sounds, "Settings tab toggles menu sounds");
		clickMenu(context, 200, reset, 0);
		check(Config.instance.blockOutline, "reset asks first");
		clickMenu(context, 200, reset, 0);
		check(!Config.instance.blockOutline && context.computeOnClient(mc -> mc.keyboardHandler.getClipboard()).contains("\"block_outline\":{\"enabled\":\"true\""),
			"second click resets and copies the old config");
		clickMenu(context, 32, 307, 0);
		context.waitTicks(20);
		context.takeScreenshot("look");
		context.runOnClient(mc -> Config.instance.menuGradient = true);
		clickMenu(context, 150, 220, 0);
		check(Config.instance.menuTheme == 8, "Gingerbread theme chosen");
		context.waitTicks(15);
		context.takeScreenshot("theme-wipe");
		clickMenu(context, 32, 263, 0);
		clickMenu(context, 200, 100, 1);
		for (int i = 8; i < 12; i++) {
			int theme = i;
			context.runOnClient(mc -> {
				Config.instance.menuTheme = theme;
				Config.instance.menuGradient = Config.instance.menuBend = false;
				Config.instance.blockOutline = true;
			});
			context.waitTicks(25);
			context.takeScreenshot("holiday-" + i);
		}
		for (int i : new int[] {2, 0}) {
			context.runOnClient(mc -> {
				Config.instance.menuTheme = i;
				Config.instance.menuBend = Config.instance.menuGradient = i == 0;
				Config.instance.menuBackground = i == 0 ? 2 : 0;
			});
			context.waitTicks(5);
			context.takeScreenshot("glass-" + i);
		}
		clickMenu(context, 32, 395, 0);
		context.getInput().typeChars("swing");
		context.waitTicks(20);
		context.takeScreenshot("settings-search");
		context.runOnClient(mc -> {
			mc.setScreen(null);
			Config.paste(original);
		});
		context.waitTicks(3);
	}

	private static void checkCleanup(ClientGameTestContext context, TestServerContext server) {
		BlockPos origin = new BlockPos(-4, 182, -24);
		BlockPos wanted = new BlockPos(1, 182, -2);
		BlockPos outside = new BlockPos(0, 182, 1);
		BlockPos extra = new BlockPos(-1, 182, -2);
		Config c = Config.instance;
		c.mode = 2;
		c.renderExtras = true;
		c.renderHighlights = true;
		c.renderEntities = true;
		c.highlightRange = 12;
		c.hudScale = 0.8;
		c.hudX = 7;
		c.hudY = 8;
		server.runCommand("fill -7 180 -28 7 180 4 smooth_stone");
		server.runCommand("fill -7 181 -28 7 189 4 air");
		server.runCommand("tp @a 0.5 181 0.5 180 10");
		server.runCommand("setblock 1 182 -2 packed_ice");
		server.runCommand("setblock 0 182 1 packed_ice");
		server.runCommand("setblock -1 182 -2 stone");
		server.runCommand("summon cow 5 181 -6 {NoAI:1b}");
		context.runOnClient(mc -> {
			AreaSelection area = new AreaSelection();
			area.setName("Walk");
			area.addSubRegionBox(new Box(origin, new BlockPos(4, 185, 0), "Walk"), true);
			LitematicaSchematic schematic = LitematicaSchematic.createEmptySchematic(area, "Walk");
			var container = schematic.getSubRegionContainer("Walk");
			container.set(5, 0, 22, Blocks.GLASS.defaultBlockState());
			container.set(4, 0, 21, Blocks.ICE.defaultBlockState());
			for (int x = 3; x <= 5; x++) {
				for (int y = 0; y <= 1; y++) {
					container.set(x, y, 16, Blocks.STONE_BRICKS.defaultBlockState());
				}
			}
			DataManager.getSchematicPlacementManager().addSchematicPlacement(
				SchematicPlacement.createFor(schematic, origin, "Walk", true, true), false);
		});
		context.waitFor(mc -> SchematicWorldHandler.getSchematicWorld().getBlockState(wanted).is(Blocks.GLASS));
		context.waitFor(mc -> Survey.ready() && Survey.extras().contains(extra) && Survey.highlights().contains(extra));
		check(context.computeOnClient(mc -> !Survey.extras().contains(wanted) && !Survey.extras().contains(outside)), "survey protects mismatches and outside blocks");
		c.useWhitelist = true;
		context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
		check(!IceMiner.isEnabled(), "empty whitelist blocks activation");
		c.blacklist.add("minecraft:stone");
		c.whitelist.add("minecraft:stone");
		run(context, 15);
		check(server.computeOnServer(s -> s.overworld().getBlockState(extra).is(Blocks.STONE)), "blacklist wins");
		c.blacklist.clear();
		c.useWhitelist = false;
		c.mode = 3;
		run(context, 20);
		check(server.computeOnServer(s -> s.overworld().getBlockState(extra).isAir()), "whitelist-only mode mines selected extra");
		check(isIce(server, wanted) && isIce(server, outside), "wanted and outside blocks protected");
		server.runCommand("setblock -1 182 -2 ice");
		c.mode = 4;
		run(context, 25);
		check(server.computeOnServer(s -> !s.overworld().getBlockState(extra).is(Blocks.ICE)), "regular ice only");
		check(isIce(server, outside) && isIce(server, wanted), "packed ice left alone");
		c.mode = 3;
		c.useWhitelist = true;
		c.whitelist.clear();
		c.whitelist.add("minecraft:ice");
		c.whitelist.add("minecraft:cobblestone");
		c.whitelist.add("minecraft:packed_ice");
		BlockPos included = new BlockPos(0, 182, -3);
		server.runCommand("setblock 0 182 -3 ice");
		server.runCommand("setblock -1 182 -2 cobblestone");
		server.runCommand("setblock 1 184 -3 dirt");
		BlockPos unlisted = new BlockPos(1, 184, -3);
		context.waitFor(mc -> Survey.matching().contains(extra) && Survey.extras().contains(unlisted));
		check(context.computeOnClient(mc -> !Survey.matching().contains(unlisted)), "extras that are not listed are left out of the drawing");
		server.runCommand("setblock 1 184 -3 air");
		run(context, 35);
		check(server.computeOnServer(s -> s.overworld().getBlockState(included).is(Blocks.ICE)
			&& !s.overworld().getBlockState(extra).is(Blocks.COBBLESTONE)), "included ice protected by default, listed cobblestone mined");
		c.included.add("minecraft:ice");
		c.included.add("minecraft:packed_ice");
		context.waitFor(mc -> Survey.extras().contains(included));
		run(context, 35);
		check(server.computeOnServer(s -> !s.overworld().getBlockState(included).is(Blocks.ICE))
			&& isIce(server, wanted) && isIce(server, outside), "included ice mined, mismatches and outside blocks protected");
		c.included.clear();
		c.useWhitelist = false;
		server.runCommand("setblock 0 182 -3 air");
		server.runCommand("setblock -1 182 -2 air");
		server.runCommand("fill -1 181 -8 1 183 -8 stone_bricks");
		server.runCommand("fill -7 181 -28 7 181 -13 smooth_stone");
		server.runCommand("kill @e[type=item]");
		server.runCommand("time set day");
		context.waitTicks(90);
		server.runCommand("setblock 2 182 -6 packed_ice");
		server.runCommand("setblock -3 183 -16 stone");
		server.runCommand("setblock 2 183 -23 packed_ice");
		server.runCommand("setblock 1 183 -23 oak_planks");
		c.mode = 2;
		c.autoWalk = true;
		c.silentAim = true;
		context.waitFor(mc -> Survey.extras().size() == 4);
		context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
		context.waitFor(mc -> AutoWalk.steering());
		context.getInput().holdKey(GLFW.GLFW_KEY_D);
		context.waitTick();
		check(context.computeOnClient(mc -> !IceMiner.isEnabled() && !AutoWalk.running()), "manual movement takes over immediately");
		context.getInput().releaseKey(GLFW.GLFW_KEY_D);
		server.runCommand("tp @a 0.5 181 0.5 180 10");
		context.waitTicks(55);
		context.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			IceMiner.resetStats();
			IceMiner.setEnabled(mc, true);
		});
		boolean path = false;
		boolean high = false;
		sprinted = jumped = false;
		for (int tick = 0; tick < 450; tick++) {
			if (tick < 340) {
				context.takeScreenshot("walk-" + String.format("%03d", tick));
			} else {
				context.waitTick();
			}
			path |= context.computeOnClient(mc -> !AutoWalk.path().isEmpty());
			high |= context.computeOnClient(mc -> mc.player.getY() >= 182);
			if (tick % 40 == 0) {
				System.out.println("[IceMinerTest] route " + context.computeOnClient(mc -> AutoWalk.status() + " " + mc.player.position() + " " + Survey.extras()));
			}
			if (context.computeOnClient(mc -> AutoWalk.status().equals("Clean") && IceMiner.blocksMined() == 4)) {
				break;
			}
		}
		check(sprinted && jumped, "vanilla sprint and jump used on the route");
		check(path && high && context.computeOnClient(mc -> Survey.extras().isEmpty() && IceMiner.blocksMined() == 4), "walk cleaned four extras across obstacle and elevation");
		check(isIce(server, wanted) && isIce(server, outside), "walk kept mismatched and outside blocks intact");
		context.waitTicks(10);
		context.takeScreenshot("clean");
		context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
		c.walkStyle = 1;
		c.sprint = true;
		c.noDrops = true;
		server.runCommand("setblock -3 182 -3 packed_ice");
		context.waitFor(mc -> Survey.extras().contains(new BlockPos(-3, 182, -3)));
		context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
		context.waitTicks(35);
		check(context.computeOnClient(mc -> mc.player.getY() >= 182 && AutoWalk.path().isEmpty()), "No Drops refuses the lower platform");
		check(context.computeOnClient(mc -> !AutoWalk.steering() && AutoWalk.status().equals("No safe route")), "unreachable destination reported");
		context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
		c.noDrops = false;
		context.waitFor(mc -> Survey.extras().contains(new BlockPos(-3, 182, -3)));
		context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
		context.waitFor(mc -> AutoWalk.steering());
		server.runCommand("fill -5 182 -15 0 184 -15 stone_bricks");
		c.blacklist.add("minecraft:stone_bricks");
		waitForWalk(context, new BlockPos(-3, 182, -3), "reroutes around a new wall and descends");
		context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
		server.runCommand("fill -5 182 -15 0 184 -15 air");
		c.blacklist.clear();
		server.runCommand("fill -7 181 -12 7 181 -12 stone_brick_stairs[facing=north]");
		server.runCommand("setblock 0 183 -22 packed_ice");
		c.walkStyle = 2;
		c.sprint = false;
		context.waitFor(mc -> Survey.extras().contains(new BlockPos(0, 183, -22)));
		context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
		waitForWalk(context, new BlockPos(0, 183, -22), "careful walk climbs stairs");
		context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
		server.runCommand("fill -7 181 -28 7 181 -1 smooth_stone");
		server.runCommand("fill -2 181 -14 2 181 -10 air");
		server.runCommand("tp @a 0.5 182 -20.5 0 8");
		server.runCommand("setblock 0 183 -3 packed_ice");
		c.walkStyle = 0;
		c.sprint = true;
		context.waitTicks(12);
		context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
		boolean detour = false;
		for (int tick = 0; tick < 260; tick++) {
			context.waitTick();
			if (!context.computeOnClient(mc -> mc.player.getY() >= 181.99)) {
				throw new AssertionError("walk dipped into trench");
			}
			detour |= context.computeOnClient(mc -> Math.abs(mc.player.getX() - 0.5) > 2.5);
			if (!isIce(server, new BlockPos(0, 183, -3))) {
				break;
			}
		}
		check(detour && !isIce(server, new BlockPos(0, 183, -3)), "stays level around trench instead of descending");
		context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
		c.hudScale = 1;
		c.walkStyle = 0;
		c.autoWalk = false;
		c.mode = 0;
		c.hudX = c.hudY = -1;
		c.renderExtras = c.renderHighlights = c.renderEntities = false;
		c.whitelist.clear();
		server.runCommand("kill @e[type=cow]");
		server.runCommand("item replace entity @a hotbar.4 with diamond_pickaxe[enchantments={efficiency:5}]");
	}

	private static void waitForWalk(ClientGameTestContext context, BlockPos pos, String label) {
		for (int i = 0; i < 360; i++) {
			context.waitTick();
			if (context.computeOnClient(mc -> mc.level.getBlockState(pos).isAir())) {
				context.waitTicks(8);
				check(context.computeOnClient(mc -> mc.level.getBlockState(pos).isAir()), label);
				return;
			}
		}
		context.takeScreenshot("path-failure");
		throw new AssertionError(label + context.computeOnClient(mc -> mc.player.position() + " " + AutoWalk.status() + " " + AutoWalk.path()));
	}

	private static void checkCameras(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			Config.instance.lookHold = true;
			Config.instance.lookCamera = true;
			Config.instance.flySpeed = 1;
			Config.instance.lookDistance = 4;
		});
		float yaw = context.computeOnClient(mc -> mc.player.getYRot());
		var start = context.computeOnClient(mc -> mc.player.position());
		context.getInput().pressKey(GLFW.GLFW_KEY_G);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> Freecam.active()), "Freecam key activates detached camera");
		context.getInput().scroll(1);
		context.getInput().holdKey(GLFW.GLFW_KEY_W);
		context.waitTicks(8);
		context.getInput().releaseKey(GLFW.GLFW_KEY_W);
		check(context.computeOnClient(mc -> mc.player.position().distanceTo(start) < 0.01
			&& mc.gameRenderer.getMainCamera().position().distanceTo(mc.player.getEyePosition()) > 0.5
			&& Config.instance.flySpeed > 1), "Freecam moves independently and scroll changes speed");
		context.getInput().holdKey(GLFW.GLFW_KEY_H);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> FreeLook.active() && !Freecam.active()
			&& mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK), "FreeLook takes over in third person");
		context.getInput().scroll(1);
		context.runOnClient(mc -> FreeLook.turn(160, 0));
		context.waitTicks(3);
		check(context.computeOnClient(mc -> mc.player.getYRot() == yaw && Config.instance.lookDistance == 3.5
			&& Math.abs(Mth.wrapDegrees(mc.gameRenderer.getMainCamera().yRot() - yaw - 24)) < 0.01), "FreeLook rotates independently and adjusts distance");
		for (int i = 0; i < 9; i++) {
			context.runOnClient(mc -> KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_H)));
			context.waitTick();
			check(context.computeOnClient(mc -> FreeLook.active()), "FreeLook stays on while a held key repeats");
		}
		// Vanilla ignores the first move after grabbing the mouse.
		context.getInput().moveCursor(1, 0);
		context.waitTick();
		float looked = context.computeOnClient(mc -> FreeLook.yaw());
		context.getInput().moveCursor(100, 0);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> mc.player.getYRot() == yaw && FreeLook.yaw() != looked), "mouse turns the FreeLook camera, not the player");
		context.getInput().releaseKey(GLFW.GLFW_KEY_H);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> !FreeLook.active() && mc.options.getCameraType() == CameraType.FIRST_PERSON), "FreeLook restores perspective");
	}

	private static void checkAimMath() {
		for (int speed : new int[] {1, 6, 10}) {
			for (float turn : new float[] {5, 45, 90, 180}) {
				System.out.println("[IceMinerTest] speed " + speed + ", " + turn + " degrees: " + IceMiner.travelTicks(turn, speed) + " ticks");
			}
		}
		check(IceMiner.travelTicks(45, 6) <= 2 && IceMiner.travelTicks(90, 6) <= 4, "arrival time");

		IceMiner.Aim aim = new IceMiner.Aim(170, 0, 0, 0);
		Vec2 goal = new Vec2(30, -170);
		for (int ticks = 4; ticks > 0; ticks--) {
			IceMiner.Aim next = aim.step(goal, ticks);
			check(next.yaw() >= aim.yaw() && next.yaw() <= 190.01F, "short way across 180");
			aim = next;
		}
		check(Math.abs(aim.yaw() - 190) < 0.001F && aim.pitch() == 30 && aim.yawSpeed() == 0, "lands exactly and stops");

		IceMiner.Aim start = new IceMiner.Aim(0, 0, 0, 0);
		IceMiner.Aim middle = start.step(new Vec2(0, 90), 4);
		IceMiner.Aim after = middle.step(new Vec2(40, -60), 4);
		float h = 0.001F;
		float before = (start.yawTowards(middle, 1) - start.yawTowards(middle, 1 - h)) / h;
		float behind = (middle.yawTowards(after, h) - middle.yawTowards(after, 0)) / h;
		check(Math.abs(before - behind) < 1, "speed carries over when the target changes mid-turn");

	}

	private static void checkPickaxeChoice(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("item replace entity @a hotbar.6 with diamond_pickaxe");
		context.waitTicks(3);
		context.runOnClient(mc -> {
			mc.player.getInventory().setSelectedSlot(1);
			IceMiner.setEnabled(mc, true);
		});
		check(context.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot()) == 6, "faster pickaxe replaces the held one");
		context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
	}

	private static void checkTargetSafety(ClientGameTestContext context, TestServerContext server) {
		Config.instance.silentAim = true;
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.1 with diamond_pickaxe[enchantments={efficiency:5}]");

		BlockPos behind = new BlockPos(0, 102, -3);
		setUp(context, server, "0.5 101 0.5", behind);
		server.runCommand("summon iron_golem 0.5 101 -1.0 {NoAI:1b}");
		context.waitTicks(10);
		run(context, 40);
		check(isIce(server, behind), "does not mine through a mob");
		server.runCommand("tp @e[type=iron_golem] 0.5 -200 0.5");
		context.waitTicks(10);
		run(context, 20);
		check(!isIce(server, behind), "mines once the mob is gone");
		server.runCommand("kill @e[type=iron_golem]");

		BlockPos under = new BlockPos(0, 101, 0);
		BlockPos side = new BlockPos(3, 102, 0);
		setUp(context, server, "0.5 102 0.5", under, side);
		context.runOnClient(mc -> mc.player.setXRot(90));
		context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
		while (isIce(server, side)) {
			check(isIce(server, under), "block underfoot is kept for last");
			context.waitTick();
		}
		run(context, 20);
		check(!isIce(server, under), "block underfoot is mined when the drop is safe");

		BlockPos high = new BlockPos(0, 105, 0);
		setUp(context, server, "0.5 106 0.5", high);
		run(context, 40);
		check(isIce(server, high), "block underfoot is kept above a long drop");

		setUp(context, server, "0.5 101 0.5", behind);
		refuseBreaking = true;
		int before = context.computeOnClient(mc -> IceMiner.blocksMined());
		run(context, 100);
		refuseBreaking = false;
		check(isIce(server, behind) && refused == 3, "gives up on a refused block after 3 tries, tried " + refused);
		check(context.computeOnClient(mc -> IceMiner.blocksMined()) == before, "restored blocks excluded from stats");
	}

	private static void checkIceTargets(ClientGameTestContext context, TestServerContext server) {
		BlockPos edge = new BlockPos(0, 102, -4);
		setUp(context, server, "-0.2 101 0.5", edge);
		server.runCommand("setblock 0 102 -2 obsidian");
		server.runCommand("setblock -1 102 -4 obsidian");
		context.waitTicks(5);
		run(context, 30);
		check(!isIce(server, edge), "mines a narrow exposed edge");

		setUp(context, server, "0.5 101 0.5");
		server.runCommand("setblock 0 101 -2 ice");
		server.runCommand("setblock 2 101 0 blue_ice");
		context.waitTicks(5);
		run(context, 20);
		check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, 101, -2)).is(Blocks.ICE)), "regular ice excluded by default");
		Config.instance.mode = 1;
		run(context, 30);
		check(server.computeOnServer(s -> !s.overworld().getBlockState(new BlockPos(0, 101, -2)).is(Blocks.ICE)), "regular ice mined when enabled");
		check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(2, 101, 0)).is(Blocks.BLUE_ICE)), "blue ice kept");
		Config.instance.mode = 0;
	}

	private static void checkStartMoving(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.1 with stone_pickaxe");
		for (boolean silent : new boolean[] {true, false}) {
			Config.instance.silentAim = silent;
			for (String move : new String[] {"walk", "sprint", "jump"}) {
				BlockPos block = new BlockPos(3, 102, 0);
				setUp(context, server, "0.5 101 0.5", block);
				context.waitFor(mc -> mc.level.getBlockState(block).is(Blocks.PACKED_ICE));
				context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
				context.waitFor(mc -> block.equals(IceMiner.target()) && mc.gameMode.isDestroying());
				float yaw = context.computeOnClient(mc -> mc.player.getYRot());
				float pitch = context.computeOnClient(mc -> mc.player.getXRot());
				setKeys(context, move);
				context.waitTick();
				check(context.computeOnClient(mc -> !IceMiner.isAiming() && !IceMiner.hasTarget()
					&& mc.player.getYRot() == yaw && mc.player.getXRot() == pitch), "first movement tick releases aim: " + move + ", silent " + silent);
				Vec2 rotation = null;
				for (int tick = 0; tick < 10 && rotation == null; tick++) {
					rotation = server.computeOnServer(s -> {
						ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
						return player.distanceToSqr(0.5, 101, 0.5) > 1.0E-6 ? new Vec2(player.getXRot(), player.getYRot()) : null;
					});
					if (rotation == null) {
						context.waitTick();
					}
				}
				check(rotation != null && Math.abs(Mth.wrapDegrees(rotation.y - yaw)) < 0.01F && Math.abs(rotation.x - pitch) < 0.01F,
					"first server movement uses camera rotation: " + move + ", silent " + silent + ", expected " + yaw + "/" + pitch
						+ ", received " + (rotation == null ? "no movement" : rotation.y + "/" + rotation.x));
				context.runOnClient(mc -> {
					IceMiner.setEnabled(mc, false);
					KeyMapping.releaseAll();
				});
				context.waitTicks(15);
			}
		}
	}

	private static void setUp(ClientGameTestContext context, TestServerContext server, String player, BlockPos... ice) {
		server.runCommand("fill -8 101 -8 8 106 8 air");
		for (BlockPos pos : ice) {
			server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " packed_ice");
		}
		server.runCommand("tp @a " + player + " 180 35");
		context.waitTicks(10);
	}

	private static void run(ClientGameTestContext context, int ticks) {
		context.runOnClient(mc -> IceMiner.setEnabled(mc, true));
		context.waitTicks(ticks);
		context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
		context.waitTicks(5);
	}

	/** While moving, the mod must leave the aim alone and mine exactly like a player holding the attack key. */
	private static void checkMoving(ClientGameTestContext context, TestServerContext server) {
		for (String pickaxe : new String[] {"diamond_pickaxe[enchantments={efficiency:5}]", "stone_pickaxe"}) {
			server.runCommand("clear @a");
			server.runCommand("item replace entity @a hotbar.1 with " + pickaxe);
			context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(1));
			for (String move : new String[] {"walk", "sprint", "jump"}) {
				Set<BlockPos> vanilla = mineWhileMoving(context, server, move, false);
				for (boolean silent : new boolean[] {true, false}) {
					Config.instance.silentAim = silent;
					Set<BlockPos> mod = mineWhileMoving(context, server, move, true);
					System.out.println("[IceMinerTest] " + pickaxe + (silent ? " silent " : " visible ") + move
						+ ": vanilla mined " + vanilla.size() + ", mod mined " + mod.size());
					check(mod.equals(vanilla), "moving mines the same blocks as holding the attack key");
				}
			}
		}
		Config.instance.silentAim = true;
	}

	/** With Move Fix, mining goes on while moving, and every step is one vanilla would make with the aim the server gets. */
	private static void checkMoveFix(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.1 with diamond_pickaxe[enchantments={efficiency:5}]");
		Config.instance.silentAim = true;
		Config.instance.moveFix = true;
		for (String move : new String[] {"walk", "sprint", "jump", "sprint jump", "back"}) {
			boolean back = move.equals("back");
			setUp(context, server, "0.5 101 " + (back ? "-6.5" : "7.5"));
			server.runCommand("fill -2 101 -6 -2 102 5 packed_ice");
			server.runCommand("fill 2 101 -6 2 102 5 packed_ice");
			server.runCommand("tp @a 0.5 101 " + (back ? "-6.5" : "7.5") + " 180 10");
			context.waitTicks(20);
			context.runOnClient(mc -> {
				IceMiner.setEnabled(mc, true);
				if (back) mc.options.keyDown.setDown(true);
			});
			if (!back) setKeys(context, move);
			java.util.List<Float> aims = new java.util.ArrayList<>();
			Vec3 from = context.computeOnClient(mc -> mc.player.position());
			Vec3 last = from, step = Vec3.ZERO;
			int aimed = 0, steps = 0;
			float worst = 0, turned = 0;
			boolean grounded = true, slowed = true;
			for (int tick = 0; tick < 40; tick++) {
				context.waitTick();
				Vec3 at = context.computeOnClient(mc -> mc.player.position());
				boolean ground = context.computeOnClient(mc -> mc.player.onGround());
				if (!context.computeOnClient(mc -> isLookingAhead(mc.player))) check(false, "Move Fix leaves the camera alone: " + move + ", tick " + tick);
				float sent = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getYRot());
				// The tick of a sprint jump goes out with the look itself, so its boost does too.
				if (!aims.isEmpty() && grounded && !ground && context.computeOnClient(mc -> mc.player.isSprinting())) aims.set(aims.size() - 1, 180F);
				if (aims.size() > 3) {
					if (aims.subList(aims.size() - 3, aims.size()).stream().noneMatch(yaw -> Math.abs(Mth.wrapDegrees(yaw - sent)) < 0.01F)) check(false,
						"the server gets the aim while moving: " + move + ", tick " + tick);
					// What the keys added this tick, after the ground or air slowed the step before.
					double slow = slowed ? 0.546 : 0.91;
					double x = at.x - last.x - step.x * slow, z = at.z - last.z - step.z * slow;
					if (grounded && !ground && context.computeOnClient(mc -> mc.player.isSprinting())) {
						x += Mth.sin(aims.getLast() * Mth.DEG_TO_RAD) * 0.2;
						z -= Mth.cos(aims.getLast() * Mth.DEG_TO_RAD) * 0.2;
					}
					Input keys = context.computeOnClient(mc -> mc.player.input.keyPresses);
					int forward = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0), right = (keys.right() ? 1 : 0) - (keys.left() ? 1 : 0);
					if (context.computeOnClient(mc -> !mc.player.horizontalCollision) && Math.hypot(x, z) > 0.01) {
						float pushed = (float) (Mth.atan2(-x, z) * Mth.RAD_TO_DEG);
						float keyed = aims.getLast() + (float) (Mth.atan2(right, forward) * Mth.RAD_TO_DEG);
						worst = Math.max(worst, Math.abs(Mth.wrapDegrees(pushed - keyed)));
						steps++;
					}
				}
				float aim = context.computeOnClient(mc -> IceMiner.isAiming() ? IceMiner.sentYaw() : mc.player.getYRot());
				turned = Math.max(turned, Math.abs(Mth.wrapDegrees(aim - 180)));
				if (Math.abs(Mth.wrapDegrees(aim - 180)) > 1) aimed++;
				aims.add(aim);
				step = at.subtract(last);
				last = at;
				slowed = grounded;
				grounded = ground;
			}
			long mined = context.computeOnClient(mc -> BlockPos.betweenClosedStream(-2, 101, -6, 2, 102, 5)
				.filter(pos -> Math.abs(pos.getX()) == 2 && mc.level.getBlockState(pos).isAir()).count());
			Vec3 way = last.subtract(from);
			System.out.println("[IceMinerTest] Move Fix " + move + ": mined " + mined + ", went " + way + ", aimed away " + aimed + " ticks, up to " + turned
				+ " degrees, steps off by up to " + worst + " degrees in " + steps);
			// Mining in the air is five times slower, and the jumps leave little time on the ground.
			check(mined >= (move.endsWith("jump") ? 3 : 15) && aimed > 10, "Move Fix mines while moving: " + move);
			check(steps > 15 && worst < 1, "Move Fix steps match the sent aim: " + move);
			check((back ? way.z : -way.z) > 5 && Math.abs(way.x) < 0.5, "Move Fix walks where the camera points: " + move);
			context.runOnClient(mc -> KeyMapping.releaseAll());
			context.waitTicks(60);
			context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
			context.waitTicks(15);
			check(!context.computeOnClient(mc -> IceMiner.isAiming()), "Move Fix returns the aim: " + move);
		}
		Config.instance.moveFix = false;
	}

	/** Returns the blocks mined in 60 ticks. */
	private static Set<BlockPos> mineWhileMoving(ClientGameTestContext context, TestServerContext server, String move, boolean mod) {
		setUp(context, server, "0.5 101 7.5");
		server.runCommand("fill -2 101 -6 2 102 5 packed_ice");
		server.runCommand("tp @a 0.5 101 7.5 180 10");
		context.waitTicks(20);
		setKeys(context, move);
		context.waitTicks(3);
		context.runOnClient(mc -> {
			mc.options.keyAttack.setDown(!mod);
			IceMiner.setEnabled(mc, mod);
		});
		for (int tick = 0; tick < 60; tick++) {
			context.waitTick();
			boolean own = context.computeOnClient(mc -> !IceMiner.isAiming() && !IceMiner.hasTarget() && isLookingAhead(mc.player));
			boolean sent = server.computeOnServer(s -> isLookingAhead(s.getPlayerList().getPlayers().getFirst()));
			if (!own || !sent) {
				throw new AssertionError("aim changed while moving: " + move + ", tick " + tick + ", client " + own + ", server " + sent);
			}
		}
		Set<BlockPos> mined = missingIce(context);
		context.runOnClient(mc -> KeyMapping.releaseAll());
		context.waitTicks(40);
		if (mod) {
			check(missingIce(context).size() > mined.size(), "auto-aim resumes when standing still");
			context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
			context.waitTicks(5);
		}
		return mined;
	}

	private static Set<BlockPos> missingIce(ClientGameTestContext context) {
		return context.computeOnClient(mc -> BlockPos.betweenClosedStream(-2, 101, -6, 2, 102, 5)
			.filter(pos -> !mc.level.getBlockState(pos).is(Blocks.PACKED_ICE)).map(BlockPos::immutable).collect(Collectors.toSet()));
	}

	private static boolean isLookingAhead(Player player) {
		return Math.abs(Mth.wrapDegrees(player.getYRot() - 180)) < 0.01F && Math.abs(player.getXRot() - 10) < 0.01F;
	}

	private static void setKeys(ClientGameTestContext context, String move) {
		context.runOnClient(mc -> {
			mc.options.keyUp.setDown(true);
			mc.options.keySprint.setDown(move.startsWith("sprint"));
			mc.options.keyJump.setDown(move.endsWith("jump"));
		});
	}

	private static void timeSpeeds(ClientGameTestContext context, TestServerContext server) {
		for (String pickaxe : new String[] {"stone_pickaxe", "diamond_pickaxe[enchantments={efficiency:5}]"}) {
			for (boolean silent : new boolean[] {true, false}) {
				for (int speed : new int[] {1, 6, 10}) {
					server.runCommand("clear @a");
					server.runCommand("item replace entity @a hotbar.1 with " + pickaxe);
					server.runCommand("fill -8 101 -8 8 104 8 air");
					server.runCommand("tp @a 0.5 101 0.5 180 35");
					placeIce(server);
					context.waitTicks(10);
					context.runOnClient(mc -> {
						Config.instance.silentAim = silent;
						Config.instance.aimSpeed = speed;
						IceMiner.setEnabled(mc, true);
					});
					System.out.println("[IceMinerTest] TIME " + pickaxe + (silent ? " silent" : " visible") + " speed " + speed + ": " + waitForCleared(context, server));
					context.runOnClient(mc -> IceMiner.setEnabled(mc, false));
					context.waitTicks(5);
				}
			}
		}
		context.runOnClient(mc -> {
			Config.instance.silentAim = true;
			Config.instance.aimSpeed = 6;
		});
	}

	private static void bind(ClientGameTestContext context, String row, int key) {
		clickSetting(context, row, 0.5);
		context.getInput().pressKey(key);
		context.waitTick();
	}

	private static void placeIce(TestServerContext server) {
		server.runCommand("fill -2 101 -2 2 101 2 packed_ice outline");
		server.runCommand("fill -1 101 -1 1 101 1 air");
	}

	private static int waitForCleared(ClientGameTestContext context, TestServerContext server) {
		for (int i = 0; i < 600; i++) {
			if (server.computeOnServer(s -> BlockPos.betweenClosedStream(-2, 101, -2, 2, 101, 2)
				.filter(pos -> s.overworld().getBlockState(pos).is(Blocks.PACKED_ICE)).count()) <= 1) {
				return i;
			}
			context.waitTick();
		}
		context.takeScreenshot("stuck");
		throw new AssertionError("ice not cleared in 600 ticks");
	}

	private static boolean isIce(TestServerContext server, BlockPos pos) {
		return server.computeOnServer(s -> s.overworld().getBlockState(pos).is(Blocks.PACKED_ICE));
	}

	private static void check(boolean condition, String what) {
		if (!condition) {
			throw new AssertionError("failed: " + what);
		}
		System.out.println("[IceMinerTest] ok: " + what);
	}
}
