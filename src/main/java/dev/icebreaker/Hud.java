package dev.icebreaker;

import static dev.icebreaker.IceUi.*;
import static dev.icebreaker.MenuDraw.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

final class Hud {
	static final int ON = 1;
	static final int OFF = 0;
	static final int WARN = 2;
	private static final int SHOW_MS = 2600;
	private static final int MAX_NOTIFICATIONS = 4;
	private static final int WIDTH = 248;
	private static final int ORDER_ROWS = 5;
	private static long transitionStart;
	private static float from, visibility;
	private static boolean visible;
	private static int count;
	private static long changed;

	private static final List<Notification> NOTIFICATIONS = new ArrayList<>();

	record Notification(String text, int type, long start) {
	}

	private Hud() {
	}

	static void notify(String text, int type) {
		if (!Config.instance.notifications) {
			return;
		}
		if (NOTIFICATIONS.size() == MAX_NOTIFICATIONS) {
			NOTIFICATIONS.removeFirst();
		}
		NOTIFICATIONS.add(new Notification(text, type, Util.getMillis()));
	}

	static Notification latest() {
		return NOTIFICATIONS.isEmpty() ? null : NOTIFICATIONS.getLast();
	}

	private static float scale() {
		return (float) Config.instance.hudScale / Minecraft.getInstance().getWindow().getGuiScale();
	}

	enum Part {
		MAIN, SURVEY, WALK, STATS, TOOL, DIAGNOSTICS, HISTORY, ORDERS;

		int rows(Config c) {
			return switch (this) {
				case MAIN, ORDERS -> 0;
				case SURVEY -> c.hudSchematic ? 2 : 0;
				case WALK -> c.hudWalk && c.autoWalk ? 1 : 0;
				case STATS -> (c.hudRate ? 1 : 0) + (c.hudEta ? 1 : 0);
				case TOOL -> c.hudDurability ? 1 : 0;
				case DIAGNOSTICS -> c.hudDiagnostics ? 3 : 0;
				case HISTORY -> c.hudHistory ? Math.clamp(IceMiner.history().size(), 1, 3) : 0;
			};
		}
	}

	/** Added to places that are kept from the middle of the screen. */
	static final int CENTER = 20000;

	/** A place as it is saved: the distance to the nearest side or to the middle, so that a new window size keeps it. Never -1, which means automatic. */
	static int pin(int at, int size, int room) {
		int after = room - at - size, middle = at + size / 2 - room / 2;
		if (Math.abs(middle) < Math.min(at, after)) return CENTER + middle;
		return at <= after ? at : -2 - after;
	}

	private static int place(int pin, int size, int room) {
		return pin > CENTER / 2 ? room / 2 + pin - CENTER - size / 2 : pin >= 0 ? pin : room - size + 2 + pin;
	}

	static final class Box {
		final Part part;
		/** The saved place, -1 for automatic. */
		final int pinX, pinY;
		int x, y;
		double size;

		Box(Part part, int pinX, int pinY, double size) {
			this.part = part;
			this.pinX = pinX;
			this.pinY = pinY;
			this.size = size;
		}

		void store(int x, int y) {
			Config c = Config.instance;
			switch (part) {
				case MAIN -> { c.hudX = x; c.hudY = y; c.hudSize = size; }
				case SURVEY -> { c.hudSurveyX = x; c.hudSurveyY = y; c.hudSurveySize = size; }
				case WALK -> { c.hudWalkX = x; c.hudWalkY = y; c.hudWalkSize = size; }
				case STATS -> { c.hudStatsX = x; c.hudStatsY = y; c.hudStatsSize = size; }
				case TOOL -> { c.hudToolX = x; c.hudToolY = y; c.hudToolSize = size; }
				case DIAGNOSTICS -> { c.hudDiagX = x; c.hudDiagY = y; c.hudDiagSize = size; }
				case HISTORY -> { c.hudHistoryX = x; c.hudHistoryY = y; c.hudHistorySize = size; }
				case ORDERS -> { c.dropHudX = x; c.dropHudY = y; c.dropHudSize = size; }
			}
		}

