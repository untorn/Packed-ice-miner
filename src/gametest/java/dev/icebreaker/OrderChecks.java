package dev.icebreaker;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** Order Drop against a made-up /orders that answers late; runs alone with -Dorders=true. */
public final class OrderChecks {
	private record Late(int tick, Runnable task) {
	}

	private static final List<Late> LATE = new ArrayList<>();
	/** Stacks waiting in each of your orders. */
	private static final List<List<ItemStack>> ORDERS = new ArrayList<>();
	/** The kind and first number of stacks of each order, also after others left the list. */
	private static final Map<List<ItemStack>, Integer> NUMBERS = new IdentityHashMap<>();
	private static final Item[] KINDS = {Items.GLASS_PANE, Items.PACKED_ICE, Items.BONE_BLOCK, Items.DIAMOND, Items.OAK_LOG, Items.TNT, Items.ENDER_PEARL};
	/** How many stacks each order had at first. */
	private static int[] wanted;
	private static int tick, lag, opened, drops, wrong;
	private static double delay;
	/** What the server does after a drop: closes the menu, nothing, moves later items up a page, fills the page again, or keeps the empty order in the list. */
	private static boolean closes, ignores, shifts, refills, stays;

	/** Like a plugin's menu: the server cancels every click and sends the whole menu back once it has answered. */
	private static final class Menu extends ChestMenu {
		private final IntConsumer click;
		/** The page before this one, which the server opens when this one is closed. */
		private final Runnable back;

		Menu(int id, Inventory inventory, SimpleContainer slots, IntConsumer click, Runnable back) {
			super(MenuType.GENERIC_9x6, id, inventory, slots, 6);
			this.click = click;
			this.back = back;
		}

		@Override
		public void removed(Player player) {
			super.removed(player);
			if (back == null) return;
			late(() -> {
				if (player.containerMenu != player.inventoryMenu) return;
				((ServerPlayer) player).connection.send(new ClientboundContainerClosePacket(containerId));
				back.run();
			});
		}

		@Override
		public void clicked(int slot, int button, ContainerInput type, Player player) {
			late(() -> {
				if (player.containerMenu == this) click.accept(slot);
				if (player.containerMenu == this) sendAllDataToRemote();
			});
		}

		@Override
		public void broadcastChanges() {
		}

		@Override
		public void broadcastFullState() {
		}
	}

	private static void late(Runnable task) {
		LATE.add(new Late(tick + lag, task));
	}

