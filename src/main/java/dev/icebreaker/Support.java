package dev.icebreaker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

public final class Support {
	private static LocalPlayer owner;
	private static int foodSlot = -1, previousSlot, retryAt;
	private static boolean mending, zoomed;
	private static int lastDamage, attempts, nextThrow;
	private static float pitch, lastPitch;
	private static double scale = 1;
	private static long lastFrame;

	private Support() {
	}

	public static boolean busy() {
		return eating() || mending;
	}

	public static boolean eating() {
		return foodSlot >= 0;
	}

	public static double zoom() {
		long now = System.nanoTime();
		double target = zoomed ? Config.instance.zoomFactor : 1;
		double dt = Math.min(0.1, (now - lastFrame) * 1e-9);
		lastFrame = now;
		scale = Config.instance.smoothZoom ? target + (scale - target) * Math.exp(-16 * dt) : target;
		if (Math.abs(scale - target) < 0.001) scale = target;
		return scale;
	}

	/** Ticks until the use button works again. At 0 a click would place twice in one tick, so 1 is the fastest. */
	public static int placeDelay(LocalPlayer player, int delay) {
		ItemStack main = player.getMainHandItem();
		// The other hand only gets its turn if this one does nothing, so a bucket or rocket here keeps its normal speed.
		boolean fast = fast(player, main) || (main.isEmpty() || main.isDamageableItem()) && fast(player, player.getOffhandItem());
		return Config.instance.fastPlace && fast ? Config.instance.fastDelay : delay;
	}

	private static boolean fast(LocalPlayer player, ItemStack stack) {
		Config c = Config.instance;
		return stack.getUseDuration(player) == 0
			&& (c.fastBlocks && stack.getItem() instanceof BlockItem || c.fastBottles && stack.is(Items.EXPERIENCE_BOTTLE));
	}

	static void tick(Minecraft mc) {
		var p = mc.player;
		var c = Config.instance;
		if (owner != p) {
			owner = p;
			foodSlot = -1;
			retryAt = 0;
			mending = zoomed = false;
			scale = 1;
		}
		if (PackedIceMiner.pressed(PackedIceMiner.ZOOM_KEY)) zoomed = !zoomed;
		if (!c.zoomToggle) zoomed = PackedIceMiner.ZOOM_KEY.isDown();
		if (p == null || mc.gui.screen() != null || !mc.isWindowActive()) zoomed = false;
		if (p == null || mc.gameMode == null || mc.level == null) return;
		var inv = p.getInventory();
		boolean ready = IceMiner.isEnabled() && p.isAlive() && !p.isSpectator() && !p.isCreative()
			&& mc.gui.screen() == null && mc.isWindowActive() && !Freecam.active() && !FreeLook.active()
			&& !mc.options.keyUse.isDown() && !mc.options.keyAttack.isDown() && !IceMiner.isMoving(mc);
		if (eating()) {
			if (ready && c.autoEat && inv.getSelectedSlot() == foodSlot && p.isUsingItem()) return;
			if (p.isUsingItem() && !mc.options.keyUse.isDown()) mc.gameMode.releaseUsingItem(p);
			if (inv.getSelectedSlot() == foodSlot && !mc.options.keyUse.isDown()) inv.setSelectedSlot(previousSlot);
			foodSlot = -1;
			retryAt = p.tickCount + 10;
			return;
		}
		if (mending && (inv.getSelectedSlot() != previousSlot || !ready || !c.autoMend || p.isUsingItem()
				|| Math.abs(p.getXRot() - lastPitch) > 1)) {
			stopMending(p);
			return;
		}
		if (!ready || p.isUsingItem() || p.tickCount < retryAt) return;
		if (!mending && c.autoEat && p.getFoodData().getFoodLevel() <= c.hungerThreshold && p.canEat(false)) {
			int slot = food(inv);
			if (slot >= 0) {
				mc.gameMode.stopDestroyBlock();
				previousSlot = inv.getSelectedSlot();
				inv.setSelectedSlot(slot);
				mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
				if (p.isUsingItem()) foodSlot = slot;
				else {
					inv.setSelectedSlot(previousSlot);
					retryAt = p.tickCount + 20;
				}
				return;
			}
		}
		if (!c.autoMend) return;
		ItemStack tool = p.getMainHandItem();
		if (!tool.is(ItemTags.PICKAXES) || !tool.isDamaged() || tool.getMaxDamage() - tool.getDamageValue() > c.mendAt
				|| !p.getOffhandItem().is(Items.EXPERIENCE_BOTTLE)
				|| EnchantmentHelper.getItemEnchantmentLevel(mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(Enchantments.MENDING), tool) == 0) {
			if (mending) stopMending(p);
			return;
		}
		if (!mending) {
			mc.gameMode.stopDestroyBlock();
			mending = true;
			pitch = p.getXRot();
			previousSlot = inv.getSelectedSlot();
			lastDamage = tool.getDamageValue();
			attempts = 0;
			nextThrow = p.tickCount + 2;
		}
		lastPitch = Mth.approach(p.getXRot(), 90, 12);
		p.setXRot(lastPitch);
		if (lastPitch < 90 || p.tickCount < nextThrow) return;
		if (tool.getDamageValue() < lastDamage) attempts = 0;
		lastDamage = tool.getDamageValue();
		if (attempts >= 8) {
			stopMending(p);
			IceMiner.setEnabled(mc, false);
			Hud.notify("No repair progress", Hud.WARN);
			return;
		}
		mc.gameMode.useItem(p, InteractionHand.OFF_HAND);
		p.swing(InteractionHand.OFF_HAND, p.getOffhandItem().getInteractAnimation(), false);
		attempts++;
		nextThrow = p.tickCount + 12;
	}

	private static void stopMending(LocalPlayer p) {
		if (Math.abs(p.getXRot() - lastPitch) <= 1) p.setXRot(pitch);
		mending = false;
		retryAt = p.tickCount + 10;
	}

	private static int food(Inventory inv) {
		int best = -1;
		float score = 0;
		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			ItemStack stack = inv.getItem(slot);
			var food = stack.get(DataComponents.FOOD);
			var use = stack.get(DataComponents.CONSUMABLE);
			if (food == null || food.canAlwaysEat() || use == null || !use.onConsumeEffects().isEmpty()
					|| stack.is(Items.SUSPICIOUS_STEW)) continue;
			if (food.nutrition() + food.saturation() > score) {
				score = food.nutrition() + food.saturation();
				best = slot;
			}
		}
		return best;
	}
}