		void reset() {
			size = 1;
			store(-1, -1);
		}

		boolean changed() {
			return size != 1 || pinX != -1 || pinY != -1;
		}

		/** Puts it at its saved place, or at the given one if there is none. */
		Box place(int autoX, int autoY, int w, int h) {
			x = Math.clamp(pinX == -1 ? autoX : Hud.place(pinX, width(), w), 0, Math.max(0, w - width()));
			y = Math.clamp(pinY == -1 ? autoY : Hud.place(pinY, height(), h), 0, Math.max(0, h - height()));
			return this;
		}

		int at(int axis) {
			return axis == 0 ? x : y;
		}

		int length(int axis) {
			return axis == 0 ? width() : height();
		}

		float scale() {
			return (float) size * Hud.scale();
		}

		int width() {
			return (int) Math.ceil(WIDTH * scale());
		}

		int height() {
			return (int) Math.ceil(detailHeight(part) * scale());
		}

		boolean contains(double mx, double my) {
			return mx >= x && mx < x + width() && my >= y && my < y + height();
		}
	}

	private static int detailHeight(Part part) {
		Config c = Config.instance;
		if (part == Part.ORDERS) {
			int orders = OrderDrop.orders().size();
			return orders == 0 ? 70 : 44 + 44 * Math.min(orders, ORDER_ROWS) + (orders > ORDER_ROWS ? 22 : 0);
		}
		if (c.hudSplit) return part == Part.MAIN ? 48 : 14 + part.rows(c) * 21;
		int rows = Part.SURVEY.rows(c) + Part.WALK.rows(c) + Part.STATS.rows(c) + Part.TOOL.rows(c) + Part.DIAGNOSTICS.rows(c);
		int history = Part.HISTORY.rows(c);
		return 48 + 21 * (rows + history) + (rows > 0 ? 9 : 0) + (history > 0 ? 9 : 0);
	}

	private static List<Box> positions() {
		Config c = Config.instance;
		return List.of(new Box(Part.MAIN, c.hudX, c.hudY, c.hudSize), new Box(Part.SURVEY, c.hudSurveyX, c.hudSurveyY, c.hudSurveySize),
			new Box(Part.WALK, c.hudWalkX, c.hudWalkY, c.hudWalkSize), new Box(Part.STATS, c.hudStatsX, c.hudStatsY, c.hudStatsSize),
			new Box(Part.TOOL, c.hudToolX, c.hudToolY, c.hudToolSize), new Box(Part.DIAGNOSTICS, c.hudDiagX, c.hudDiagY, c.hudDiagSize),
			new Box(Part.HISTORY, c.hudHistoryX, c.hudHistoryY, c.hudHistorySize), new Box(Part.ORDERS, c.dropHudX, c.dropHudY, c.dropHudSize));
	}

	static void resetLayout() {
		positions().forEach(Box::reset);
	}

	/** Where a panel goes on its own. */
	static Box home(Part part, int w, int h) {
		List<Box> boxes = positions().stream().map(box -> box.part == part ? new Box(part, -1, -1, box.size) : box).toList();
		for (Box box : layout(boxes, w, h)) if (box.part == part) return box;
		return null;
	}

	/** The panels that are on the screen now. */
	static List<Box> shown(int w, int h) {
		boolean all = Minecraft.getInstance().gui.screen() instanceof HudEditor;
		return layout(w, h).stream().filter(box -> all || box.part == Part.ORDERS || visibility > 0).toList();
	}

	static List<Box> layout(int w, int h) {
		return layout(positions(), w, h);
	}

	private static List<Box> layout(List<Box> boxes, int w, int h) {
		Config c = Config.instance;
		List<Box> result = new ArrayList<>();
		int left = 8, bottom = h - 44, column = 0;
		for (Box box : boxes) {
			if (box.part == Part.ORDERS) {
				if (c.dropHud && (!OrderDrop.orders().isEmpty() || Minecraft.getInstance().gui.screen() instanceof HudEditor)) result.add(box.place(8, 8, w, h));
				continue;
			}
			if (box.part != Part.MAIN && (!c.hudSplit || box.part.rows(c) == 0)) continue;
			if (bottom - box.height() < 4 && !result.isEmpty()) {
				left += column + 4;
				bottom = h - 44;
				column = 0;
			}
			bottom -= box.height();
			column = Math.max(column, box.width());
			result.add(box.place(left, bottom, w, h));
			bottom -= 4;
		}
		return result;
	}

