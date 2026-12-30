package dev.icebreaker;

import static dev.icebreaker.IceUi.*;
import static dev.icebreaker.MenuDraw.*;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;

/**
 * Moves and resizes the HUD panels on the screen itself while the chat is open, the way CorzClient does it.
 * As a screen of its own, opened from the menu, it also shows the panels that are hidden at the moment.
 */
final class HudEditor extends Screen {
	static final double MIN = 0.6, MAX = 2;
	private static final double STEP = 0.05;
	private static final int MARGIN = 8, GAP = 4, SNAP = 5, REACH = 20, STAY_MS = 180;
	private static final int MINUS = 0, NORMAL = 1, PLUS = 2, RESET = 3, PILL = 34;
	private static final int[] BUTTONS = {32, 52, 32, 56};
	/** Where each panel is drawn while it glides to its place: x, y, scale and how much it is hovered. */
	private static final Map<Hud.Part, float[]> SHOWN = new EnumMap<>(Hud.Part.class);
	/** What the dragged panel lines up with on each axis: its place, the line and where that starts and ends. */
	private static final float[][] LINES = new float[2][];
	private static final float[] LIT = new float[2];
	private static Hud.Part held, pill;
	private static boolean sizing, moved, dirty;
	private static MouseButtonEvent pressed;
	private static double grabX, grabY, fixedX, fixedY, startSize;
	private static float step, pillShown, hintWidth;
	private static int pushed;
	private static long last, pillUntil, pushedAt;

	private final Screen parent;

