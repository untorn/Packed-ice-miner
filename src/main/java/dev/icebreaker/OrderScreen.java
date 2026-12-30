package dev.icebreaker;

import static dev.icebreaker.IceUi.ios;
import static dev.icebreaker.MenuDraw.*;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;

/** Your orders laid out like the server's page, in the look of the menu. A click chooses the one Order Drop takes. */
final class OrderScreen extends ClickGui {
	private static final int WIDTH = 528, HEIGHT = 375, STATS = WIDTH + 6, STATS_WIDTH = 240;
	private static final int SLOTS = 45, ROW = 9, PITCH = 54, CELL = 50, LEFT = 23, TOP = 58;
	private static final int GREEN = 0xff6de4a8;
	private final List<OrderDrop.Order> orders = OrderDrop.orders();
	private final boolean back;
	/** The order whose numbers are shown: the one under the mouse, or the chosen one. */
	private int shown;

	/** With back, closing it opens the settings again. */
	OrderScreen(boolean back) {
		this.back = back;
		shown = Math.clamp(config.dropOrder, 1, Math.max(1, orders.size())) - 1;
	}

	@Override
	protected void init() {
		super.init();
		// The settings page stays open behind this window: no typing into it, and no click next to the orders may close it.
		editor = null;
		paneX = Float.NEGATIVE_INFINITY;
	}

	@Override
	float wide() {
		return orders.isEmpty() ? WIDTH : STATS + STATS_WIDTH;
	}

	@Override
	float tall() {
		return HEIGHT;
	}

	@Override
	void closed() {
		if (back) minecraft.gui.setScreen(new ClickGui());
		else super.closed();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape() || PackedIceMiner.GUI_KEY.matches(event)) onClose();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		return true;
	}

	@Override
	void drawMenu(GuiGraphicsExtractor g, long now) {
		colors();
		panel(g, 0, 0, WIDTH, HEIGHT, background, 0x22ffffff);
		if (!orders.isEmpty()) panel(g, STATS, 0, STATS_WIDTH, HEIGHT, background, 0x22ffffff);
		if (Holiday.active()) {
			Holiday.border(g, 0, WIDTH, HEIGHT, alpha);
			if (!orders.isEmpty()) Holiday.border(g, STATS, STATS_WIDTH, HEIGHT, alpha);
			Holiday.ledge(g, wide(), alpha);
		}
		BOLD.draw(g, "Your Orders", LEFT, 20, 20, fade(-1));
		String count = orders.size() + (orders.size() == 1 ? " order" : " orders");
		text(g, count, WIDTH - LEFT - 4 - MEDIUM.width(count, 12.5F), 25, 12.5F, muted);
		for (int i = 0; i < SLOTS; i++) rect(g, x(i), y(i), CELL, CELL, corner(), 0x12ffffff);
		int over = -1;
		for (int i = 0; i < orders.size(); i++) {
			if (over(x(orders.get(i).slot()), y(orders.get(i).slot()), CELL, CELL)) over = i;
		}
		if (over >= 0) shown = over;
		else if (config.dropOrder <= orders.size()) shown = config.dropOrder - 1;
		for (int i = 0; i < orders.size(); i++) drawOrder(g, i, over == i);
		text(g, orders.isEmpty() ? "You have no orders" : "Click an order to select it", LEFT, HEIGHT - 31, 12.5F, muted);
		if (!orders.isEmpty()) drawStats(g, orders.get(shown));
	}

	private static int x(int slot) {
		return LEFT + slot % ROW * PITCH;
	}

	private static int y(int slot) {
		return TOP + slot / ROW * PITCH;
	}

	private static int corner() {
		return ios() ? 13 : 8;
	}

	private void drawOrder(GuiGraphicsExtractor g, int index, boolean over) {
		OrderDrop.Order order = orders.get(index);
		int x = x(order.slot()), y = y(order.slot());
		boolean chosen = config.dropOrder == index + 1;
		rect(g, x, y, CELL, CELL, corner(), Math.round(18 + 22 * ease("order:" + index, over || chosen ? 1 : 0, 16)) << 24 | 0xffffff);
		if (chosen) shape(g, x, y, CELL, CELL, corner(), true, fade(accent));
		item(g, order, x + 10, y + 4, 30);
		String amount = order.done() ? order.requested() : order.delivered() + "/" + order.requested();
		float size = Math.min(10, (CELL - 8) / MEDIUM.width(amount, 1));
		text(g, amount, x + (CELL - MEDIUM.width(amount, size)) / 2, y + 41 - size / 2, size, order.done() ? GREEN : -1);
		click(x, y, CELL, CELL, () -> choose(index));
	}

	private void choose(int index) {
		config.dropOrder = index + 1;
		config.dropWhich = 0;
		sound("bind_success", 1);
		Hud.notify("Order Drop: order " + (index + 1) + ", " + orders.get(index).name(), Hud.ON);
		onClose();
	}

	private void drawStats(GuiGraphicsExtractor g, OrderDrop.Order order) {
		int x = STATS + 18, width = STATS_WIDTH - 36, left = OrderDrop.left(shown);
		rect(g, x, 26, CELL, CELL, corner(), 0x1cffffff);
		item(g, order, x + 9, 35, 32);
		marquee(g, order.name(), x + CELL + 12, 32, width - CELL - 12, 15, -1);
		text(g, "Order " + (shown + 1), x + CELL + 12, 54, 12, muted);
		float part = (float) Math.clamp(order.have() / Math.max(1, order.wanted()), 0, 1);
		rect(g, x, 90, width, 4, 2, 0x25ffffff);
		rect(g, x, 90, width * part, 4, 2, order.done() ? GREEN : accent);
		int y = row(g, "Status", order.done() ? "Completed" : Math.round(100 * part) + "%", 108, order.done() ? GREEN : -1);
		y = row(g, "Requested", order.requested(), y, -1);
		y = row(g, "Delivered", order.delivered(), y, -1);
		if (left >= 0) y = row(g, "Left to collect", OrderDrop.amount(left), y, -1);
		y = row(g, "Price each", order.price(), y, -1);
		y = row(g, "Total price", order.price().isEmpty() ? "" : "$" + OrderDrop.amount(order.each() * order.wanted()), y, -1);
		row(g, order.done() ? "Deletes in" : "Ends in", order.time(), y, -1);
		boolean chosen = config.dropOrder == shown + 1;
		text(g, chosen ? "Selected" : "Click to select", x, HEIGHT - 31, 12.5F, chosen ? accent : muted);
	}

	/** Draws a line of the stats unless the server didn't say, and returns where the next one goes. */
	private int row(GuiGraphicsExtractor g, String label, String value, int y, int color) {
		if (value.isEmpty()) return y;
		int x = STATS + 18, width = STATS_WIDTH - 36;
		text(g, label, x, y, 12.5F, muted);
		text(g, value, x + width - MEDIUM.width(value, 12.5F), y, 12.5F, color);
		rect(g, x, y + 21, width, 1, 0, 0x14ffffff);
		return y + 29;
	}

	private static void item(GuiGraphicsExtractor g, OrderDrop.Order order, float x, float y, float size) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 16);
		g.item(order.item(), 0, 0);
		g.pose().popMatrix();
	}
}