	static void render(GuiGraphicsExtractor g) {
		long now = Util.getMillis();
		Config c = Config.instance;
		BuildOutline.draw(g);
		NOTIFICATIONS.removeIf(n -> !c.notifications || now - n.start >= SHOW_MS);
		boolean enabled = c.hud && IceMiner.isEnabled();
		if (visible != enabled) {
			visible = enabled;
			from = visibility;
			transitionStart = now;
		}
		visibility = Mth.lerp(transition((now - transitionStart) / 220F), from, enabled ? 1F : 0F);
		if (Minecraft.getInstance().gui.screen() instanceof ClickGui || Minecraft.getInstance().gui.screen() instanceof HudEditor || visibility == 0 && NOTIFICATIONS.isEmpty() && OrderDrop.orders().isEmpty()) {
			return;
		}
		List<Box> boxes = shown(g.guiWidth(), g.guiHeight());
		for (Box box : boxes) {
			drawHud(g, box, box.part == Part.ORDERS ? 1 : visibility, enabled ? (now - transitionStart) / 1000F : 1);
		}
		boolean editing = HudEditor.open();
		if (editing) HudEditor.draw(g, boxes);
		float unit = 1F / Minecraft.getInstance().getWindow().getGuiScale();
		if (!ios()) {
			drawClassicNotices(g, boxes, unit, now);
			return;
		}
		float top = editing && !boxes.isEmpty() ? 12 + 34 * unit : 6;
		for (Notification n : NOTIFICATIONS.reversed()) {
			long age = now - n.start;
			float shown = transition(age / 320F) * (1 - transition((age - SHOW_MS + 260) / 260F));
			float w = Math.min((g.guiWidth() - 16) / unit, BOLD.width(n.text, 14) + 96);
			float left = (g.guiWidth() - w * unit) / 2;
			for (Box box : boxes) {
				if (left < box.x + box.width() && left + w * unit > box.x && top < box.y + box.height() && top + 46 * unit > box.y) top = box.y + box.height() + 6;
			}
			drawNotice(g, n, top, w, unit, shown, age);
			top += 52 * unit * shown;
		}
	}

	private static void drawClassicNotices(GuiGraphicsExtractor g, List<Box> boxes, float unit, long now) {
		float bottom = g.guiHeight() - 42;
		for (Notification n : NOTIFICATIONS.reversed()) {
			long age = now - n.start;
			float shown = transition(age / 220F) * (1 - transition((age - SHOW_MS + 220) / 220F));
			float w = Math.min((g.guiWidth() - 16) / unit, BOLD.width(n.text, 14) + 64);
			float left = g.guiWidth() - 8 - w * unit;
			for (Box box : boxes) {
				int x = box.x, y = box.y;
				if (left >= x + box.width() + 5 || left + w * unit <= x || bottom <= y || bottom - 46 * unit >= y + box.height()) continue;
				if (y >= 52 * unit) {
					bottom = y - 6 * unit;
				} else {
					left = 8;
				}
			}
			drawClassicNotice(g, n, left, bottom - 46 * unit, w, unit, shown, age);
			bottom -= 52 * unit * shown;
		}
	}

