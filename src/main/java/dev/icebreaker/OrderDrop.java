package dev.icebreaker;

import com.google.common.base.Throwables;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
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

/** Order Drop: reads your orders and drops what was delivered, page by page. Every step goes into logs/order-drop.log. */
public final class OrderDrop {
	/** What the next tick waits for or does. */
	private enum Step { OPEN, ORDERS, YOURS, ORDER, COLLECT, PAGE, DROPPED }

	/** One of your orders as the menu lists it. */
	record Order(int slot, ItemStack item, String name, String delivered, String requested, double have, double wanted, String price, double each, String time, boolean done) {
		String state() {
			return done ? "Completed" : time.isEmpty() ? "" : "Ends in " + time;
		}
	}

	/** The first 45 slots hold orders or items, the buttons come after them. */
	private static final int ITEMS = 45, YOURS_BUTTON = 51, COLLECT_BUTTON = 13, NEXT_BUTTON = 53;
	/** Ticks without news from the server until an unfamiliar menu counts as complete, and until an empty page counts as empty. */
	private static final int SETTLED = 3, EMPTY = 10;
	private static final int OPEN_LIMIT = 200, LIMIT = 100, PAGE_LIMIT = 80, PAUSE = 40;
	private static final int MAX_TRIES = 3;
	private static final int GROUND = 8;
	private static final int BACK_TIME = 1000, BACK_LIMIT = 5;
	private static final long LOG_LIMIT = 4 << 20;
	private static final Path LOG = FabricLoader.getInstance().getGameDir().resolve("logs/order-drop.log");
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
	/** Servers write menus in these small capitals. */
	private static final String SMALL = "\u1d00\u0299\u1d04\u1d05\u1d07\ua730\u0262\u029c\u026a\u1d0a\u1d0b\u029f\u1d0d\u0274\u1d0f\u1d18\u01eb\u0280\u0455\ua731\u1d1b\u1d1c\u1d20\u1d21\u028f\u1d22",
		PLAIN = "abcdefghijklmnopqrsstuvwyz";

	private static final String NUMBER = "([\\d,]+(?:\\.\\d+)?[kmbt]?)";
	private static final Pattern DELIVERED = Pattern.compile(NUMBER + " ?/ ?" + NUMBER + " delivered.*"), PRICE = Pattern.compile("(\\$) ?" + NUMBER + " each.*"),
		UNTIL = Pattern.compile("(.+?) until .*"), STACK = Pattern.compile(".* x([\\d,]+)"), MORE = Pattern.compile("and ([\\d,]+) more.*");

	private static List<Order> orders = List.of();
	private static long checked;
	/** The account and server the orders belong to. */
	private static String place = "";
	/** Items that still wait in the chosen order, or -1 when unknown. */
	private static int left = -1;

	private static boolean running, checking, fromMenu, closing, advance, fell, waiting, cleared;
	private static Step step;
	private static ClientLevel level;
	/** The open menu and the server's count of its updates. A click of ours changes the items on screen at once, but never this. */
	private static long seen, clicked, noted;
	private static long started, sent, closed;
	private static int since, quiet, rest;
	private static int order, listed, pages, fresh, tries, unsure;
	private static int taken, onGround, dropped, items, reopened;
	private static Set<Item> kinds = Set.of();
	private static List<String> before = List.of();
	private static String titleBefore = "", bar = "";

	private OrderDrop() {
	}

	static boolean running() {
		return running;
	}

	static List<Order> orders() {
		return orders;
	}

	/** Items that still wait in this order of the list, or -1 when only the server knows. */
	static int left(int index) {
		return index == order - 1 ? left : -1;
	}

	static String age() {
		long seconds = (Util.getMillis() - checked) / 1000;
		return orders.isEmpty() ? "" : seconds < 5 ? "now" : seconds < 60 ? seconds + "s ago" : seconds < 3600 ? seconds / 60 + "m ago" : seconds / 3600 + "h ago";
	}