	HudEditor(Screen parent) {
		super(Component.literal("HUD Layout"));
		this.parent = parent;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		Hud.preview(g);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	static void register() {
		ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
			if (!(screen instanceof ChatScreen) && !(screen instanceof HudEditor)) return;
			SHOWN.clear();
			held = null;
			pillShown = hintWidth = LIT[0] = LIT[1] = 0;
			ScreenMouseEvents.allowMouseClick(screen).register((on, event) -> !press(event));
			ScreenMouseEvents.allowMouseRelease(screen).register((on, event) -> !release(on, event));
			ScreenMouseEvents.allowMouseScroll(screen).register((on, x, y, dx, dy) -> !scroll(x, y, dy));
			ScreenEvents.remove(screen).register(on -> save());
		});
	}

	static boolean open() {
		Screen screen = Minecraft.getInstance().gui.screen();
		return screen instanceof HudEditor || Config.instance.hudEditor && screen instanceof ChatScreen;
	}

	static float[] at(Hud.Box box) {
		float[] aim = {box.x, box.y, box.scale(), 0};
		if (!open()) return aim;
		float[] at = SHOWN.computeIfAbsent(box.part, part -> aim);
		for (int i = 0; i < 3; i++) at[i] = Math.abs(aim[i] - at[i]) < 0.0005F ? aim[i] : at[i] + (aim[i] - at[i]) * step;
		return at;
	}

	private static List<Hud.Box> boxes() {
		return Hud.shown(room(0), room(1));
	}

	private static int room(int axis) {
		var window = Minecraft.getInstance().getWindow();
		return axis == 0 ? window.getGuiScaledWidth() : window.getGuiScaledHeight();
	}

	private static Hud.Box box(Hud.Part part) {
		for (Hud.Box box : boxes()) if (box.part == part) return box;
		return null;
	}

	private static Hud.Box find(double mx, double my) {
		for (Hud.Box box : boxes().reversed()) if (box.contains(mx, my) || onCorner(box, mx, my)) return box;
		return null;
	}

	/** The end of the panel that moves when its size changes, and the point that stays. */
	private static float[] ends(Hud.Box box, int axis) {
		int at = box.at(axis), length = box.length(axis), pin = Hud.pin(at, length, room(axis));
		if (pin < 0) return new float[] {at, at + length};
		return new float[] {at + length, pin > Hud.CENTER / 2 ? at + length / 2F : at};
	}

	private static boolean onCorner(Hud.Box box, double mx, double my) {
		return Math.hypot(mx - ends(box, 0)[0], my - ends(box, 1)[0]) <= 6;
	}

	private static float unit() {
		return 1F / Minecraft.getInstance().getWindow().getGuiScale();
	}

	/** Left, top and width of the size buttons next to a panel. */
	static float[] pill(Hud.Box box) {
		float unit = unit(), w = 0, h = PILL * unit;
		for (int i = 0; i < (box.changed() ? 4 : 3); i++) w += BUTTONS[i] * unit;
		float y = box.y + box.height() + 6;
		// The bottom of the screen belongs to the line you type in and the hints over it.
		if (y + h > room(1) - 28) y = box.y - 6 - h;
		if (y < 2) y = box.y + 6;
		return new float[] {Math.clamp(box.x + (box.width() - w) / 2F, 4, Math.max(4, room(0) - w - 4)), y, w};
	}

	private static int button(double mx, double my) {
		Hud.Box box = pillShown > 0.3F && held == null ? box(pill) : null;
		if (box == null) return -1;
		float[] at = pill(box);
		if (my < at[1] || my >= at[1] + PILL * unit() || mx < at[0] || mx >= at[0] + at[2]) return -1;
		int i = 0;
		for (double left = mx - at[0]; left >= BUTTONS[i] * unit() && i < RESET; i++) left -= BUTTONS[i] * unit();
		return i;
	}

	private static boolean press(MouseButtonEvent event) {
		boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
		if (!open() || !left && event.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
		double mx = event.x(), my = event.y();
		int button = left ? button(mx, my) : -1;
		Hud.Box box = button >= 0 ? box(pill) : find(mx, my);
		if (box == null) return false;
		if (button >= 0) {
			pushed = button;
			pushedAt = Util.getMillis();
		}
		if (!left || button == RESET) {
			box.reset();
			dirty = true;
		} else if (button >= 0) {
			resize(box, button == NORMAL ? 1 : next(box, button - NORMAL));
		} else {
			held = box.part;
			pressed = event;
			moved = false;
			sizing = onCorner(box, mx, my);
			grabX = mx - box.x;
			grabY = my - box.y;
			fixedX = ends(box, 0)[1];
			fixedY = ends(box, 1)[1];
			startSize = box.size;
		}
		return true;
	}

	private static boolean release(Screen screen, MouseButtonEvent event) {
		if (held == null || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		drag(event.x(), event.y());
		boolean click = !moved && !sizing;
		Hud.Box box = box(held);
		if (moved && box != null) separate(box);
		held = null;
		save();
		// A click that moved nothing is for the chat under the panel, such as a link in it.
		if (click) screen.mouseClicked(pressed, false);
		return !click;
	}

	private static boolean scroll(double mx, double my, double amount) {
		if (!open() || held != null || amount == 0) return false;
		Hud.Box box = button(mx, my) >= 0 ? box(pill) : find(mx, my);
		if (box == null) return false;
		resize(box, next(box, amount > 0 ? 1 : -1));
		return true;
	}

	private static double next(Hud.Box box, int steps) {
		return (Math.round(box.size / STEP) + steps) * STEP;
	}

	private static void resize(Hud.Box box, double size) {
		box.size = Math.round(Math.clamp(size, MIN, MAX) * 100) / 100.0;
		box.store(box.pinX, box.pinY);
		dirty = true;
	}

	private static void save() {
		if (dirty) Config.save();
		dirty = false;
	}

	private static void drag(double mx, double my) {
		Hud.Box box = box(held);
		if (box == null) {
			held = null;
			return;
		}
		if (sizing) {
			double x = pressed.x() - fixedX, y = pressed.y() - fixedY;
			double size = startSize * ((mx - fixedX) * x + (my - fixedY) * y) / Math.max(1, x * x + y * y);
			resize(box, Math.abs(size - 1) < 0.03 ? 1 : size);
			return;
		}
		if (!moved && Math.hypot(mx - pressed.x(), my - pressed.y()) < 1.5) return;
		moved = true;
		Hud.Box home = Hud.home(box.part, room(0), room(1));
		box.y = (int) Math.round(my - grabY);
		box.x = snap(box, home, 0, mx - grabX);
		box.y = snap(box, home, 1, my - grabY);
		put(box, home);
	}

	private static void put(Hud.Box box, Hud.Box home) {
		if (home != null && box.x == home.x && box.y == home.y) box.store(-1, -1);
		else box.store(Hud.pin(box.x, box.width(), room(0)), Hud.pin(box.y, box.height(), room(1)));
		dirty = true;
	}

	/** The place on one axis: lined up with the screen, its own first place or another panel when one of them is near. */
	private static int snap(Hud.Box box, Hud.Box home, int axis, double to) {
		int size = box.length(axis), room = room(axis), across = room(1 - axis), side = box.at(1 - axis), wide = box.length(1 - axis);
		double at = Math.clamp(to, MARGIN, Math.max(MARGIN, room - size - MARGIN));
		List<float[]> places = new ArrayList<>();
		places.add(new float[] {(room - size) / 2, room / 2F, 0, across});
		places.add(new float[] {MARGIN, MARGIN, 0, across});
		places.add(new float[] {room - size - MARGIN, room - MARGIN, 0, across});
		if (home != null) places.add(new float[] {home.at(axis), home.at(axis), home.at(1 - axis), home.at(1 - axis) + wide});
		for (Hud.Box other : boxes()) {
			if (other.part == box.part) continue;
			int start = other.at(axis), end = start + other.length(axis), low = other.at(1 - axis), high = low + other.length(1 - axis);
			float from = Math.min(side, low), until = Math.max(side + wide, high);
			if (side < high && side + wide > low) {
				places.add(new float[] {start - GAP - size, start - GAP / 2F, from, until});
				places.add(new float[] {end + GAP, end + GAP / 2F, from, until});
			}
			places.add(new float[] {start, start, from, until});
			places.add(new float[] {end - size, end, from, until});
			places.add(new float[] {(start + end - size) / 2, (start + end) / 2F, from, until});
			places.add(new float[] {room - end, room / 2F, 0, across});
		}
		float[] best = null;
		double near = SNAP;
		for (float[] place : places) {
			double far = Math.abs(at - place[0]);
			if (far > near || best != null && far == near || place[0] < 0 || place[0] > room - size) continue;
			best = place;
			near = far;
		}
		if (best == null) {
			if (LINES[axis] != null) LINES[axis][0] = Float.NaN;
			return (int) Math.round(at);
		}
		LINES[axis] = best;
		return (int) best[0];
	}

	/** A panel dropped on another one goes to the nearest free place beside it. */
	private static void separate(Hud.Box box) {
		int x = box.x, y = box.y, w = box.width(), h = box.height(), near = REACH + 1;
		List<Hud.Box> others = boxes().stream().filter(other -> other.part != box.part).toList();
		for (Hud.Box other : others) {
			if (!touches(other, x, y, w, h)) continue;
			int[][] places = {{other.x - GAP - w, y}, {other.x + other.width() + GAP, y}, {x, other.y - GAP - h}, {x, other.y + other.height() + GAP}};
			for (int[] place : places) {
				int far = Math.abs(place[0] - x) + Math.abs(place[1] - y);
				if (far >= near || place[0] < 0 || place[1] < 0 || place[0] + w > room(0) || place[1] + h > room(1)
					|| others.stream().anyMatch(o -> touches(o, place[0], place[1], w, h))) continue;
				near = far;
				box.x = place[0];
				box.y = place[1];
			}
		}
		if (near <= REACH) put(box, null);
	}

	private static boolean touches(Hud.Box box, int x, int y, int w, int h) {
		return x < box.x + box.width() && x + w > box.x && y < box.y + box.height() && y + h > box.y;
	}

	/** Draws the outlines, lines, size buttons and the hint over the panels, and moves the one that is held. */
	static void draw(GuiGraphicsExtractor g, List<Hud.Box> boxes) {
		Minecraft mc = Minecraft.getInstance();
		double mx = mc.mouseHandler.getScaledXPos(mc.getWindow()), my = mc.mouseHandler.getScaledYPos(mc.getWindow());
		long now = Util.getMillis();
		float dt = Math.min(0.1F, (now - last) / 1000F);
		last = now;
		step = 1 - (float) Math.exp(-28 * dt);
		if (held != null) drag(mx, my);
		else for (float[] line : LINES) if (line != null) line[0] = Float.NaN;
		if (boxes.isEmpty()) return;
		int button = button(mx, my);
		Hud.Box found = held == null && button < 0 ? find(mx, my) : null;
		Hud.Part over = held != null ? held : button >= 0 ? pill : found == null ? null : found.part;
		for (Hud.Box box : boxes) {
			float[] at = SHOWN.get(box.part);
			if (at == null) continue;
			at[3] += ((box.part == over ? 1 : 0) - at[3]) * step;
			float grown = at[2] / box.scale(), w = box.width() * grown + 4, h = box.height() * grown + 4, r = Math.min(cardRadius() * at[2] + 2, h / 2);
			shape(g, at[0] - 2, at[1] - 2, w, h, r, false, fade(accent(), 0.08F * at[3]));
			shape(g, at[0] - 2, at[1] - 2, w, h, r, true, ARGB.srgbLerp(at[3], 0x40ffffff, accent() & 0xebffffff));
			if (at[3] < 0.02F) continue;
			boolean left = Hud.pin(box.x, box.width(), room(0)) < 0, top = Hud.pin(box.y, box.height(), room(1)) < 0;
			float dot = sizing && held == box.part || held == null && onCorner(box, mx, my) ? 8 : 6;
			float x = at[0] + (left ? 0 : w - 4) - dot / 2, y = at[1] + (top ? 0 : h - 4) - dot / 2;
			shape(g, x, y, dot, dot, dot / 2, false, fade(accent(), at[3]));
			shape(g, x, y, dot, dot, dot / 2, true, fade(-1, at[3]));
		}
		drawLines(g, dt);
		drawPill(g, over, button, now);
		drawHint(g, over);
	}

	private static void drawLines(GuiGraphicsExtractor g, float dt) {
		for (int axis = 0; axis < 2; axis++) {
			float[] line = LINES[axis];
			if (line == null) continue;
			LIT[axis] = Math.clamp(LIT[axis] + (Float.isNaN(line[0]) ? -dt : dt) / 0.05F, 0, 1);
			int color = fade(accent(), 0.85F * LIT[axis]);
			if (axis == 0) shape(g, line[1] - 0.5F, line[2], 1, line[3] - line[2], 0, false, color);
			else shape(g, line[2], line[1] - 0.5F, line[3] - line[2], 1, 0, false, color);
		}
	}

	private static void drawPill(GuiGraphicsExtractor g, Hud.Part over, int button, long now) {
		if (over != null && (held == null || sizing)) {
			if (over != pill) pillShown = 0;
			pill = over;
			pillUntil = now + STAY_MS;
		}
		boolean stay = now < pillUntil && (held == null || sizing);
		pillShown = Math.clamp(pillShown + ((stay ? 1.05F : -0.05F) - pillShown) * step * 0.7F, 0, 1);
		Hud.Box box = pillShown > 0 ? box(pill) : null;
		if (box == null) return;
		float[] at = pill(box);
		float unit = unit(), x = 0;
		g.pose().pushMatrix();
		g.pose().translate(at[0], at[1] + (1 - pillShown) * 3);
		g.pose().scale(unit);
		panel(g, 0, 0, at[2] / unit, PILL, background() & 0xf2ffffff, 0x38ffffff, pillShown);
		String[] labels = {null, Math.round(box.size * 100) + "%", null, "Reset"};
		for (int i = 0; i < (box.changed() ? 4 : 3); i++) {
			float w = BUTTONS[i], push = i == pushed ? 1 - transition((now - pushedAt) / 260F) : 0;
			int color = fade(ARGB.srgbLerp(push, i == button ? -1 : 0xffc9c8d2, accent()), pillShown);
			if (i == button || push > 0) shape(g, x + 3, 3, w - 6, PILL - 6, (PILL - 6) / 2F, false, fade(-1, 0.1F * pillShown));
			g.pose().pushMatrix();
			g.pose().translate(x + w / 2, PILL / 2F);
			g.pose().scale(1 - 0.18F * push);
			if (labels[i] != null) {
				MEDIUM.draw(g, labels[i], -MEDIUM.width(labels[i], 13) / 2, -8, 13, color);
			} else {
				shape(g, -5, -1, 10, 2, 1, false, color);
				if (i == PLUS) shape(g, -1, -5, 2, 10, 1, false, color);
			}
			g.pose().popMatrix();
			x += w;
		}
		g.pose().popMatrix();
	}

	private static void drawHint(GuiGraphicsExtractor g, Hud.Part over) {
		String hint = held != null && sizing ? "Let go to set the size" : held != null && moved ? "Let go to place it"
			: over != null ? "Drag to move  \u00b7  scroll to resize  \u00b7  right-click to reset"
			: "Drag a panel  \u00b7  right-click resets it  \u00b7  " + (Minecraft.getInstance().gui.screen() instanceof HudEditor ? "Esc when done" : "close the chat when done");
		float aim = MEDIUM.width(hint, 13) + 32;
		hintWidth = hintWidth == 0 ? aim : hintWidth + (aim - hintWidth) * step;
		float unit = Math.min(unit(), (g.guiWidth() - 16) / hintWidth), shown = Math.clamp(1 - Math.abs(aim - hintWidth) / 60, 0, 1);
		g.pose().pushMatrix();
		g.pose().translate((g.guiWidth() - hintWidth * unit) / 2, 6);
		g.pose().scale(unit);
		panel(g, 0, 0, hintWidth, PILL, background() & 0xe8ffffff, 0x38ffffff, 1);
		MEDIUM.draw(g, hint, (hintWidth - aim) / 2 + 16, 9, 13, fade(-1, shown));
		g.pose().popMatrix();
	}
}
