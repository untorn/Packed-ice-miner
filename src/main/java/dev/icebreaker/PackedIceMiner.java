package dev.icebreaker;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.lwjgl.glfw.GLFW;

public class PackedIceMiner implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY =
		KeyMapping.Category.register(Identifier.fromNamespaceAndPath("packed-ice-miner", "main"));
	static final KeyMapping GUI_KEY = new KeyMapping(
		"key.packed-ice-miner.gui", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, CATEGORY);
	static final KeyMapping TOGGLE_KEY = new KeyMapping(
		"key.packed-ice-miner.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);

	static final KeyMapping FREECAM_KEY = new KeyMapping(
		"key.packed-ice-miner.freecam", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
	static final KeyMapping FREELOOK_KEY = new KeyMapping(
		"key.packed-ice-miner.freelook", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY);

	static final KeyMapping SPECTATE_KEY = new KeyMapping(
		"key.packed-ice-miner.spectate", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);

	static final KeyMapping FARM_KEY = new KeyMapping(
		"key.packed-ice-miner.farm", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);

	static final KeyMapping FIRST_KEY = new KeyMapping(
		"key.packed-ice-miner.first", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
	static final KeyMapping SECOND_KEY = new KeyMapping(
		"key.packed-ice-miner.second", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
	static final KeyMapping ZOOM_KEY = new KeyMapping(
		"key.packed-ice-miner.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
	static final KeyMapping PROFILE_KEY = new KeyMapping(
		"key.packed-ice-miner.profile", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
	static final KeyMapping COORDS_KEY = new KeyMapping(
		"key.packed-ice-miner.coords", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
	static final KeyMapping CORNERS_KEY = new KeyMapping(
		"key.packed-ice-miner.corners", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);

	static final KeyMapping DROP_KEY = new KeyMapping(
		"key.packed-ice-miner.drop", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
	static final KeyMapping SELECT_KEY = new KeyMapping(
		"key.packed-ice-miner.select_order", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);

	/** The on/off keys of the modules without one above, by their name in the config. */
	static final Map<String, KeyMapping> MODULE_KEYS = new LinkedHashMap<>();
	static {
		Set<String> others = Set.of("ice_miner", "freecam", "free_look", "spectate", "farm_mode", "order_drop", "block_lists", "menu");
		for (String module : Config.MODULES) {
			if (!others.contains(module)) MODULE_KEYS.put(module, new KeyMapping("key.packed-ice-miner." + module, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY));
		}
	}

	private static final Set<KeyMapping> HELD = new HashSet<>();

	/** One press per physical press: holding a key makes the OS repeat it, and vanilla counts every repeat as a click. */
	static boolean pressed(KeyMapping key) {
		boolean clicked = false;
		while (key.consumeClick()) clicked = true;
		boolean fresh = key.isDown() ? HELD.add(key) : !HELD.remove(key);
		return clicked && fresh;
	}

	@Override
	public void onInitializeClient() {
		Config.load();
		Updater.init();
		KeyBindingHelper.registerKeyBinding(GUI_KEY);
		KeyBindingHelper.registerKeyBinding(FIRST_KEY);
		KeyBindingHelper.registerKeyBinding(SECOND_KEY);
		KeyBindingHelper.registerKeyBinding(ZOOM_KEY);
		KeyBindingHelper.registerKeyBinding(PROFILE_KEY);
		KeyBindingHelper.registerKeyBinding(COORDS_KEY);
		KeyBindingHelper.registerKeyBinding(CORNERS_KEY);
		KeyBindingHelper.registerKeyBinding(TOGGLE_KEY);
		KeyBindingHelper.registerKeyBinding(FREECAM_KEY);
		KeyBindingHelper.registerKeyBinding(FREELOOK_KEY);
		KeyBindingHelper.registerKeyBinding(SPECTATE_KEY);
		KeyBindingHelper.registerKeyBinding(FARM_KEY);
		KeyBindingHelper.registerKeyBinding(DROP_KEY);
		KeyBindingHelper.registerKeyBinding(SELECT_KEY);
		MODULE_KEYS.values().forEach(KeyBindingHelper::registerKeyBinding);
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			Freecam.tick(mc);
			FreeLook.tick(mc);
			Spectate.tick(mc);
			if (pressed(FARM_KEY)) {
				if (mc.screen == null && mc.player != null) Farm.toggle();
			}
			MODULE_KEYS.forEach((module, key) -> {
				if (pressed(key) && mc.screen == null && mc.player != null) ClickGui.toggleModule(module);
			});
			if (pressed(PROFILE_KEY)) {
				if (mc.screen == null && mc.player != null) Profiles.next(mc);
			}
			if (pressed(FIRST_KEY)) {
				if (mc.screen == null && mc.player != null) WorkArea.select(mc, true);
			}
			if (pressed(SECOND_KEY)) {
				if (mc.screen == null && mc.player != null) WorkArea.select(mc, false);
			}
			if (pressed(COORDS_KEY)) {
				if (mc.screen == null) WorkArea.copyCoords(mc);
			}
			BuildOutline.tick(mc);
			Farm.tick(mc);
			OrderDrop.tick(mc);
			Updater.tick(mc);
			Survey.refresh(mc);
			Support.tick(mc);
			AutoWalk.tick(mc);
			IceMiner.dig(mc);
			Visuals.tick(mc);
			Effects.tick(mc);
			Esp.tick(mc);
			Privacy.tick(mc);
		});
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (g, delta) -> Visuals.crosshair(g, delta, vanilla));
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, vanilla -> (g, delta) -> {
			if (!Visuals.hides(Config.instance.hideScoreboard)) vanilla.render(g, delta);
		});
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, vanilla -> (g, delta) -> {
			if (!Visuals.hides(Config.instance.hideBossBar)) vanilla.render(g, delta);
		});
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> OrderDrop.chat(message, overlay));
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player instanceof LocalPlayer local) {
				Visuals.attack(local, entity);
				Effects.attack(entity);
			}
			return InteractionResult.PASS;
		});
		HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("packed-ice-miner", "corners"), (g, delta) -> BuildOutline.drawLabels(g));
		HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("packed-ice-miner", "tags"), (g, delta) -> Esp.draw(g));
		HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("packed-ice-miner", "flights"), (g, delta) -> Effects.draw(g));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("packed-ice-miner", "hud"), Hud::render);
		HudEditor.register();
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> Survey.changed(chunk.getPos()));
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> Survey.changed(chunk.getPos()));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (pressed(TOGGLE_KEY)) {
				IceMiner.setEnabled(mc, !IceMiner.isEnabled());
			}
			if (pressed(GUI_KEY)) {
				if (mc.player != null && mc.screen == null) {
					mc.setScreen(new ClickGui());
				}
			}
			Survey.tick(mc);
			IceMiner.tick(mc);
		});
		WorldRenderEvents.END_EXTRACTION.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			try (Gizmos.TemporaryCollection ignored = mc.levelRenderer.collectPerFrameGizmos()) {
				BreakVisuals.render(mc, context.frustum());
				BuildOutline.render(mc);
				Visuals.render(mc, context.camera(), context.worldState(), context.blockOutlines());
				Effects.render(mc, context.camera());
				Esp.render(mc, context.frustum());
			}
		});
	}
}
