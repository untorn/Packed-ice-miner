package dev.icebreaker;

import com.google.common.base.Throwables;
import com.mojang.blaze3d.Blaze3D;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** Order Drop: opens your orders and drops what was delivered, page by page. Every step goes into logs/order-drop.log. */
public final class OrderDrop {
	/** What the next tick waits for or does. */
	private enum Step { OPEN, ORDERS, YOURS, ORDER, COLLECT, PAGE, NEXT, DROPPED }

	/** The first 45 slots hold orders or items, the buttons come after them. */
	private static final int ITEMS = 45, YOURS_BUTTON = 51, COLLECT_BUTTON = 13, NEXT_BUTTON = 53;
	/** Ticks without news from the server until a menu counts as complete, and until an empty one counts as empty. */
	private static final int SETTLED = 3, EMPTY = 20;
	private static final int OPEN_LIMIT = 200, LIMIT = 100, PAGE_LIMIT = 80, PAUSE = 40;
	private static final int MAX_FLIPS = 2, MAX_TRIES = 3;
	private static final int GROUND = 8;
	private static final long LOG_LIMIT = 4 << 20;
	private static final Path LOG = FabricLoader.getInstance().getGameDir().resolve("logs/order-drop.log");
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
	/** Servers write menus in these small capitals. */
	private static final String SMALL = "\u1d00\u0299\u1d04\u1d05\u1d07\ua730\u0262\u029c\u026a\u1d0a\u1d0b\u029f\u1d0d\u0274\u1d0f\u1d18\u01eb\u0280\u0455\ua731\u1d1b\u1d1c\u1d20\u1d21\u028f\u1d22",
		PLAIN = "abcdefghijklmnopqrsstuvwyz";

	private static boolean running, closing, advance, fell, waiting;
	private static Step step;
	private static ClientLevel level;
	/** The open menu and the server's count of its updates. A click of ours changes the items on screen at once, but never this. */
	private static long seen, clicked;
	private static long started, sent;
	private static int since, quiet, rest;
	private static int order, listed, pages, flips, tries, unsure;
	private static int taken, onGround, dropped, items;
	private static Set<Item> kinds = Set.of();
	private static List<String> before = List.of();
	private static String titleBefore = "", bar = "";

	private OrderDrop() {
	}

	static boolean running() {
		return running;
	}

