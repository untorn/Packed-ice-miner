package dev.icebreaker;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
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

/** Order Drop against a made-up /orders that answers late; runs alone with -Dorders=true. */
public final class OrderChecks {
	private record Late(int tick, Runnable task) {
	}

	private static final List<Late> LATE = new ArrayList<>();
	/** Stacks waiting in each of your orders. */
	private static final List<List<ItemStack>> ORDERS = new ArrayList<>();
	private static int tick, lag, opened, drops, wrong;
	private static boolean closes, ignores;

	/** Like a plugin's menu: the server cancels every click and sends the whole menu back once it has answered. */
	private static final class Menu extends ChestMenu {
		private final IntConsumer click;

		Menu(int id, Inventory inventory, SimpleContainer slots, IntConsumer click) {
			super(MenuType.GENERIC_9x6, id, inventory, slots, 6);
			this.click = click;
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

	private static SimpleContainer open(ServerPlayer player, String title, IntConsumer click) {
		SimpleContainer slots = new SimpleContainer(54);
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new Menu(id, inventory, slots, click), Component.literal(title)));
		return slots;
	}

	private static void show(ServerPlayer player) {
		player.containerMenu.sendAllDataToRemote();
	}

	private static void everyone(ServerPlayer player) {
		opened++;
		SimpleContainer slots = open(player, "\u1d0f\u0280\u1d05\u1d07\u0280\u0455 (\u1d18\u1d00\u0262\u1d07 1)", slot -> {
			if (slot == 51) yours(player);
			else wrong++;
		});
		for (int i = 0; i < 45; i++) slots.setItem(i, new ItemStack(Items.DIAMOND, 1 + i));
		slots.setItem(51, named(Items.CHEST, "\u028f\u1d0f\u1d1c\u0280 \u1d0f\u0280\u1d05\u1d07\u0280\u0455"));
		show(player);
	}

	private static void yours(ServerPlayer player) {
		List<List<ItemStack>> shown = List.copyOf(ORDERS);
		SimpleContainer slots = open(player, "\u1d0f\u0280\u1d05\u1d07\u0280\u0455 \u279c \u028f\u1d0f\u1d1c\u0280 \u1d0f\u0280\u1d05\u1d07\u0280\u0455", slot -> {
			if (slot < shown.size()) order(player, shown.get(slot));
			else wrong++;
		});
		for (int i = 0; i < 54; i++) slots.setItem(i, named(Items.STAINED_GLASS_PANE.black(), " "));
		for (int i = 0; i < shown.size(); i++) slots.setItem(i, new ItemStack(i == 0 ? Items.GLASS_PANE : Items.PACKED_ICE));
		slots.setItem(shown.size(), named(Items.STAINED_GLASS_PANE.gray(), "\u0274\u1d07\u1d21 \u1d0f\u0280\u1d05\u1d07\u0280"));
		show(player);
	}

	private static void order(ServerPlayer player, List<ItemStack> stacks) {
		SimpleContainer slots = open(player, "\u1d0f\u0280\u1d05\u1d07\u0280\u0455 \u279c \u1d07\u1d05\u026a\u1d1b", slot -> {
			if (slot == 15 && !stacks.isEmpty()) collect(player, stacks);
			else if (slot != 15) wrong++;
		});
		slots.setItem(13, named(Items.BARRIER, "\u1d04\u1d00\u0274\u1d04\u1d07\u029f \u1d0f\u0280\u1d05\u1d07\u0280"));
		slots.setItem(15, named(Items.CHEST, "\u1d04\u1d0f\u029f\u029f\u1d07\u1d04\u1d1b"));
		show(player);
	}

	private static void collect(ServerPlayer player, List<ItemStack> stacks) {
		SimpleContainer[] menu = new SimpleContainer[1];
		menu[0] = open(player, "\u1d0f\u0280\u1d05\u1d07\u0280\u0455 \u279c \u1d04\u1d0f\u029f\u029f\u1d07\u1d04\u1d1b", slot -> {
			if (slot != 52) {
				if (slot != 53) wrong++;
				return;
			}
			drops++;
			if (ignores) return;
			List<ItemStack> page = stacks.subList(0, Math.min(45, stacks.size()));
			page.forEach(stack -> player.drop(stack.copy(), false, Prediction.SERVER_ONLY));
			page.clear();
			if (stacks.isEmpty()) ORDERS.removeIf(order -> order == stacks);
			if (closes) player.closeContainer();
			else fill(menu[0], stacks);
		});
		fill(menu[0], stacks);
		show(player);
	}