	private static ItemStack named(Item item, String name) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return stack;
	}

	private static ItemStack lore(ItemStack stack, String... lines) {
		stack.set(DataComponents.LORE, new ItemLore(Stream.of(lines).<Component>map(Component::literal).toList()));
		return stack;
	}

	private static SimpleContainer open(ServerPlayer player, String title, Runnable back, IntConsumer click) {
		SimpleContainer slots = new SimpleContainer(54);
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new Menu(id, inventory, slots, click, back), Component.literal(title)));
		return slots;
	}

	private static void show(ServerPlayer player) {
		player.containerMenu.sendAllDataToRemote();
	}

	private static void everyone(ServerPlayer player) {
		opened++;
		SimpleContainer slots = open(player, "\u1d0f\u0280\u1d05\u1d07\u0280\u0455 (\u1d18\u1d00\u0262\u1d07 1)", null, slot -> {
			if (slot == 51) yours(player);
			else wrong++;
		});
		for (int i = 0; i < 45; i++) slots.setItem(i, new ItemStack(Items.DIAMOND, 1 + i));
		slots.setItem(51, named(Items.CHEST, "\u028f\u1d0f\u1d1c\u0280 \u1d0f\u0280\u1d05\u1d07\u0280\u0455"));
		show(player);
	}

	private static void yours(ServerPlayer player) {
		List<List<ItemStack>> shown = List.copyOf(ORDERS);
		SimpleContainer slots = open(player, "\u1d0f\u0280\u1d05\u1d07\u0280\u0455 \u279c \u028f\u1d0f\u1d1c\u0280 \u1d0f\u0280\u1d05\u1d07\u0280\u0455", () -> everyone(player), slot -> {
			if (slot < shown.size()) order(player, shown.get(slot));
			else wrong++;
		});
		for (int i = 0; i < 45; i++) slots.setItem(i, i < 18 ? named(Items.STAINED_GLASS_PANE.gray(), "\u0274\u1d07\u1d21 \u1d0f\u0280\u1d05\u1d07\u0280") : lore(named(Items.STAINED_GLASS_PANE.red(), "Max Orders"), "Buy more order slots"));
		for (int i = 0; i < shown.size(); i++) {
			int number = NUMBERS.get(shown.get(i)), count = wanted[number] * 64;
			slots.setItem(i, count == 0 ? lore(new ItemStack(KINDS[number]), "12K requested", "", "$ 1.5K each", "0/12K Delivered", "", "6d 3h Until Order expires")
				: lore(new ItemStack(KINDS[number]), count + " requested", "", "$ 531 each", count + "/" + count + " Delivered", "", "Order Completed", "89d 22h Until Order deletes"));
		}
		slots.setItem(51, named(Items.CHEST, "\u028f\u1d0f\u1d1c\u0280 \u1d0f\u0280\u1d05\u1d07\u0280\u0455"));
		slots.setItem(53, named(Items.ARROW, "\u0274\u1d07x\u1d1b"));
		show(player);
	}

	private static void order(ServerPlayer player, List<ItemStack> stacks) {
		SimpleContainer slots = open(player, "\u1d0f\u0280\u1d05\u1d07\u0280\u0455 \u279c \u1d07\u1d05\u026a\u1d1b", () -> yours(player), slot -> {
			if (slot == 15) collect(player, stacks, 0);
			else wrong++;
		});
		stacks.removeIf(ItemStack::isEmpty);
		List<String> lines = new ArrayList<>(List.of("Click to collect items"));
		stacks.stream().limit(6).forEach(stack -> lines.add("Item x" + stack.getCount()));
		if (stacks.size() > 6) lines.add("and " + (stacks.size() - 6) + " more...");
		slots.setItem(13, named(Items.BARRIER, "\u1d04\u1d00\u0274\u1d04\u1d07\u029f \u1d0f\u0280\u1d05\u1d07\u0280"));
		slots.setItem(15, lore(named(Items.CHEST, "\u1d04\u1d0f\u029f\u029f\u1d07\u1d04\u1d1b"), lines.toArray(String[]::new)));
		show(player);
	}

	private static void collect(ServerPlayer player, List<ItemStack> stacks, int page) {
		SimpleContainer[] menu = new SimpleContainer[1];
		menu[0] = open(player, "\u1d0f\u0280\u1d05\u1d07\u0280\u0455 \u279c \u1d04\u1d0f\u029f\u029f\u1d07\u1d04\u1d1b", null, slot -> {
			if (slot == 53) {
				collect(player, stacks, page + 1);
				return;
			}
			if (slot != 52) {
				wrong++;
				return;
			}
			drops++;
			if (ignores) return;
			for (int i = page * 45; i < Math.min(stacks.size(), page * 45 + 45); i++) player.drop(stacks.set(i, ItemStack.EMPTY), false, Prediction.SERVER_ONLY);
			if (stacks.stream().allMatch(ItemStack::isEmpty) && !stays) ORDERS.removeIf(order -> order == stacks);
			if (closes) {
				player.closeContainer();
				return;
			}
			if (refills) stacks.removeIf(ItemStack::isEmpty);
			fill(menu[0], stacks, page);
			if (shifts) stacks.removeIf(ItemStack::isEmpty);
		});
		fill(menu[0], stacks, page);
		show(player);
	}

	private static void fill(SimpleContainer slots, List<ItemStack> stacks, int page) {
		for (int i = 0; i < 45; i++) slots.setItem(i, page * 45 + i < stacks.size() ? stacks.get(page * 45 + i).copy() : ItemStack.EMPTY);
		slots.setItem(52, named(Items.DROPPER, "\u1d05\u0280\u1d0f\u1d18"));
		slots.setItem(53, named(Items.ARROW, "\u0274\u1d07x\u1d1b"));
	}

	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
		System.out.println("[OrderChecks] ok: " + message);
	}

	/** Puts this many stacks into orders. */
	private static void orders(ClientGameTestContext context, TestServerContext world, int answerTicks, int... stacks) {
		world.runOnServer(server -> {
			ORDERS.clear();
			NUMBERS.clear();
			wanted = stacks;
			for (int count : stacks) {
				List<ItemStack> list = new ArrayList<>();
				for (int i = 0; i < count; i++) list.add(new ItemStack(KINDS[ORDERS.size()], KINDS[ORDERS.size()].getDefaultMaxStackSize()));
				NUMBERS.put(list, ORDERS.size());
				ORDERS.add(list);
			}
			LATE.clear();
			lag = answerTicks;
			opened = drops = wrong = 0;
			server.getAllLevels().forEach(level -> level.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, entity -> true).forEach(net.minecraft.world.entity.Entity::discard));
			server.getPlayerList().getPlayers().forEach(player -> player.getInventory().clearContent());
		});
		context.waitTicks(5);
	}

	private static void start(ClientGameTestContext context, TestServerContext world, int which, int order, boolean untilEmpty, int pages, int answerTicks, int... stacks) {
		orders(context, world, answerTicks, stacks);
		context.runOnClient(mc -> {
			Config c = Config.instance;
			c.dropWhich = which;
			c.dropOrder = order;
			c.dropUntilEmpty = untilEmpty;
			c.dropPages = pages;
			c.dropDelay = delay;
			OrderDrop.toggle(mc);
		});
	}

	private static Field field(String name) throws ReflectiveOperationException {
		Field field = ClickGui.class.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}

	/** Moves the mouse onto a slot of the order window. */
	private static void point(ClientGameTestContext context, int column, int row) throws ReflectiveOperationException {
		double[] at = context.computeOnClient(mc -> {
			float unit = field("unit").getFloat(mc.gui.screen());
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(field("ox").getFloat(mc.gui.screen()) + (50 + 58 * column) * unit) * scale, (field("oy").getFloat(mc.gui.screen()) + (85 + 58 * row) * unit) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
	}

	private static void picker(ClientGameTestContext context, TestServerContext world) {
		int ticks = context.waitFor(mc -> !OrderDrop.running(), 600);
		System.out.println("[OrderChecks] order window after " + ticks + " ticks");
		context.runOnClient(mc -> check(mc.gui.screen() instanceof OrderScreen && mc.player.containerMenu == mc.player.inventoryMenu, "the server's menu is closed and the order window open"));
		context.waitTicks(40);
		context.runOnClient(mc -> check(mc.gui.screen() instanceof OrderScreen, "the pages the server opens again don't cover it"));
		world.runOnServer(server -> server.getPlayerList().getPlayers().forEach(player -> check(player.containerMenu == player.inventoryMenu, "and none of them stays open")));
	}

	private static List<Long> left() {
		return ORDERS.stream().map(list -> list.stream().filter(stack -> !stack.isEmpty()).count()).toList();
	}

	private static String end(ClientGameTestContext context) {
		int ticks = context.waitFor(mc -> !OrderDrop.running(), 2400);
		String text = context.computeOnClient(mc -> Hud.latest().text());
		System.out.println("[OrderChecks] " + ticks + " ticks, " + drops + " drops, opened " + opened + ", left " + left() + ": " + text);
		context.waitTicks(3);
		context.runOnClient(mc -> check(mc.gui.screen() == null && mc.player.containerMenu == mc.player.inventoryMenu, "the menu is closed afterwards"));
		check(wrong == 0, "no wrong button was clicked");
		return text;
	}

	public static void run(ClientGameTestContext context) {
		try {
			checks(context);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void checks(ClientGameTestContext context) throws ReflectiveOperationException {
		Config.instance = new Config();
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(Commands.literal("orders").executes(command -> {
			ServerPlayer player = command.getSource().getPlayerOrException();
			late(() -> everyone(player));
			return 1;
		})));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			tick++;
			List<Late> due = LATE.stream().filter(late -> late.tick <= tick).toList();
			LATE.removeAll(due);
			due.forEach(late -> late.task.run());
		});
		context.runOnClient(mc -> {
			mc.options.renderDistance().set(3);
			mc.options.simulationDistance().set(5);
			mc.options.framerateLimit().set(40);
		});
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("fill -6 100 -6 6 100 6 stone");
			server.runCommand("fill -6 101 -6 6 105 6 air");
			server.runCommand("gamemode survival @a");
			server.runCommand("tp @a 0.5 101 0.5 180 0");
			world.getConnection().waitForChunksRender(false, 1200);

			// 700 ms is slower than the pauses a fixed wait would use, and every page looks the same.
			delay = 0.25;
			start(context, server, 0, 2, false, 2, 14, 10, 180, 50);
			context.waitFor(mc -> drops == 1, 600);
			context.takeScreenshot("orders-run");
			String text = end(context);
			check(drops == 2 && left().equals(List.of(10L, 90L, 50L)), "a slow server gets exactly two drops from the second order");
			check(text.equals("Order Drop: dropped 2 pages, 5760 items, 5.8K left"), "it counts what was dropped and what is left");

			delay = 0;
			long now = System.nanoTime();
			start(context, server, 0, 1, false, 20, 1, 1000);
			text = end(context);
			System.out.println("[OrderChecks] 20 pages in " + (System.nanoTime() - now) / 1000000 + " ms");
			check(drops == 20 && text.equals("Order Drop: dropped 20 pages, 57600 items, 6.4K left"), "twenty pages in a row lose none");

			// Dropped pages make the later ones move up, so flipping skips every second page.
			shifts = true;
			start(context, server, 0, 1, true, 1, 1, 500, 50);
			text = end(context);
			shifts = false;
			check(left().equals(List.of(50L)) && text.equals("Order Drop: dropped 12 pages, 32000 items"), "until empty also gets the pages that moved up");

			stays = true;
			start(context, server, 0, 1, true, 1, 1, 100, 50);
			text = end(context);
			check(left().equals(List.of(0L, 50L)) && drops == 3 && text.equals("Order Drop: dropped 3 pages, 6400 items"), "an emptied order that stays in the list ends the run");
			stays = false;

			refills = true;
			start(context, server, 0, 1, true, 1, 1, 100, 50);
			text = end(context);
			refills = false;
			check(left().equals(List.of(50L)) && drops == 3, "a page that fills up again is dropped again");

			// Each drop closes the menu, emptied orders leave the list and the second one has nothing delivered.
			closes = true;
			start(context, server, 1, 5, true, 1, 2, 50, 0, 100, 3);
			text = end(context);
			check(left().equals(List.of(0L)) && drops == 6, "all orders are emptied and the empty one is skipped");
			check(text.equals("Order Drop: dropped 6 pages, 9792 items"), "it counts over all orders");

			start(context, server, 0, 1, true, 1, 2, 50, 60);
			text = end(context);
			closes = false;
			check(left().equals(List.of(60L)) && drops == 2, "an emptied order that leaves the list doesn't take the next one with it");

			start(context, server, 0, 1, true, 1, 2, 0, 60);
			check(end(context).equals("Order Drop: order 1 has nothing delivered") && drops == 0, "an order without deliveries is not opened");

			orders(context, server, 1, 0, 180, 3499, 5, 12, 45, 200);
			context.getInput().resizeWindow(1280, 720);
			context.runOnClient(mc -> {
				Config.instance.dropWhich = 1;
				Config.instance.dropOrder = 3;
				Config.instance.menuTheme = 10;
				field("page").setInt(null, field("DROPS").getInt(null));
				mc.gui.setScreen(new ClickGui());
			});
			context.waitTicks(20);
			context.runOnClient(OrderDrop::select);
			picker(context, server);
			check(drops == 0 && wrong == 0, "selecting drops nothing");
			context.runOnClient(mc -> {
				OrderDrop.Order first = OrderDrop.orders().get(0), third = OrderDrop.orders().get(2);
				check(first.name().equals("Glass Pane") && first.delivered().equals("0") && first.requested().equals("12K") && first.wanted() == 12000 && first.price().equals("$1.5K") && first.each() == 1500 && first.state().equals("Ends in 6d 3h"), "an open order is read");
				check(third.name().equals("Bone Block") && third.have() == 223936 && third.state().equals("Completed"), "a finished order is read");
				check(OrderDrop.left(2) == 223936 && OrderDrop.left(1) == -1, "the chosen order knows what is left");
			});
			point(context, 8, 4);
			context.waitTicks(40);
			context.takeScreenshot("orders-select");
			point(context, 0, 0);
			context.waitTicks(20);
			context.takeScreenshot("orders-hover");
			point(context, 1, 0);
			context.waitTicks(2);
			context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(30);
			context.runOnClient(mc -> check(mc.gui.screen().getClass() == ClickGui.class && Config.instance.dropOrder == 2 && Config.instance.dropWhich == 0, "a click selects the order and goes back to its settings"));
			context.takeScreenshot("orders-back");
			context.runOnClient(mc -> mc.gui.setScreen(null));
			context.waitTicks(70);
			context.takeScreenshot("orders-hud");
			context.runOnClient(OrderDrop::select);
			picker(context, server);
			context.waitTicks(20);
			context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
			context.waitTicks(20);
			context.runOnClient(mc -> check(mc.gui.screen() == null && Config.instance.dropOrder == 2, "Esc goes back to the game and keeps the order"));
			orders(context, server, 1);
			context.runOnClient(OrderDrop::select);
			picker(context, server);
			context.waitTicks(20);
			context.takeScreenshot("orders-none");
			context.runOnClient(mc -> mc.gui.setScreen(null));

			ignores = true;
			start(context, server, 0, 1, true, 1, 2, 50);
			text = end(context);
			ignores = false;
			check(drops == 3 && text.equals("Order Drop: the server drops nothing"), "it gives up after three drops without an effect");

			start(context, server, 0, 7, false, 1, 2, 50, 50);
			check(end(context).equals("Order Drop: you have no order 7") && drops == 0, "a missing order is not guessed");

			start(context, server, 0, 1, true, 1, 4, 500);
			context.waitFor(mc -> drops == 2, 600);
			context.runOnClient(mc -> mc.gui.screen().onClose());
			check(end(context).equals("Order Drop: you closed the menu"), "closing the menu stops it");
			int before = opened;
			context.waitTicks(60);
			context.runOnClient(mc -> check(opened == before && mc.gui.screen() == null, "it stays closed"));

			start(context, server, 0, 1, true, 1, 4, 500);
			context.waitFor(mc -> drops == 2, 600);
			server.runCommand("damage @p 1");
			check(end(context).equals("Order Drop: you took damage"), "damage stops it");

			context.runOnClient(mc -> {
				try {
					String log = Files.readString(FabricLoader.getInstance().getGameDir().resolve("logs/order-drop.log"));
					for (String part : List.of("START mod ", "command /orders", "click slot 51", "the server answered after ", "dropped page 2: 2880 items", "PROBLEM", "END ", "CHECK "))
						check(log.contains(part), "the log has \"" + part + "\"");
				} catch (java.io.IOException e) {
					throw new AssertionError(e);
				}
			});
		}
	}
}
