package dev.icebreaker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeMap;

/** Minecraft's own buttons, sliders, fields, tabs and lists, drawn in the style of the menu. */
public final class MenuSkin {
	private MenuSkin() {
	}

	/** The graphics the last widget sprite went to, for the label that follows it; used once, so a label never gets an old frame's. */
	private static GuiGraphicsExtractor graphics;

	/** Set while one of Minecraft's lists draws its rows, or a text box its text. */
	public static boolean inList;

	/** Set while the title screen draws in the menu's look. */
	public static boolean home;

	public static boolean active() {
		return Config.instance.menuRestyle;
	}

	/** Draws one of Minecraft's widget sprites our way; false leaves it to Minecraft. */
	public static boolean sprite(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h, int color) {
		if (!active() || !sprite.getNamespace().equals("minecraft")) return false;
		graphics = g;
		float alpha = (color >>> 24) / 255F;
		int accent = IceUi.accent(), back = IceUi.background();
		if (home && sprite.getPath().startsWith("widget/button")) {
			boolean over = sprite.getPath().endsWith("highlighted"), off = sprite.getPath().endsWith("disabled");
			float r = IceUi.cardRadius() * 0.4F;
			MenuDraw.shape(g, x, y, w, h, r, false, IceUi.fade(over ? 0x3cffffff : off ? 0x0effffff : 0x20ffffff, alpha));
			MenuDraw.shape(g, x, y, w, h, r, true, IceUi.fade(over ? accent & 0xd9ffffff : 0x18ffffff, alpha));
			return true;
		}
		switch (sprite.getPath()) {
			case "widget/button", "widget/slider" -> box(g, x, y, w, h, back, 0x1fffffff, alpha);
			case "widget/button_highlighted", "widget/slider_highlighted" -> box(g, x, y, w, h, ARGB.srgbLerp(0.14F, back, -1), accent, alpha);
			case "widget/button_disabled" -> box(g, x, y, w, h, back, 0x0fffffff, alpha * 0.55F);
			case "widget/text_field" -> box(g, x, y, w, h, 0xff0b0c10, 0x1fffffff, alpha);
			case "widget/text_field_highlighted" -> box(g, x, y, w, h, 0xff0b0c10, accent, alpha);
			case "widget/slider_handle", "widget/slider_handle_highlighted" ->
				MenuDraw.shape(g, x + 1.5F, y + 3, w - 3, h - 6, (w - 3) / 2F, false, IceUi.fade(sprite.getPath().endsWith("highlighted") ? -1 : accent, alpha));
			case "widget/checkbox", "widget/checkbox_highlighted" ->
				box(g, x, y, w, h, 0xff0b0c10, sprite.getPath().endsWith("highlighted") ? accent : 0x33ffffff, alpha);
			case "widget/checkbox_selected", "widget/checkbox_selected_highlighted" -> {
				box(g, x, y, w, h, accent, sprite.getPath().endsWith("highlighted") ? -1 : accent, alpha);
				MenuDraw.ICON.draw(g, "\uea05", x + (w - MenuDraw.ICON.width("\uea05", h * 0.7F)) / 2, y + h * 0.15F, h * 0.7F, IceUi.fade(-1, alpha));
			}
			case "widget/tab", "widget/tab_highlighted" -> {
				int hover = sprite.getPath().endsWith("highlighted") ? 0x1fffffff : 0x0affffff;
				MenuDraw.shape(g, x + 1, y + 2, w - 2, h - 4, (h - 4) / 2F, false, IceUi.fade(hover, alpha));
			}
			case "widget/tab_selected", "widget/tab_selected_highlighted" ->
				MenuDraw.shape(g, x + 1, y + 2, w - 2, h - 4, (h - 4) / 2F, false, IceUi.fade(accent & 0xffffff | 0x59000000, alpha));
			case "widget/scroller_background" -> MenuDraw.shape(g, x + w / 2F - 1, y, 2, h, 1, false, IceUi.fade(0x14ffffff, alpha));
			case "widget/scroller" -> MenuDraw.shape(g, x + w / 2F - 2, y, 4, h, 2, false, IceUi.fade(0x8cffffff, alpha));
			default -> {
				return false;
			}
		}
		return true;
	}