	private static void fill(SimpleContainer slots, List<ItemStack> stacks) {
		for (int i = 0; i < 45; i++) slots.setItem(i, i < stacks.size() ? stacks.get(i).copy() : ItemStack.EMPTY);
		slots.setItem(52, named(Items.DROPPER, "\u1d05\u0280\u1d0f\u1d18"));
		slots.setItem(53, stacks.size() > 45 ? named(Items.ARROW, "\u0274\u1d07x\u1d1b") : ItemStack.EMPTY);
	}

	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
		System.out.println("[OrderChecks] ok: " + message);
	}

	/** Starts a run on orders with this many stacks, the first of panes and the rest of packed ice. */
	private static void start(ClientGameTestContext context, TestServerContext world, int which, int order, boolean untilEmpty, int pages, int answerTicks, int... stacks) {
		world.runOnServer(server -> {
			ORDERS.clear();
			for (int count : stacks) {
				List<ItemStack> list = new ArrayList<>();
				for (int i = 0; i < count; i++) list.add(new ItemStack(ORDERS.isEmpty() ? Items.GLASS_PANE : Items.PACKED_ICE, 64));
				ORDERS.add(list);
			}
			LATE.clear();
			lag = answerTicks;
			opened = drops = wrong = 0;
			server.getAllLevels().forEach(level -> level.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, entity -> true).forEach(net.minecraft.world.entity.Entity::discard));
			server.getPlayerList().getPlayers().forEach(player -> player.getInventory().clearContent());
		});
		context.waitTicks(5);
		context.runOnClient(mc -> {
			Config c = Config.instance;
			c.dropWhich = which;
			c.dropOrder = order;
			c.dropUntilEmpty = untilEmpty;
			c.dropPages = pages;
			c.dropDelay = 0.25;
			OrderDrop.toggle(mc);
		});
	}

	private static String end(ClientGameTestContext context) {
		int ticks = context.waitFor(mc -> !OrderDrop.running(), 2400);
		String text = context.computeOnClient(mc -> Hud.latest().text());
		System.out.println("[OrderChecks] " + ticks + " ticks, " + drops + " drops, opened " + opened + ", left " + ORDERS.stream().map(List::size).toList() + ": " + text);
		context.waitTicks(3);
		context.runOnClient(mc -> check(mc.gui.screen() == null && mc.player.containerMenu == mc.player.inventoryMenu, "the menu is closed afterwards"));
		check(wrong == 0, "no wrong button was clicked");
		return text;
	}

	public static void run(ClientGameTestContext context) {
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
			start(context, server, 0, 2, false, 2, 14, 10, 180, 50);
			context.waitFor(mc -> drops == 1, 600);
			context.takeScreenshot("orders-run");
			String text = end(context);
			check(drops == 2 && ORDERS.get(1).size() == 90 && ORDERS.get(0).size() == 10 && ORDERS.get(2).size() == 50, "a slow server gets exactly two drops from the second order");
			check(text.equals("Order Drop: dropped 2 pages, 5760 items"), "it counts what was dropped");

			// Each drop closes the menu, emptied orders leave the list and the second one has nothing to collect.
			closes = true;
			start(context, server, 1, 5, true, 1, 2, 50, 0, 100, 3);
			text = end(context);
			check(ORDERS.size() == 1 && ORDERS.get(0).isEmpty() && drops == 6, "all orders are emptied and the empty one is skipped");
			check(text.equals("Order Drop: dropped 6 pages, 9792 items"), "it counts over all orders");

			start(context, server, 0, 1, true, 1, 2, 50, 60);
			text = end(context);
			closes = false;
			check(ORDERS.size() == 1 && ORDERS.get(0).size() == 60 && drops == 2, "an emptied order that leaves the list doesn't take the next one with it");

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
					for (String part : List.of("START mod ", "command /orders", "click slot 51", "the server answered after ", "dropped page 2: 2880 items", "PROBLEM", "END "))
						check(log.contains(part), "the log has \"" + part + "\"");
					var page = ClickGui.class.getDeclaredField("page");
					page.setAccessible(true);
					var module = ClickGui.class.getDeclaredField("DROPS");
					module.setAccessible(true);
					page.setInt(null, module.getInt(null));
				} catch (java.io.IOException | ReflectiveOperationException e) {
					throw new AssertionError(e);
				}
				Config.instance.dropWhich = 0;
				mc.gui.setScreen(new ClickGui());
			});
			context.getInput().resizeWindow(1280, 720);
			context.waitTicks(40);
			context.takeScreenshot("orders-menu");
			context.runOnClient(mc -> mc.gui.setScreen(null));
		}
	}
}
