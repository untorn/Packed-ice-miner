package dev.icebreaker;

import dev.icebreaker.mixin.GameRendererAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;

public class PackedIceMiner implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY =
		KeyMapping.Category.register(Identifier.fromNamespaceAndPath("packed-ice-miner", "main"));
	static final KeyMapping GUI_KEY = new KeyMapping(
		"key.packed-ice-miner.gui", InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT, CATEGORY);
	static final KeyMapping TOGGLE_KEY = new KeyMapping(
		"key.packed-ice-miner.toggle", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);

	static final KeyMapping FREECAM_KEY = new KeyMapping(
		"key.packed-ice-miner.freecam", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);
	static final KeyMapping FREELOOK_KEY = new KeyMapping(
		"key.packed-ice-miner.freelook", InputConstants.Type.KEYBOARD, InputConstants.KEY_LALT, CATEGORY);

	static final KeyMapping SPECTATE_KEY = new KeyMapping(
		"key.packed-ice-miner.spectate", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);

	static final KeyMapping FARM_KEY = new KeyMapping(
		"key.packed-ice-miner.farm", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);

	static final KeyMapping FIRST_KEY = new KeyMapping(
		"key.packed-ice-miner.first", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);
	static final KeyMapping SECOND_KEY = new KeyMapping(
		"key.packed-ice-miner.second", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);
	static final KeyMapping ZOOM_KEY = new KeyMapping(
		"key.packed-ice-miner.zoom", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);
	static final KeyMapping PROFILE_KEY = new KeyMapping(
		"key.packed-ice-miner.profile", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);
	static final KeyMapping COORDS_KEY = new KeyMapping(
		"key.packed-ice-miner.coords", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);
	static final KeyMapping CORNERS_KEY = new KeyMapping(
		"key.packed-ice-miner.corners", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);

	static final KeyMapping DROP_KEY = new KeyMapping(
		"key.packed-ice-miner.drop", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);
	static final KeyMapping SELECT_KEY = new KeyMapping(
		"key.packed-ice-miner.select_order", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);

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
		KeyMappingHelper.registerKeyMapping(GUI_KEY);
		KeyMappingHelper.registerKeyMapping(FIRST_KEY);
		KeyMappingHelper.registerKeyMapping(SECOND_KEY);
		KeyMappingHelper.registerKeyMapping(ZOOM_KEY);
		KeyMappingHelper.registerKeyMapping(PROFILE_KEY);
		KeyMappingHelper.registerKeyMapping(COORDS_KEY);
		KeyMappingHelper.registerKeyMapping(CORNERS_KEY);
		KeyMappingHelper.registerKeyMapping(TOGGLE_KEY);
		KeyMappingHelper.registerKeyMapping(FREECAM_KEY);
		KeyMappingHelper.registerKeyMapping(FREELOOK_KEY);
		KeyMappingHelper.registerKeyMapping(SPECTATE_KEY);
		KeyMappingHelper.registerKeyMapping(FARM_KEY);
		KeyMappingHelper.registerKeyMapping(DROP_KEY);
		KeyMappingHelper.registerKeyMapping(SELECT_KEY);
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			Freecam.tick(mc);
			FreeLook.tick(mc);
			Spectate.tick(mc);
			if (pressed(FARM_KEY)) {
				if (mc.gui.screen() == null && mc.player != null) Farm.toggle();
			}
			if (pressed(PROFILE_KEY)) {
				if (mc.gui.screen() == null && mc.player != null) Profiles.next(mc);
			}
			if (pressed(FIRST_KEY)) {
				if (mc.gui.screen() == null && mc.player != null) WorkArea.select(mc, true);
			}
			if (pressed(SECOND_KEY)) {
				if (mc.gui.screen() == null && mc.player != null) WorkArea.select(mc, false);
			}
			if (pressed(COORDS_KEY)) {
				if (mc.gui.screen() == null) WorkArea.copyCoords(mc);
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
			if (!Visuals.hides(Config.instance.hideScoreboard)) vanilla.extractRenderState(g, delta);
		});
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, vanilla -> (g, delta) -> {
			if (!Visuals.hides(Config.instance.hideBossBar)) vanilla.extractRenderState(g, delta);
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
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("packed-ice-miner", "hud"), (g, delta) -> Hud.render(g));
		HudEditor.register();
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> Survey.changed(chunk.getPos()));
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> Survey.changed(chunk.getPos()));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (pressed(TOGGLE_KEY)) {
				IceMiner.setEnabled(mc, !IceMiner.isEnabled());
			}
			if (pressed(GUI_KEY)) {
				if (mc.player != null && mc.gui.screen() == null) {
					mc.gui.setScreen(new ClickGui());
				}
			}
			Survey.tick(mc);
			IceMiner.tick(mc);
		});
		LevelExtractionEvents.END_EXTRACTION.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			try (Gizmos.TemporaryCollection ignored = mc.levelRenderer.collectPerFrameRenderThreadGizmos()) {
				BreakVisuals.render(mc, context.camera().getCullFrustum());
				BuildOutline.render(mc);
				Visuals.render(mc, context.camera(), context.levelState(), ((GameRendererAccessor) mc.gameRenderer).packedIceMiner$blockOutline());
				Effects.render(mc, context.camera());
				Esp.render(mc, context.camera().getCullFrustum());
			}
		});
	}
}
