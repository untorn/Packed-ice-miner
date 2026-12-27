package dev.icebreaker;

import static dev.icebreaker.IceUi.*;
import static dev.icebreaker.MenuDraw.BOLD;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/** Shows players, mobs, items and storage from afar: name tags, boxes and lines. */
public final class Esp {
	// shortcut: only the nearest ones get a tag or a box, so a farm full of items can't eat the frame; raise it if tags go missing.
	private static final int MOST = 64;
	private static final double RANGE = 192;
	private static final float TEXT = 14, ITEM = 24;
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final int[] STORAGE_COLORS = {0xFFA640, 0xFF6B4A, 0x9B6BFF, 0xE06BFF, 0xD9A066, 0x5CA0F5, 0x9FB3C8, 0xFFD25A, 0xFF4D5E};
	private static final BreakVisuals.Group[] STORAGE = new BreakVisuals.Group[STORAGE_COLORS.length];
	private static final Pattern LIFE = Pattern.compile("[\u2764\u2665\u2661]|health|\\bhp\\b", Pattern.CASE_INSENSITIVE);
	private static ClientLevel level;

	static {
		Arrays.setAll(STORAGE, i -> new BreakVisuals.Group());
	}

	private Esp() {
	}

	private record Run(String text, int color, Style style) {
		Run(String text, int color) {
			this(text, color, Style.EMPTY);
		}

		/** Servers draw rank icons with letters of their own font. */
		boolean plain() {
			return style.getFont().equals(FontDescription.DEFAULT) && BOLD.covers(text);
		}

		float width() {
			return plain() ? BOLD.width(text, TEXT) : Minecraft.getInstance().font.width(Component.literal(text).setStyle(style)) * 1.5F;
		}

		/** In the menu's font, or in the game's where that one lacks a letter. */
		void draw(GuiGraphicsExtractor g, float x, float y) {
			if (plain()) {
				BOLD.draw(g, text, x, y, TEXT, color);
				return;
			}
			g.pose().pushMatrix();
			g.pose().translate(x, y + 1);
			g.pose().scale(1.5F);
			g.text(Minecraft.getInstance().font, Component.literal(text).setStyle(style), 0, 0, color, false);
			g.pose().popMatrix();
		}
	}

	/** Whether our name tags take the place of the game's here, and of the texts that ride on a player. */
	public static boolean replaces(Entity entity) {
		Config config = Config.instance;
		if (!config.nameTags) return false;
		if (entity instanceof Player || carrier(entity) != null) return config.tagPlayers;
		return wanted(entity, false, config.tagMobs, config.tagItems, config.tagArmored);
	}

	/** The player a floating text rides on. Servers show balances and ranks that way. */
	private static Player carrier(Entity entity) {
		if (!(entity instanceof Display.TextDisplay || entity instanceof ArmorStand)) return null;
		Entity vehicle = entity.getVehicle();
		while (vehicle != null && !(vehicle instanceof Player)) vehicle = vehicle.getVehicle();
		return (Player) vehicle;
	}