	private static void drawClassicNotice(GuiGraphicsExtractor g, Notification n, float x, float y, float w, float unit, float shown, long age) {
		if (shown <= 0) return;
		int tint = n.type == WARN ? 0xffffb978 : n.type == OFF ? 0xffc1c0ca : accent();
		g.pose().pushMatrix();
		g.pose().translate(x + (1 - shown) * (w * unit + 8), y);
		g.pose().scale(unit);
		panel(g, 0, 0, w, 46, background() & 0xf5ffffff, 587202559, shown);
		logo(g, 6, 6, 34, shown);
		shape(g, 29, 25, 14, 14, 7, false, fade(background(), shown));
		if (n.type == WARN) {
			BOLD.draw(g, "!", 34, 26, 11, fade(tint, shown));
		} else {
			String glyph = n.type == ON ? "\uea05" : "\uea1e";
			ICON.draw(g, glyph, 36 - ICON.width(glyph, 10) / 2, 27, 10, fade(tint, shown));
		}
		float size = Math.min(14, (w - 60) / Math.max(1, BOLD.width(n.text, 1)));
		BOLD.draw(g, n.text, 46, 19 - size / 2, size, fade(-1, shown));
		shape(g, 46, 32, w - 60, 3, 1.5F, false, fade(0x25ffffff, shown));
		shape(g, 46, 32, (w - 60) * (1 - age / (float) SHOW_MS), 3, 1.5F, false, fade(tint, shown));
		g.pose().popMatrix();
	}

	/** Black pill at the top that grows out of a small one, like the Dynamic Island. */
	private static void drawNotice(GuiGraphicsExtractor g, Notification n, float y, float full, float unit, float shown, long age) {
		if (shown <= 0) return;
		int tint = n.type == WARN ? 0xffff9f0a : n.type == OFF ? 0xff8e8e93 : 0xff30d158;
		// Overshoots slightly while opening.
		float grow = shown + 0.06F * Mth.sin(Math.min(1, age / 420F) * Mth.PI);
		float w = Mth.lerp(grow, 60, full), h = Mth.lerp(grow, 20, 46), text = Math.clamp(shown * 2.5F - 1.5F, 0, 1);
		g.pose().pushMatrix();
		g.pose().translate((g.guiWidth() - w * unit) / 2, y);
		g.pose().scale(unit);
		float solid = Math.min(1, shown * 4);
		shadow(g, 0, 0, w, h, h / 2, 12, fade(0x50000000, solid));
		shape(g, 0, 0, w, h, h / 2, false, fade(0xff000000, solid));
		logo(g, 10, h / 2 - 15, 30, text);
		float size = Math.min(14, (full - 96) / Math.max(1, BOLD.width(n.text, 1)));
		BOLD.draw(g, n.text, 48, h / 2 - size * 0.6F, size, fade(-1, text));
		shape(g, w - 34, h / 2 - 11, 22, 22, 11, false, fade(tint, text));
		if (n.type == WARN) {
			BOLD.draw(g, "!", w - 23 - BOLD.width("!", 14) / 2, h / 2 - 8.4F, 14, fade(-1, text));
		} else {
			String glyph = n.type == ON ? "\uea05" : "\uea1e";
			ICON.draw(g, glyph, w - 23 - ICON.width(glyph, 12) / 2, h / 2 - 6, 12, fade(-1, text));
		}
		g.pose().popMatrix();
	}

	/** Every panel that is switched on, also the ones that only show while mining. */
	static void preview(GuiGraphicsExtractor g) {
		List<Box> boxes = shown(g.guiWidth(), g.guiHeight());
		for (Box box : boxes) {
			drawHud(g, box, 1, 1);
		}
		HudEditor.draw(g, boxes);
	}

	private static String eta() {
		int rate = IceMiner.perMinute();
		if (!IceMiner.isEnabled()) return "Paused";
		if (Survey.pending()) return "Scanning";
		if (!Survey.ready()) return "No selection";
		if (WorkArea.unreachable() > 0) return "Blocked";
		if (WorkArea.remaining() == 0) return "0s";
		if (rate <= 0) return "Estimating";
		long seconds = (WorkArea.remaining() * 60L + rate - 1) / rate;
		return seconds >= 3600 ? seconds / 3600 + "h " + seconds % 3600 / 60 + "m" : seconds / 60 + "m " + seconds % 60 + "s";
	}