	record Plain(String text, TextColor color) {
	}

	/** The text when the menu's font can show all of it; null for icons, a server's own fonts, several colors or missing characters. */
	static Plain plain(FormattedCharSequence text, MenuDraw.Face face) {
		StringBuilder plain = new StringBuilder();
		TextColor[] tint = new TextColor[1];
		boolean drawable = text.accept((index, style, codepoint) -> {
			if (!style.getFont().equals(FontDescription.DEFAULT) || !plain.isEmpty() && !Objects.equals(style.getColor(), tint[0])) return false;
			tint[0] = style.getColor();
			plain.appendCodePoint(codepoint);
			return true;
		});
		String string = plain.toString();
		return drawable && !string.isBlank() && face.covers(string) ? new Plain(string, tint[0]) : null;
	}

	/** A widget's label in the menu's font, when it fits and the font has every character; false leaves it to Minecraft. */
	public static boolean label(AbstractWidget widget, Component message, int margin) {
		GuiGraphicsExtractor g = graphics;
		graphics = null;
		if (!active() || g == null) return false;
		Plain plain = plain(message.getVisualOrderText(), MenuDraw.MEDIUM);
		float size = Math.min(9, widget.getHeight() * 0.45F), room = widget.getWidth() - 2 * margin;
		if (plain == null || MenuDraw.MEDIUM.width(plain.text, size) > room) return false;
		String text = plain.text;
		float x = widget.getX() + (widget.getWidth() - MenuDraw.MEDIUM.width(text, size)) / 2;
		if (home && widget.getWidth() >= 90 && MenuDraw.MEDIUM.width(text, size) <= widget.getWidth() - 32) {
			String key = message.getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
			float opacity = widget.getAlpha() * (widget.active ? 1 : 0.4F);
			switch (key) {
				case "menu.singleplayer" -> icon(g, widget, "\uea12", 0x30C050, opacity);
				case "menu.multiplayer" -> icon(g, widget, "\uea01", 0xFF9500, opacity);
				case "menu.online" -> icon(g, widget, "\uea1b", 0x0A84FF, opacity);
				case "menu.options" -> icon(g, widget, "\uea14", 0x8E8E93, opacity);
				case "menu.quit" -> icon(g, widget, "\uea1e", 0xFF453A, opacity);
				default -> icon(g, widget, "\uea06", 0x5E5CE6, opacity);
			}
			x = widget.getX() + 24;
			if (widget.getWidth() >= 150) MenuDraw.MEDIUM.draw(g, ">", widget.getRight() - 13, widget.getY() + 5.5F, 9, IceUi.fade(0x66ffffff, opacity));
		}
		int color = IceUi.fade(!widget.active ? 0xff8e8e96 : plain.color == null ? -1 : plain.color.getValue() | 0xff000000, widget.getAlpha());
		MenuDraw.MEDIUM.draw(g, text, x,
			widget.getY() + (widget.getHeight() - size) / 2, size, color);
		return true;
	}

	private static void icon(GuiGraphicsExtractor g, AbstractWidget widget, String icon, int color, float opacity) {
		IceUi.appIcon(g, icon, color, widget.getX() + 5, widget.getY() + 3, 14, opacity);
	}