	private static boolean wanted(Entity entity, boolean players, boolean mobs, boolean items, boolean armored) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !entity.isAlive() || entity.isSpectator() || entity.isInvisibleTo(mc.player) || Farm.hides(entity) || Spectate.hides(entity)) return false;
		if (entity instanceof ItemEntity) return items;
		if (entity instanceof Player player) {
			return players && (entity != mc.player || Visuals.showsBody(mc))
				&& (!armored || !Arrays.stream(ARMOR).allMatch(slot -> player.getItemBySlot(slot).isEmpty()));
		}
		return mobs && entity instanceof Mob;
	}

	/** The nearest of them, players before anything else, starting with the farthest so that near ones cover it. */
	private static List<Entity> nearest(Minecraft mc, boolean players, boolean mobs, boolean items, boolean armored) {
		Vec3 eye = mc.gameRenderer.mainCamera().position();
		List<Entity> found = new ArrayList<>();
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity.distanceToSqr(eye) < RANGE * RANGE && wanted(entity, players, mobs, items, armored)) found.add(entity);
		}
		Comparator<Entity> near = Comparator.comparingDouble(entity -> entity.distanceToSqr(eye));
		found.sort(Comparator.<Entity, Boolean>comparing(entity -> !(entity instanceof Player)).thenComparing(near));
		List<Entity> kept = found.subList(0, Math.min(MOST, found.size()));
		kept.sort(near.reversed());
		return kept;
	}

	private static AABB box(Minecraft mc, Entity entity) {
		return entity.getBoundingBox().move(entity.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)).subtract(entity.position()));
	}

	private static int color() {
		return Config.instance.espTheme ? accent() : ARGB.opaque(Config.instance.espColor);
	}

	static void draw(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Config config = Config.instance;
		if (mc.level == null || mc.player == null) return;
		if (config.esp && config.espStyle == 0) {
			var batch = new MenuDraw.Batch(g);
			for (Entity entity : nearest(mc, config.espPlayers, config.espMobs, config.espItems, config.espArmored)) {
				if (entity != mc.player) corners(g, batch, box(mc, entity));
			}
			batch.draw(g);
		}
		if (config.nameTags) {
			Vec3 eye = mc.gameRenderer.mainCamera().position();
			for (Entity entity : nearest(mc, config.tagPlayers, config.tagMobs, config.tagItems, config.tagArmored)) {
				AABB box = box(mc, entity);
				Vec3 top = new Vec3((box.minX + box.maxX) / 2, box.maxY + 0.3, (box.minZ + box.maxZ) / 2);
				float[] at = onScreen(g, top);
				if (at != null) tag(g, entity, at[0], at[1], (float) (config.tagSize * Math.clamp(20 / eye.distanceTo(top), 0.75, 1)));
			}
		}
	}

	/** Brackets around what the box covers on the screen. */
	private static void corners(GuiGraphicsExtractor g, MenuDraw.Batch batch, AABB box) {
		float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
		for (int i = 0; i < 8; i++) {
			float[] at = onScreen(g, new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ));
			if (at == null) return;
			left = Math.min(left, at[0]);
			top = Math.min(top, at[1]);
			right = Math.max(right, at[0]);
			bottom = Math.max(bottom, at[1]);
		}
		if (right < 0 || bottom < 0 || left > g.guiWidth() || top > g.guiHeight()) return;
		float pixel = 1F / Minecraft.getInstance().getWindow().getGuiScale(), line = (float) Config.instance.espWidth * pixel;
		float length = Math.min(right - left, bottom - top) / 3;
		// A dark edge first, so the brackets also stand out against snow and sky.
		for (int pass = 0; pass < 2; pass++) {
			float grow = pass == 0 ? pixel : 0;
			int color = pass == 0 ? 0x80000000 : color();
			for (int i = 0; i < 4; i++) {
				float x = (i & 1) == 0 ? left : right - length, y = (i & 2) == 0 ? top : bottom - line;
				batch.rect(x - grow, y - grow, length + 2 * grow, line + 2 * grow, color, 0);
				x = (i & 1) == 0 ? left : right - line;
				y = (i & 2) == 0 ? top : bottom - length;
				batch.rect(x - grow, y - grow, line + 2 * grow, length + 2 * grow, color, 0);
			}
		}
	}

	private static void add(List<Run> runs, Component text) {
		// Here and not letter by letter: a name can have a color for each of them.
		Privacy.hide(text).visitWithoutResult((style, part) -> {
			if (!part.isEmpty()) runs.add(new Run(part.replace('\n', ' '), style.getColor() == null ? -1 : ARGB.opaque(style.getColor().getValue()), style));
			return Optional.empty();
		}, Style.EMPTY);
	}

	/** The name with everything the server writes around it, such as a rank or a balance. */
	private static void name(List<Run> runs, Player player) {
		Component name = player.getDisplayName();
		List<Component> more = new ArrayList<>();
		for (Entity rider : player.getIndirectPassengers()) {
			if (carrier(rider) != player) continue;
			Component text = rider instanceof Display.TextDisplay display ? display.getText() : rider.isCustomNameVisible() ? rider.getDisplayName() : Component.empty();
			if (text.getString().contains(player.getGameProfile().name())) name = text;
			else if (!text.getString().isBlank()) more.add(text);
		}
		var board = player.level().getScoreboard();
		var below = board.getDisplayObjective(DisplaySlot.BELOW_NAME);
		if (below != null && !life(below) && board.getPlayerScoreInfo(player, below) != null && player instanceof AbstractClientPlayer shown) more.add(shown.belowNameDisplay());
		add(runs, name);
		for (Component text : more) {
			runs.add(new Run(" ", -1));
			add(runs, text);
		}
		// The line below a name ends with a space if its score has no title.
		if (runs.getLast().text.isBlank()) runs.removeLast();
	}

	/** Many servers only tell the real health below the name. Others show something else there. */
	private static boolean life(Objective below) {
		return below.getRenderType() == ObjectiveCriteria.RenderType.HEARTS || LIFE.matcher(below.getDisplayName().getString()).find();
	}

	private static Run health(LivingEntity entity) {
		float health = entity.getHealth() + entity.getAbsorptionAmount();
		if (entity instanceof Player player) {
			var board = player.level().getScoreboard();
			var below = board.getDisplayObjective(DisplaySlot.BELOW_NAME);
			var score = below == null || !life(below) ? null : board.getPlayerScoreInfo(player, below);
			if (score != null) health = score.value();
		}
		float share = Math.clamp(health / Math.max(1, entity.getMaxHealth()), 0, 1);
		int color = share < 0.5F ? ARGB.srgbLerp(share * 2, 0xFFFF5A5A, 0xFFFFD25A) : ARGB.srgbLerp(share * 2 - 1, 0xFFFFD25A, 0xFF6DE4A8);
		return new Run(" " + (health % 1 < 0.05F ? String.valueOf((int) health) : String.format(Locale.ROOT, "%.1f", health)), color);
	}

	private static void tag(GuiGraphicsExtractor g, Entity entity, float x, float y, float size) {
		Config config = Config.instance;
		List<Run> runs = new ArrayList<>();
		List<ItemStack> gear = new ArrayList<>();
		if (entity instanceof ItemEntity item) {
			add(runs, item.getItem().getStyledHoverName());
			if (item.getItem().getCount() > 1) runs.add(new Run(" x" + item.getItem().getCount(), ARGB.opaque(MUTED)));
		} else {
			if (entity instanceof Player player) name(runs, player);
			else add(runs, entity.getDisplayName());
			if (config.tagHealth && entity instanceof LivingEntity living) runs.add(health(living));
		}
		if (entity instanceof Player player) {
			if (config.tagArmor) for (EquipmentSlot slot : ARMOR) gear.add(player.getItemBySlot(slot));
			if (config.tagHands) {
				gear.add(player.getOffhandItem());
				gear.add(player.getMainHandItem());
			}
			gear.removeIf(ItemStack::isEmpty);
		}
		float w = 20;
		for (Run run : runs) w += run.width();
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size * (float) config.hudScale / Minecraft.getInstance().getWindow().getGuiScale());
		g.pose().translate(-w / 2, -30);
		panel(g, 0, 0, w, 30, background() & 0xffffff | Math.round(255 * (float) config.tagOpacity) << 24, 0x24ffffff, 1);
		float at = 10;
		for (Run run : runs) {
			run.draw(g, at, 7);
			at += run.width();
		}
		at = (w - gear.size() * (ITEM + 2) + 2) / 2;
		for (ItemStack stack : gear) {
			g.pose().pushMatrix();
			g.pose().translate(at, -ITEM - 5);
			g.pose().scale(ITEM / 16);
			g.item(stack, 0, 0);
			g.itemDecorations(Minecraft.getInstance().font, stack, 0, 0);
			g.pose().popMatrix();
			at += ITEM + 2;
		}
		g.pose().popMatrix();
	}

	static void render(Minecraft mc, Frustum view) {
		Config config = Config.instance;
		if (mc.player == null) return;
		if (config.storage) {
			for (int i = 0; i < STORAGE.length; i++) {
				STORAGE[i].draw(GizmoStyle.strokeAndFill(ARGB.color(0.9F, STORAGE_COLORS[i]), 2, ARGB.color((float) config.storageFill, STORAGE_COLORS[i])), view, true);
			}
		}
		if (!config.esp || config.espStyle == 0 && !config.espTracers) return;
		var camera = mc.gameRenderer.mainCamera();
		Vec3 start = camera.position().add(new Vec3(camera.forwardVector()));
		for (Entity entity : nearest(mc, config.espPlayers, config.espMobs, config.espItems, config.espArmored)) {
			if (entity == mc.player) continue;
			AABB box = box(mc, entity);
			float width = (float) config.espWidth;
			if (config.espStyle == 1) Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color(), width, ARGB.color((float) config.espFill, color()))).setAlwaysOnTop();
			if (config.espTracers) Gizmos.line(start, box.getCenter(), ARGB.color(0.7F, color()), width).setAlwaysOnTop();
		}
	}

	static void tick(Minecraft mc) {
		boolean moved = level != mc.level;
		level = mc.level;
		if (moved || !Config.instance.storage) for (var group : STORAGE) group.clear();
		if (mc.player == null || !Config.instance.storage || !moved && mc.player.tickCount % 20 != 0) return;
		LongOpenHashSet[] found = new LongOpenHashSet[STORAGE.length];
		Arrays.setAll(found, i -> new LongOpenHashSet());
		int range = Config.instance.storageRange, chunks = Mth.ceil(range / 16F);
		BlockPos center = mc.player.blockPosition();
		for (int x = -chunks; x <= chunks; x++) {
			for (int z = -chunks; z <= chunks; z++) {
				var chunk = level.getChunkSource().getChunkNow((center.getX() >> 4) + x, (center.getZ() >> 4) + z);
				if (chunk == null) continue;
				for (BlockEntity block : chunk.getBlockEntities().values()) {
					int kind = kind(block);
					if (kind >= 0 && block.getBlockPos().closerThan(center, range) && (!Config.instance.storageDeep || block.getBlockPos().getY() < 0)) {
						found[kind].add(block.getBlockPos().asLong());
					}
				}
			}
		}
		for (int i = 0; i < found.length; i++) STORAGE[i].set(found[i]);
	}

	/** Which color a block gets, or -1 for none. */
	private static int kind(BlockEntity block) {
		Config config = Config.instance;
		if (block instanceof ChestBlockEntity) return !config.storageChests ? -1 : block instanceof TrappedChestBlockEntity ? 1 : 0;
		if (block instanceof EnderChestBlockEntity) return config.storageEnder ? 2 : -1;
		if (block instanceof ShulkerBoxBlockEntity) return config.storageShulkers ? 3 : -1;
		if (block instanceof BarrelBlockEntity) return config.storageBarrels ? 4 : -1;
		if (block instanceof HopperBlockEntity) return config.storageHoppers ? 5 : -1;
		if (block instanceof DispenserBlockEntity || block instanceof CrafterBlockEntity) return config.storageMachines ? 6 : -1;
		if (block instanceof AbstractFurnaceBlockEntity) return config.storageFurnaces ? 7 : -1;
		return block instanceof SpawnerBlockEntity && config.storageSpawners ? 8 : -1;
	}
}