	static void toggle(Minecraft mc) {
		if (running) {
			stop(mc, "stopped", Hud.OFF);
		} else {
			start(mc, false);
		}
	}

	/** Reads your orders, closes the server's menu and lets you choose one. */
	static void select(Minecraft mc) {
		if (!running) start(mc, true);
	}

	private static void start(Minecraft mc, boolean check) {
		if (mc.player == null) {
			return;
		}
		Config config = Config.instance;
		running = true;
		checking = check;
		fromMenu = mc.gui.screen() instanceof ClickGui;
		advance = waiting = cleared = false;
		level = mc.level;
		started = Util.getMillis();
		seen = noted = left = -1;
		quiet = rest = listed = pages = fresh = tries = unsure = dropped = items = 0;
		order = config.dropWhich == 1 && !check ? 1 : config.dropOrder;
		step = Step.OPEN;
		since = 0;
		try {
			if (Files.exists(LOG) && Files.size(LOG) > LOG_LIMIT) {
				Files.move(LOG, LOG.resolveSibling("order-drop.old.log"), StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			LogUtils.getLogger().warn("Could not move {}", LOG, e);
		}
		log((check ? "CHECK" : "START") + " mod " + FabricLoader.getInstance().getModContainer("packed-ice-miner").orElseThrow().getMetadata().getVersion()
			+ " minecraft " + FabricLoader.getInstance().getRawGameVersion() + " orders=" + Config.ORDERS[config.dropWhich] + " order=" + config.dropOrder
			+ " untilEmpty=" + config.dropUntilEmpty + " pages=" + config.dropPages + " delay=" + config.dropDelay);
		if (!check) Hud.notify("Order Drop: started", Hud.ON);
	}

	static void tick(Minecraft mc) {
		if (PackedIceMiner.pressed(PackedIceMiner.DROP_KEY) && mc.gui.screen() == null) {
			toggle(mc);
		}
		if (PackedIceMiner.pressed(PackedIceMiner.SELECT_KEY) && mc.gui.screen() == null) {
			select(mc);
		}
		if (mc.player != null && !orders.isEmpty() && !place(mc).equals(place)) {
			orders = List.of();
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
			note(mc, slots, title);
		}
		boolean answered = open && now != clicked, settled = answered && (quiet >= SETTLED || since > LIMIT / 2);
		switch (step) {
			case OPEN -> {
				if (menu != mc.player.inventoryMenu) {
					close(mc);
				} else if (mc.gui.screen() != null) {
					mc.gui.screen().onClose();
				}
				if (rest <= 0) {
					log("command /orders");
					mc.player.connection.sendCommand("orders");
					sent(-1);
					go(Step.ORDERS);
				}
			}
			case ORDERS -> {
				int button = find(slots, ITEMS, "your order");
				if (button < 0 && settled && title.contains("orders") && !title.contains("auction") && usable(slots, YOURS_BUTTON)) {
					button = YOURS_BUTTON;
				}
				if (answered && yours(title, slots)) {
					pick(mc, slots, title, settled);
				} else if (answered && button >= 0) {
					click(mc, slots, title, button, Step.YOURS);
				} else if (since > OPEN_LIMIT) {
					retry(mc, "/orders did not open", PAUSE);
				}
			}
			case YOURS -> {
				// Your own orders under a title we don't know. The same title is still everyone's orders: never click those.
				if (answered && (yours(title, slots) || since > LIMIT / 2 && !title.equals(titleBefore))) {
					pick(mc, slots, title, settled);
				} else if (since > LIMIT) {
					retry(mc, "your orders did not open", PAUSE);
				}
			}
			case ORDER -> {
				int button = find(slots, 0, "collect");
				if (button < 0 && quiet >= EMPTY && usable(slots, COLLECT_BUTTON)) {
					button = COLLECT_BUTTON;
				}
				if (answered && !yours(title, slots) && button >= 0) {
					int count = waiting(slots.get(button));
					boolean emptied = count < 0 && left >= 0 && pages > 0;
					left = emptied ? 0 : count;
					log(left < 0 ? "the order doesn't say what is left" : left + " items left");
					if (checking) {
						note(mc, slots, title);
						checkDone(mc);
					} else if (emptied) {
						orderDone(mc);
					} else {
						click(mc, slots, title, button, Step.COLLECT);
					}
				} else if (since > LIMIT) {
					if (checking) checkDone(mc);
					else if (pages > 0) orderDone(mc);
					else retry(mc, "the order did not open", PAUSE);
				}
			}
			case COLLECT -> {
				if (answered && dropButton(slots) >= 0) {
					fresh = 0;
					cleared = false;
					go(Step.PAGE);
					page(mc, slots, title, open, answered);
				} else if (since > LIMIT) {
					if (Config.instance.dropWhich == 1 || pages > 0) {
						log("order " + order + " has nothing to collect");
						orderDone(mc);
					} else {
						retry(mc, "nothing to collect", PAUSE);
					}
				}
			}
			case PAGE -> page(mc, slots, title, open, answered);
			case DROPPED -> {
				fell |= ground(mc) > onGround;
				cleared = answered && count(slots) == 0;
				boolean changed = cleared || answered && now >> 32 != clicked >> 32 || settled && !goods(slots).equals(before);
				if (changed || fell && (settled || !open)) {
					dropped++;
					items += taken;
					if (left > 0) left = Math.max(0, left - taken);
					unsure = tries = 0;
					log("dropped page " + pages + ": " + taken + " items, on the ground " + fell + ", menu changed " + changed + ", total " + items + ", left " + left);
					pageDone(mc);
					if (running && step == Step.PAGE) page(mc, slots, title, open, answered);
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

	private static void page(Minecraft mc, List<ItemStack> slots, String title, boolean open, boolean answered) {
		if (!open) {
			if (quiet >= SETTLED) retry(mc, "the server closed the menu", 0);
			return;
		}
		if (!answered) {
			if (since > PAGE_LIMIT) retry(mc, "the collect menu stopped answering", PAUSE);
			return;
		}
		int count = count(slots), drop = dropButton(slots), next = nextButton(slots);
		if (count > 0 && drop >= 0) {
			if (rest > 0) {
				since = 0;
				return;
			}
			taken = count;
			kinds = slots.stream().limit(ITEMS).filter(stack -> !filler(stack)).map(ItemStack::getItem).collect(Collectors.toSet());
			onGround = ground(mc);
			fell = false;
			pages++;
			fresh++;
			click(mc, slots, title, drop, Step.DROPPED);
		} else if (count > 0) {
			if (since > PAGE_LIMIT) retry(mc, "no Drop button in the menu", PAUSE);
		} else if (cleared && next >= 0) {
			cleared = false;
			click(mc, slots, title, next, Step.PAGE);
		} else if (quiet >= EMPTY || since > PAGE_LIMIT) {
			if (fresh > 0) {
				// Dropping can move later items to earlier pages, so only an order that opens empty is empty.
				log("no more pages, opening the order again");
				go(Step.OPEN);
			} else {
				log("order " + order + " is empty");
				orderDone(mc);
			}
		}
	}

	private static void pick(Minecraft mc, List<ItemStack> slots, String title, boolean settled) {
		boolean full = slots.size() >= ITEMS && slots.stream().limit(ITEMS).noneMatch(ItemStack::isEmpty);
		if (!full && !settled) {
			return;
		}
		List<Order> found = new ArrayList<>();
		for (int i = 0; i < Math.min(ITEMS, slots.size()); i++) {
			Order next = order(i, slots.get(i));
			if (next != null) found.add(next);
		}
		if (found.isEmpty() && !full && quiet < EMPTY && since <= LIMIT) {
			return;
		}
		orders = List.copyOf(found);
		checked = Util.getMillis();
		place = place(mc);
		log(orders.size() + " orders after " + (checked - started) + " ms");
		if (checking) {
			if (order <= orders.size() && orders.get(order - 1).have > 0) {
				click(mc, slots, title, orders.get(order - 1).slot, Step.ORDER);
			} else {
				note(mc, slots, title);
				checkDone(mc);
			}
			return;
		}
		boolean all = Config.instance.dropWhich == 1;
		// An emptied order can leave the list, and the next one moves into its place. That one is not yours to drop unless you chose all.
		if (!advance && orders.size() < listed) {
			log("order " + order + " left the list");
			left = -1;
			if (!all) {
				finish(mc);
				return;
			}
			pages = 0;
		}
		if (advance && orders.size() >= listed) order++;
		while (all && order <= orders.size() && orders.get(order - 1).have == 0) {
			log("order " + order + " has nothing delivered, skipping it");
			order++;
		}
		if (order > orders.size()) {
			log("wanted order " + order);
			if (all) finish(mc);
			else stop(mc, "you have no order " + order, Hud.WARN);
			return;
		}
		if (orders.get(order - 1).have == 0) {
			stop(mc, "order " + order + " has nothing delivered", Hud.WARN);
			return;
		}
		listed = orders.size();
		advance = false;
		log("order " + order + " of " + listed);
		click(mc, slots, title, orders.get(order - 1).slot, Step.ORDER);
	}

	private static void checkDone(Minecraft mc) {
		log("END checked in " + (Util.getMillis() - started) + " ms");
		running = false;
		close(mc);
		mc.gui.setScreen(new OrderScreen(fromMenu));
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
		pages = tries = 0;
		left = -1;
		rest = (int) Math.round(Config.instance.dropDelay * 20);
		go(Step.OPEN);
	}

	private static void finish(Minecraft mc) {
		stop(mc, dropped == 0 ? "nothing to drop" : "dropped " + dropped + (dropped == 1 ? " page, " : " pages, ") + items + " items" + (left > 0 && Config.instance.dropWhich == 0 ? ", " + amount(left) + " left" : ""), dropped == 0 ? Hud.WARN : Hud.ON);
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
		note(mc, slots, title);
		log("click slot " + slot + ": " + describe(slots.get(slot)));
		before = goods(slots);
		titleBefore = title;
		sent(seen);
		mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, ContainerInput.PICKUP, mc.player);
		go(next);
	}

	/** Writes what the open menu holds, once per update. */
	private static void note(Minecraft mc, List<ItemStack> slots, String title) {
		if (noted == seen) {
			return;
		}
		noted = seen;
		log(seen < 0 ? "no menu is open" : "menu " + (seen >> 32) + " \"" + mc.gui.screen().getTitle().getString() + "\" (" + title + ") update " + (int) seen + contents(slots));
	}

	private static void stop(Minecraft mc, String text, int type) {
		end(text, type);
		close(mc);
	}

	private static void end(String text, int type) {
		log("END " + text + ", dropped " + dropped + " pages with " + items + " items in " + (Util.getMillis() - started) + " ms");
		running = false;
		Hud.notify("Order Drop: " + text, type);
	}

	private static void close(Minecraft mc) {
		if (mc.player == null || mc.player.containerMenu == mc.player.inventoryMenu) {
			return;
		}
		closed = Util.getMillis();
		reopened = 0;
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

	public static boolean choosing() {
		return Minecraft.getInstance().gui.screen() instanceof OrderScreen;
	}

	/** Closing a page makes some servers open the one before it. Once we are done, those are closed again before they show. */
	public static boolean reopened(Minecraft mc, int id, Component title) {
		if (running || !choosing() && Util.getMillis() - closed > BACK_TIME || reopened >= BACK_LIMIT || !plain(title).contains("order")) {
			return false;
		}
		reopened++;
		closed = Util.getMillis();
		log("the server opened menu " + id + " \"" + title.getString() + "\" by itself, closed it");
		mc.player.connection.send(new ServerboundContainerClosePacket(id));
		return true;
	}

	/** Servers explain in chat or above the hotbar why a menu doesn't open. The second repeats all the time. */
	static void chat(Component message, boolean overlay) {
		String text = message.getString();
		if (running && !(overlay && text.equals(bar))) {
			log((overlay ? "action bar: " : "chat: ") + text);
		}
		if (overlay) bar = text;
	}

	private static String place(Minecraft mc) {
		return mc.player.getUUID() + " " + (mc.getCurrentServer() == null ? "" : mc.getCurrentServer().ip);
	}

	/** Reads an order from its lines, or returns null for the panes that fill the rest of the list. */
	private static Order order(int slot, ItemStack stack) {
		String have = null, wanted = null, price = "", time = "";
		double cost = 0;
		boolean done = false;
		for (String line : lore(stack)) {
			Matcher delivered = DELIVERED.matcher(line), each = PRICE.matcher(line), until = UNTIL.matcher(line);
			if (line.startsWith("click to deliver")) {
				return null;
			} else if (delivered.matches()) {
				have = delivered.group(1);
				wanted = delivered.group(2);
			} else if (each.matches()) {
				price = "$" + each.group(2).toUpperCase(Locale.ROOT);
				cost = number(each.group(2));
			} else if (line.contains("completed")) {
				done = true;
			} else if (until.matches()) {
				time = until.group(1);
			}
		}
		return have == null ? null : new Order(slot, stack.copy(), letters(stack.getHoverName()), brief(have), brief(wanted), number(have), number(wanted), price, cost, time, done || number(have) >= number(wanted));
	}

	/** Shortens a plain number; one the server already shortened stays as it is. */
	private static String brief(String number) {
		return Character.isLetter(number.charAt(number.length() - 1)) ? number.toUpperCase(Locale.ROOT) : amount(number(number));
	}

	/** Items that wait behind the Collect button: it lists a few stacks and then "and 3493 more". -1 when it lists none. */
	private static int waiting(ItemStack button) {
		int count = -1, stack = 0;
		for (String line : lore(button)) {
			Matcher listed = STACK.matcher(line), more = MORE.matcher(line);
			if (listed.matches()) {
				stack = Math.max(stack, (int) number(listed.group(1)));
				count = Math.max(0, count) + (int) number(listed.group(1));
			} else if (more.matches()) {
				count = Math.max(0, count) + stack * (int) number(more.group(1));
			}
		}
		return count;
	}

	private static double number(String text) {
		int unit = "kmbt".indexOf(Character.toLowerCase(text.charAt(text.length() - 1)));
		return Double.parseDouble((unit < 0 ? text : text.substring(0, text.length() - 1)).replace(",", "")) * Math.pow(1000, unit + 1);
	}

	/** Short like the server writes it: 195.1K. */
	static String amount(double count) {
		int unit = 0;
		for (; count >= 1000 && unit < 4; unit++) count /= 1000;
		return String.format(Locale.ROOT, "%.1f", count).replace(".0", "") + " KMBT".substring(unit, unit + 1).strip();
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

	private static int count(List<ItemStack> slots) {
		return slots.stream().limit(ITEMS).filter(stack -> !filler(stack)).mapToInt(ItemStack::getCount).sum();
	}

	/** How many of the page's items lie around you. */
	private static int ground(Minecraft mc) {
		int count = 0;
		for (ItemEntity item : mc.level.getEntitiesOfClass(ItemEntity.class, mc.player.getBoundingBox().inflate(GROUND))) {
			if (kinds.contains(item.getItem().getItem())) count += item.getItem().getCount();
		}
		return count;
	}

	private static List<String> lore(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		return lore == null ? List.of() : lore.lines().stream().map(OrderDrop::plain).toList();
	}

	private static String plain(Component text) {
		return letters(text).toLowerCase(Locale.ROOT);
	}

	/** The text without colors and in letters every font has. */
	private static String letters(Component text) {
		StringBuilder plain = new StringBuilder();
		for (char c : text.getString().replaceAll("\u00a7.", "").toCharArray()) {
			int small = SMALL.indexOf(c);
			plain.append(small < 0 ? c : PLAIN.charAt(small));
		}
		return plain.toString().replaceAll("\\s+", " ").strip();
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