	/** A screen title or field caption in the menu's font, centered where Minecraft's text would be; false leaves it to Minecraft. */
	public static boolean title(GuiGraphicsExtractor g, AbstractWidget widget, Component message) {
		if (!active()) return false;
		Plain plain = plain(message.getVisualOrderText(), MenuDraw.BOLD);
		if (plain == null) return false;
		float size = 9.5F, width = MenuDraw.BOLD.width(plain.text, size);
		if (width > widget.getWidth() * 1.15F + 4) return false;
		TextColor color = plain.color;
		MenuDraw.BOLD.draw(g, plain.text, widget.getX() + (widget.getWidth() - width) / 2, widget.getY() + (widget.getHeight() - size) / 2, size,
			IceUi.fade(color == null ? -1 : color.getValue() | 0xff000000, widget.getAlpha()));
		return true;
	}

	/** Text in a row of one of Minecraft's lists, in the menu's font; false leaves it to Minecraft, as for text in several colors. */
	public static boolean listText(GuiGraphicsExtractor g, FormattedCharSequence text, int x, int y, int color) {
		if (!inList && !home || !active() || ARGB.alpha(color) == 0) return false;
		Plain plain = plain(text, MenuDraw.MEDIUM);
		if (plain == null) return false;
		if (home && y >= g.guiHeight() - 12) {
			// The version and copyright lines: small and grey, the right one still ending at the edge.
			float width = MenuDraw.MEDIUM.width(plain.text, 7);
			MenuDraw.MEDIUM.draw(g, plain.text, x > g.guiWidth() / 2 ? g.guiWidth() - 6 - width : x + 4, y - 1, 7, IceUi.fade(0x8cebebf5, ARGB.alpha(color) / 255F));
			return true;
		}
		MenuDraw.MEDIUM.draw(g, plain.text, x, y + 0.25F, 8.5F, plain.color == null ? color : color & 0xff000000 | plain.color.getValue());
		return true;
	}

	/** Whether a text box shows its text in the menu's font. Other mods' boxes may draw their own, so they keep Minecraft's. */
	public static boolean typed(EditBox box, boolean bordered, boolean formatted) {
		return active() && bordered && !formatted && box.getClass().getName().startsWith("net.minecraft.") && MenuDraw.MEDIUM.covers(box.getValue());
	}

	public static int textWidth(String text) {
		return Math.round(MenuDraw.MEDIUM.width(text, 8.5F));
	}

	/** The start of the text, or its end, that fits the width. */
	public static String fit(String text, int width, boolean end) {
		while (!text.isEmpty() && textWidth(text) > width) text = end ? text.substring(1) : text.substring(0, text.length() - 1);
		return text;
	}

	/** The loading screen's background: the night of the home screen instead of Mojang red. */
	public static int loadingBackground(int original) {
		return active() ? 0xff070b16 : original;
	}

	/** The loading bar as a thin track with the theme color; false leaves it to Minecraft. */
	public static boolean loadingBar(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float progress, float alpha) {
		if (!active()) return false;
		int a = Math.round(alpha * 255), middle = (y0 + y1) / 2;
		g.fill(x0, middle - 1, x1, middle + 1, ARGB.color(a / 5, 255, 255, 255));
		g.fill(x0, middle - 1, x0 + Math.round((x1 - x0) * progress), middle + 1, ARGB.color(a, IceUi.accent()));
		return true;
	}

	/** The row picked in one of Minecraft's lists. */
	public static boolean selection(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused) {
		if (!active()) return false;
		MenuDraw.shape(g, x, y, w, h, 8, false, 0x1fffffff);
		MenuDraw.shape(g, x, y, w, h, 8, true, focused ? IceUi.accent() : 0x40ffffff);
		return true;
	}

	/** The line under a screen's header or above its footer. */
	public static boolean separator(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w) {
		if (!active() || !texture.getNamespace().equals("minecraft") || !texture.getPath().endsWith("_separator.png")) return false;
		if (texture.getPath().endsWith("header_separator.png")) y++;
		g.fill(x, y, x + w, y + 1, 0x1affffff);
		return true;
	}

	/** Darkens what is behind a screen a little; the blur behind it stays. */
	public static boolean background(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (!active()) return false;
		g.fill(x, y, x + w, y + h, 0x4d05070c);
		return true;
	}