	private static void drawHud(GuiGraphicsExtractor g, Box box, float alpha, float elapsed) {
		Config c = Config.instance;
		Part part = box.part;
		boolean joined = !c.hudSplit;
		long now = Util.getMillis();
		if (count != IceMiner.blocksMined()) {
			count = IceMiner.blocksMined();
			changed = now;
		}
		float pulse = 1 - transition((now - changed) / 220F);
		float pop = 0.94F + 0.06F * alpha;
		g.pose().pushMatrix();
		float[] at = HudEditor.at(box);
		g.pose().translate(at[0] + WIDTH * at[2] * (1 - pop) / 2, at[1] + (1 - alpha) * 10 * at[2]);
		g.pose().scale(at[2] * pop);
		panel(g, 0, 0, WIDTH, detailHeight(part), background() & (ios() ? 0xd9ffffff : 0xefffffff), ios() ? 0x30ffffff : 587202559, alpha);
		if (part == Part.ORDERS) {
			drawOrders(g);
			g.pose().popMatrix();
			return;
		}
		if (part == Part.MAIN) {
			logo(g, 10, 8, 30, alpha);
			BOLD.draw(g, c.mode == 2 || c.mode == 3 ? "Cleanup" : "Ice Miner", 47, 14, 16, fade(-1, alpha));
			shape(g, 162, 10, 74, 26, ios() ? 13 : 8, false, fade(accent() & 0x36ffffff, alpha));
			ICON.draw(g, "\uea07", 170, 16, 14, fade(accent(), alpha));
			String number = Integer.toString(count);
			float size = Math.min(14, 39 / BOLD.width(number, 1));
			BOLD.draw(g, number, 227 - BOLD.width(number, size), 22 - size / 2 - pulse * 3, size, fade(-1, alpha));
		}
		int line = joined ? 43 : 9;
		int row = 0;
		if (joined && (c.hudSchematic || c.autoWalk && c.hudWalk || c.hudRate || c.hudDurability || c.hudDiagnostics || c.hudEta)) {
			shape(g, 14, line, WIDTH - 28, 1, 0, false, fade(0x22ffffff, alpha));
			line += 9;
		}
		if ((joined || part == Part.SURVEY) && c.hudSchematic) {
			detail(g, Survey.name(), "", line, accent(), alpha * reveal(elapsed, row++));
			line += 21;
			String label = Survey.pending() ? (Survey.ready() ? "Extras (partial)" : "Scanning...") : c.included.isEmpty() ? "All extras" : "Extras + included";
			detail(g, label, Integer.toString(Survey.extras().size()), line, -1, alpha * reveal(elapsed, row++));
			line += 21;
		}
		if ((joined || part == Part.WALK) && c.autoWalk && c.hudWalk) {
			detail(g, "Auto Walk", AutoWalk.status(), line, accent(), alpha * reveal(elapsed, row++));
			line += 21;
		}
		if ((joined || part == Part.STATS) && c.hudRate) {
			detail(g, "Blocks / min", Integer.toString(IceMiner.perMinute()), line, -1, alpha * reveal(elapsed, row++));
			line += 21;
		}
		if ((joined || part == Part.STATS) && c.hudEta) {
			detail(g, "Cleanup ETA", eta(), line, -1, alpha * reveal(elapsed, row++));
			line += 21;
		}
		if ((joined || part == Part.DIAGNOSTICS) && c.hudDiagnostics) {
			detail(g, "Status", WorkArea.status(), line, accent(), alpha * reveal(elapsed, row++));
			line += 21;
			detail(g, Survey.pending() ? "Remaining (partial)" : "Remaining", Integer.toString(WorkArea.remaining()), line, -1, alpha * reveal(elapsed, row++));
			line += 21;
			detail(g, "Unreachable", Integer.toString(WorkArea.unreachable()), line, PEACH, alpha * reveal(elapsed, row++));
			line += 21;
		}
		if ((joined || part == Part.TOOL) && c.hudDurability) {
			var player = Minecraft.getInstance().player;
			var stack = player == null ? net.minecraft.world.item.ItemStack.EMPTY : player.getMainHandItem();
			int max = stack.getMaxDamage();
			int left = max - stack.getDamageValue();
			int color = left <= c.durabilityReserve ? 0xffff7272 : left <= max / 5 ? PEACH : 0xff6de4a8;
			detail(g, "Durability", stack.isDamageableItem() ? left + " / " + max : "-", line,
				stack.isDamageableItem() ? color : MUTED, alpha * reveal(elapsed, row++));
			line += 21;
		}
		if ((joined || part == Part.HISTORY) && c.hudHistory) {
			if (joined) {
				shape(g, 14, line, WIDTH - 28, 1, 0, false, fade(0x22ffffff, alpha));
				line += 9;
			}
			if (IceMiner.history().isEmpty()) {
				detail(g, "No blocks mined yet", "", line, MUTED, alpha * reveal(elapsed, row));
			}
			int n = 0;
			for (var entry : IceMiner.history().entrySet()) {
				if (n++ == 3) break;
				detail(g, entry.getKey().getName().getString(), Integer.toString(entry.getValue()), line, -1, alpha * reveal(elapsed, row++));
				line += 21;
			}
		}
		g.pose().popMatrix();
	}