	static void toggle(Minecraft mc) {
		if (running) {
			stop(mc, "stopped", Hud.OFF);
			return;
		}
		if (mc.player == null) {
			return;
		}
		Config config = Config.instance;
		running = true;
		advance = waiting = false;
		level = mc.level;
		started = Util.getMillis();
		seen = -1;
		quiet = rest = listed = pages = flips = tries = unsure = dropped = items = 0;
		order = config.dropWhich == 1 ? 1 : config.dropOrder;
		step = Step.OPEN;
		since = 0;
		try {
			if (Files.exists(LOG) && Files.size(LOG) > LOG_LIMIT) {
				Files.move(LOG, LOG.resolveSibling("order-drop.old.log"), StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			LogUtils.getLogger().warn("Could not move {}", LOG, e);
		}
		log("START mod " + FabricLoader.getInstance().getModContainer("packed-ice-miner").orElseThrow().getMetadata().getVersion()
			+ " minecraft " + FabricLoader.getInstance().getRawGameVersion() + " orders=" + Config.ORDERS[config.dropWhich] + " order=" + config.dropOrder
			+ " untilEmpty=" + config.dropUntilEmpty + " pages=" + config.dropPages + " delay=" + config.dropDelay);
		Hud.notify("Order Drop: started", Hud.ON);
	}

	static void tick(Minecraft mc) {
		if (PackedIceMiner.pressed(PackedIceMiner.DROP_KEY) && mc.gui.screen() == null) {
			toggle(mc);
		}
		if (!running) {
			return;
		}
		try {
			if (mc.player == null || mc.level != level) {
				stop(mc, "you left the world", Hud.WARN);
			} else if (!mc.player.isAlive()) {
				stop(mc, "you died", Hud.WARN);
			} else if (mc.player.hurtTime > 0) {
				stop(mc, "you took damage", Hud.WARN);
			} else {
				step(mc);
			}
		} catch (RuntimeException e) {
			log("ERROR " + Throwables.getStackTraceAsString(e));
			stop(mc, "error, see the log", Hud.WARN);
		}
	}

	private static void step(Minecraft mc) {
		AbstractContainerMenu menu = mc.player.containerMenu;
		boolean open = menu != mc.player.inventoryMenu && mc.gui.screen() instanceof AbstractContainerScreen<?>;
		long now = open ? ((long) menu.containerId << 32) + menu.getStateId() : -1;
		quiet = now == seen ? quiet + 1 : 0;
		if (waiting && now != clicked) {
			waiting = false;
			log("the server answered after " + (Util.getMillis() - sent) + " ms");
		}
		seen = now;
		since++;
		rest--;
		List<ItemStack> slots = open ? top(menu) : List.of();
		String title = open ? plain(mc.gui.screen().getTitle()) : "";
		if (quiet == SETTLED) {
			log(open ? "menu " + menu.containerId + " \"" + mc.gui.screen().getTitle().getString() + "\" (" + title + ") update " + menu.getStateId() + contents(slots) : "no menu is open");
		}
		boolean ready = open && now != clicked && (quiet >= SETTLED || since > LIMIT / 2);
		switch (step) {
			case OPEN -> {
				if (menu != mc.player.inventoryMenu) {
					close(mc);
				} else if (mc.gui.screen() != null) {
					mc.gui.screen().onClose();
				} else if (rest <= 0 && quiet >= SETTLED) {
					log("command /orders");
					mc.player.connection.sendCommand("orders");
					sent(-1);
					go(Step.ORDERS);
				}
			}
			case ORDERS -> {
				int button = find(slots, ITEMS, "your order");
				if (button < 0 && title.contains("orders") && !title.contains("auction") && usable(slots, YOURS_BUTTON)) {
					button = YOURS_BUTTON;
				}
				if (ready && yours(title, slots)) {
					pick(mc, slots);
				} else if (ready && button >= 0) {
					click(mc, slots, title, button, Step.YOURS);
				} else if (since > OPEN_LIMIT) {
					retry(mc, "/orders did not open", PAUSE);
				}
			}
			case YOURS -> {
				// Your own orders under a title we don't know. The same title is still everyone's orders: never click those.
				if (ready && (yours(title, slots) || since > LIMIT / 2 && !title.equals(titleBefore))) {
					pick(mc, slots);
				} else if (since > LIMIT) {
					retry(mc, "your orders did not open", PAUSE);
				}
			}
			case ORDER -> {
				int button = find(slots, 0, "collect");
				if (button < 0 && quiet >= EMPTY && usable(slots, COLLECT_BUTTON)) {
					button = COLLECT_BUTTON;
				}
				if (ready && !yours(title, slots) && button >= 0) {
					click(mc, slots, title, button, Step.COLLECT);
				} else if (since > LIMIT) {
					retry(mc, "the order did not open", PAUSE);
				}
			}
			case COLLECT -> {
				if (ready && dropButton(slots) >= 0) {
					go(Step.PAGE);
				} else if (since > LIMIT) {
					if (Config.instance.dropWhich == 1) {
						log("order " + order + " has no collect menu, skipping it");
						orderDone(mc);
					} else {
						retry(mc, "nothing to collect", PAUSE);
					}
				}
			}
			case PAGE -> page(mc, slots, title, open, ready);
			case NEXT -> {
				if (ready || since > PAGE_LIMIT) {
					go(Step.PAGE);
				}
			}
			case DROPPED -> {
				fell |= ground(mc) > onGround;
				boolean changed = ready && (now >> 32 != clicked >> 32 || !goods(slots).equals(before));
				if (changed || fell && (ready || !open)) {
					dropped++;
					items += taken;
					unsure = tries = flips = 0;
					log("dropped page " + pages + ": " + taken + " items, on the ground " + fell + ", menu changed " + changed + ", total " + items);
					pageDone(mc);
				} else if (since > PAGE_LIMIT) {
					log("no sign that page " + pages + " was dropped, menu open " + open + ", answered " + (now != clicked));
					if (++unsure == MAX_TRIES) {
						stop(mc, "the server drops nothing", Hud.WARN);
					} else {
						pageDone(mc);
					}
				}
			}
		}
	}

	private static void page(Minecraft mc, List<ItemStack> slots, String title, boolean open, boolean ready) {
		if (!open && quiet >= SETTLED) {
			retry(mc, "the server closed the menu", 0);
			return;
		}
		if (rest > 0) {
			since = 0;
			return;
		}
		if (!ready) {
			if (since > PAGE_LIMIT) retry(mc, "the collect menu stopped answering", PAUSE);
			return;
		}
		int count = 0;
		Set<Item> found = new HashSet<>();
		for (int i = 0; i < Math.min(ITEMS, slots.size()); i++) {
			if (filler(slots.get(i))) continue;
			count += slots.get(i).getCount();
			found.add(slots.get(i).getItem());
		}
		int drop = dropButton(slots), next = nextButton(slots);
		if (count > 0 && drop >= 0) {
			taken = count;
			kinds = found;
			onGround = ground(mc);
			fell = false;
			pages++;
			click(mc, slots, title, drop, Step.DROPPED);
		} else if (count > 0) {
			if (since > PAGE_LIMIT) retry(mc, "no Drop button in the menu", PAUSE);
		} else if (quiet >= EMPTY || since > PAGE_LIMIT) {
			if (next >= 0 && flips < MAX_FLIPS) {
				flips++;
				click(mc, slots, title, next, Step.NEXT);
			} else {
				log("order " + order + " is empty");
				orderDone(mc);
			}
		}
	}

	private static void pick(Minecraft mc, List<ItemStack> slots) {
		List<Integer> orders = new ArrayList<>();
		for (int i = 0; i < Math.min(ITEMS, slots.size()); i++) {
			if (!filler(slots.get(i)) && !plain(slots.get(i).getHoverName()).contains("new order")) orders.add(i);
		}
		// An emptied order can leave the list, and the next one moves into its place. That one is not yours to drop unless you chose all.
		if (!advance && orders.size() < listed) {
			log("order " + order + " left the list");
			if (Config.instance.dropWhich == 0) {
				finish(mc);
				return;
			}
			pages = flips = 0;
		}
		int target = advance && orders.size() >= listed ? order + 1 : order;
		if (target > orders.size()) {
			if (quiet < EMPTY && since <= LIMIT) {
				return;
			}
			log(orders.size() + " orders, wanted number " + target);
			if (Config.instance.dropWhich == 1) {
				finish(mc);
			} else {
				stop(mc, "you have no order " + target, Hud.WARN);
			}
			return;
		}
		order = target;
		listed = orders.size();
		advance = false;
		log("order " + order + " of " + listed);
		click(mc, slots, plain(mc.gui.screen().getTitle()), orders.get(order - 1), Step.ORDER);
	}

	private static void pageDone(Minecraft mc) {
		if (!Config.instance.dropUntilEmpty && pages >= Config.instance.dropPages) {
			orderDone(mc);
			return;
		}
		rest = (int) Math.round(Config.instance.dropDelay * 20);
		go(Step.PAGE);
	}

	private static void orderDone(Minecraft mc) {
		if (Config.instance.dropWhich == 0) {
			finish(mc);
			return;
		}
		advance = true;
		pages = flips = tries = 0;
		rest = (int) Math.round(Config.instance.dropDelay * 20);
		go(Step.OPEN);
	}

	private static void finish(Minecraft mc) {
		stop(mc, dropped == 0 ? "nothing to drop" : "dropped " + dropped + (dropped == 1 ? " page, " : " pages, ") + items + " items", dropped == 0 ? Hud.WARN : Hud.ON);
	}

	private static void retry(Minecraft mc, String problem, int pause) {
		log("PROBLEM " + problem + ", try " + (tries + 1) + " of " + MAX_TRIES + ", on screen " + (mc.gui.screen() == null ? "nothing" : mc.gui.screen().getClass().getSimpleName()) + contents(top(mc.player.containerMenu)));
		if (++tries == MAX_TRIES) {
			stop(mc, problem, Hud.WARN);
			return;
		}
		rest = pause;
		go(Step.OPEN);
	}

	private static void go(Step next) {
		step = next;
		since = 0;
	}

	private static void sent(long state) {
		clicked = state;
		waiting = true;
		sent = Util.getMillis();
	}

	private static void click(Minecraft mc, List<ItemStack> slots, String title, int slot, Step next) {
		log("click slot " + slot + ": " + describe(slots.get(slot)));
		before = goods(slots);
		titleBefore = title;
		sent(seen);
		mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, ContainerInput.PICKUP, mc.player);
		go(next);
	}

	private static void stop(Minecraft mc, String text, int type) {
		end(text, type);
		close(mc);
	}

	private static void end(String text, int type) {
		log("END " + text + ", dropped " + dropped + " pages with " + items + " items in " + (Util.getMillis() - started) / 1000 + " s");
		running = false;
		Hud.notify("Order Drop: " + text, type);
	}

	private static void close(Minecraft mc) {
		if (mc.player == null || mc.player.containerMenu == mc.player.inventoryMenu) {
			return;
		}
		closing = true;
		mc.player.closeContainer();
		closing = false;
	}

	/** Runs when the game closes a menu itself, as it does for Esc. A menu the server closes doesn't come through here. */
	public static void menuClosed() {
		if (running && !closing) {
			end("you closed the menu", Hud.OFF);
		}
	}

	/** Servers explain in chat or above the hotbar why a menu doesn't open. The second repeats all the time. */
	static void chat(Component message, boolean overlay) {
		String text = message.getString();
		if (running && !(overlay && text.equals(bar))) {
			log((overlay ? "action bar: " : "chat: ") + text);
		}
		if (overlay) bar = text;
	}

	/** Opens the log, or returns false when there is none yet. */
	static boolean openLog() {
		if (!Files.exists(LOG)) {
			return false;
		}
		Blaze3D.openPath(LOG);
		return true;
	}

	private static List<ItemStack> top(AbstractContainerMenu menu) {
		List<ItemStack> slots = new ArrayList<>();
		for (Slot slot : menu.slots) {
			if (slot.container instanceof Inventory) break;
			slots.add(slot.getItem());
		}
		return slots;
	}

	private static boolean yours(String title, List<ItemStack> slots) {
		int button = find(slots, 0, "new order");
		return title.contains("your orders") || button >= 0 && button < ITEMS;
	}

	private static int dropButton(List<ItemStack> slots) {
		for (int i = ITEMS; i < slots.size(); i++) {
			if (slots.get(i).is(Items.DROPPER) || plain(slots.get(i).getHoverName()).equals("drop")) return i;
		}
		return -1;
	}

	private static int nextButton(List<ItemStack> slots) {
		int button = find(slots, ITEMS, "next");
		return button < 0 && slots.size() > NEXT_BUTTON && slots.get(NEXT_BUTTON).is(Items.ARROW) ? NEXT_BUTTON : button;
	}

	private static int find(List<ItemStack> slots, int from, String name) {
		for (int i = from; i < slots.size(); i++) {
			if (!slots.get(i).isEmpty() && plain(slots.get(i).getHoverName()).contains(name)) return i;
		}
		return -1;
	}

	/** Whether a button can be clicked for its place alone, because its name says nothing. */
	private static boolean usable(List<ItemStack> slots, int slot) {
		return slots.size() > slot && !filler(slots.get(slot)) && !plain(slots.get(slot).getHoverName()).matches(".*(cancel|delete|remove|back|close|edit).*");
	}

	/** Empty, or a nameless pane that only decorates. Someone can also order real panes. */
	private static boolean filler(ItemStack stack) {
		return stack.isEmpty() || BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("glass_pane") && plain(stack.getHoverName()).matches("[^a-z0-9]*");
	}

	/** How many of the page's items lie around you. */
	private static int ground(Minecraft mc) {
		int count = 0;
		for (ItemEntity item : mc.level.getEntitiesOfClass(ItemEntity.class, mc.player.getBoundingBox().inflate(GROUND))) {
			if (kinds.contains(item.getItem().getItem())) count += item.getItem().getCount();
		}
		return count;
	}

	private static String plain(Component text) {
		StringBuilder plain = new StringBuilder();
		for (char c : text.getString().replaceAll("\u00a7.", "").toCharArray()) {
			int small = SMALL.indexOf(c);
			plain.append(small < 0 ? c : PLAIN.charAt(small));
		}
		return plain.toString().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
	}

	private static List<String> goods(List<ItemStack> slots) {
		return slots.stream().limit(ITEMS).map(OrderDrop::describe).toList();
	}

	private static String describe(ItemStack stack) {
		if (stack.isEmpty()) {
			return "";
		}
		StringBuilder text = new StringBuilder(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + " x" + stack.getCount() + " \"" + stack.getHoverName().getString() + "\"");
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore != null) {
			lore.lines().forEach(line -> text.append(" | ").append(line.getString()));
		}
		return text.toString();
	}

	/** Every filled slot on its own line, with equal neighbors on one. */
	private static String contents(List<ItemStack> slots) {
		List<String> all = slots.stream().map(OrderDrop::describe).toList();
		StringBuilder text = new StringBuilder(", " + all.size() + " slots");
		for (int i = 0, end; i < all.size(); i = end) {
			end = i + 1;
			while (end < all.size() && all.get(end).equals(all.get(i))) end++;
			if (!all.get(i).isEmpty()) text.append("\n    ").append(end - i > 1 ? i + "-" + (end - 1) : i).append(": ").append(all.get(i));
		}
		return text.toString();
	}

	private static void log(String text) {
		try {
			Files.createDirectories(LOG.getParent());
			Files.writeString(LOG, TIME.format(LocalDateTime.now()) + " [" + step + "] " + text + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException e) {
			LogUtils.getLogger().warn("Could not write {}", LOG, e);
		}
	}
}