	/** Puts the title screen's buttons, those of other mods included, into a window like the menu's, with a greeting and the date on top. */
	private static void window(GuiGraphicsExtractor g, Screen screen) {
		int middle = screen.width / 2;
		List<AbstractWidget> small = new ArrayList<>();
		TreeMap<Integer, List<AbstractWidget>> rows = new TreeMap<>();
		for (var child : screen.children()) {
			// The copyright line at the bottom is lower than a button.
			if (!(child instanceof AbstractWidget widget) || !widget.isVisible() || widget.getHeight() < 16 || widget.getX() < middle - 130 || widget.getRight() > middle + 130) continue;
			if (widget.getWidth() <= 20 && small.size() < 4) small.add(widget);
			else rows.computeIfAbsent(widget.getY(), k -> new ArrayList<>()).add(widget);
		}
		if (rows.isEmpty()) return;
		// Icon buttons go beside the greeting and the rows close up, so buttons other mods add fit in as well.
		int x = middle - 112, w = 224, h = 56 + rows.size() * 24, y = Math.max(4, (screen.height - h) / 2), line = y + 46;
		for (int i = 0; i < small.size(); i++) small.get(i).setPosition(middle + 80 - i * 24, y + 14);
		for (List<AbstractWidget> row : rows.values()) {
			for (AbstractWidget widget : row) widget.setY(line);
			line += 24;
		}
		float alpha = rows.firstEntry().getValue().getFirst().getAlpha(), r = IceUi.windowRadius() * 0.6F;
		MenuDraw.shadow(g, x, y, w, h, r, 14, IceUi.fade(0x40000000, alpha));
		MenuDraw.glass(g, x, y, w, h, r, IceUi.background() & 0xffffff | Math.round(255 * (float) Config.instance.menuOpacity * 0.75F) << 24, alpha);
		MenuDraw.shape(g, x, y, w, h, r, true, IceUi.fade(0x26ffffff, alpha));
		LocalDateTime now = LocalDateTime.now();
		int hour = now.getHour();
		MenuDraw.BOLD.draw(g, hour < 5 || hour >= 18 ? "Good evening" : hour < 12 ? "Good morning" : "Good afternoon", middle - 99, y + 12, small.size() > 3 ? 14 : 16, IceUi.fade(-1, alpha));
		MenuDraw.MEDIUM.draw(g, now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)), middle - 99, y + 31, 8, IceUi.fade(0xacebebf5, alpha));
		if (IceUi.ios()) MenuDraw.shape(g, middle - 30, y + h - 6, 60, 1.5F, 0.75F, false, IceUi.fade(0x60ffffff, alpha));
	}

	/** The frozen lake in place of the panorama: sharp on the title screen, blurred behind Minecraft's other menus. */
	public static boolean panorama(GuiGraphicsExtractor g, Screen screen) {
		if (!Config.instance.homeScreen) return false;
		boolean title = screen instanceof TitleScreen;
		Minecraft minecraft = Minecraft.getInstance();
		var window = minecraft.getWindow();
		// Blurred here: Minecraft only blurs what was drawn before the layer its panorama is in.
		Scene.draw(g, (int) minecraft.mouseHandler.getScaledXPos(window), (int) minecraft.mouseHandler.getScaledYPos(window), title ? (float) Config.instance.menuBlur : 7, !title);
		if (title) window(g, screen);
		return true;
	}

	private static void box(GuiGraphicsExtractor g, float x, float y, float w, float h, int fill, int edge, float alpha) {
		float r = Math.min(6, h / 2);
		MenuDraw.shape(g, x, y, w, h, r, false, IceUi.fade(fill & 0xffffff | 0xd9000000, alpha));
		MenuDraw.shape(g, x, y, w, h, r, true, IceUi.fade(edge, alpha));
	}
}