	private static void drawOrders(GuiGraphicsExtractor g) {
		List<OrderDrop.Order> orders = OrderDrop.orders();
		String age = OrderDrop.age();
		BOLD.draw(g, "Your Orders", 14, 11, 15, -1);
		MEDIUM.draw(g, age, WIDTH - 14 - MEDIUM.width(age, 11), 14, 11, 0xffb6b5c1);
		shape(g, 14, 36, WIDTH - 28, 1, 0, false, 0x22ffffff);
		if (orders.isEmpty()) MEDIUM.draw(g, "Not checked yet", 14, 46, 13, 0xffb6b5c1);
		for (int i = 0; i < Math.min(orders.size(), ORDER_ROWS); i++) {
			OrderDrop.Order order = orders.get(i);
			int y = 44 + 44 * i, left = OrderDrop.left(i);
			shape(g, 13, y - 1, 38, 38, ios() ? 10 : 6, false, 0x1cffffff);
			MenuDraw.item(g, order.item(), 32, y + 18, 32);
			String amount = left < 0 ? order.delivered() + " / " + order.requested() : OrderDrop.amount(left) + " left";
			float right = WIDTH - 14 - MEDIUM.width(amount, 13), part = (float) Math.clamp((left < 0 ? order.have() : left) / Math.max(1, order.wanted()), 0, 1);
			MEDIUM.draw(g, fit(i + 1 + "  " + order.name(), 13, right - 67), 59, y, 13, -1);
			MEDIUM.draw(g, amount, right, y, 13, -1);
			MEDIUM.draw(g, order.price().isEmpty() ? "" : order.price() + " each", 59, y + 16, 11, 0xffb6b5c1);
			int tint = order.done() ? 0xff6de4a8 : accent();
			MEDIUM.draw(g, order.state(), WIDTH - 14 - MEDIUM.width(order.state(), 11), y + 16, 11, order.done() ? tint : 0xffb6b5c1);
			shape(g, 59, y + 31, WIDTH - 73, 3, 1.5F, false, 0x25ffffff);
			shape(g, 59, y + 31, (WIDTH - 73) * part, 3, 1.5F, false, tint);
		}
		if (orders.size() > ORDER_ROWS) MEDIUM.draw(g, "and " + (orders.size() - ORDER_ROWS) + " more", 14, 46 + 44 * ORDER_ROWS, 12, 0xffb6b5c1);
	}

	/** Shortens a text to a width. */
	static String fit(String text, float size, float width) {
		int end = text.length();
		while (end > 0 && MEDIUM.width(text.substring(0, end), size) > width - (end < text.length() ? 12 : 0)) end--;
		return end < text.length() ? text.substring(0, end) + "..." : text;
	}

	private static void detail(GuiGraphicsExtractor g, String label, String value, int line, int color, float alpha) {
		float size = Math.min(13, 126 / Math.max(1, MEDIUM.width(value, 1)));
		float w = MEDIUM.width(value, size);
		label = fit(label, 13, WIDTH - 28 - (w == 0 ? 0 : w + 10));
		float y = line + 6 * (1 - alpha);
		MEDIUM.draw(g, label, 14, y, 13, fade(value.isEmpty() ? color : 0xffb6b5c1, alpha));
		MEDIUM.draw(g, value, WIDTH - 14 - w, y, size, fade(color, alpha));
	}
}
