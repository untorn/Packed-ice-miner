package dev.icebreaker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.PlayerSkin;
import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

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

	/** The home page's window this frame: what it was drawn to, where it is, and its size next to the smallest one. */
	private static GuiGraphicsExtractor page;
	private static int left, top, right, bottom;
	private static float scale = 1;
	private static final int HEADER = 46;
	/** The account switcher's button on the home page. */
	private static AbstractWidget accounts;
	/** The page the worlds and servers were counted for. */
	private static Screen counted;
	private static String worlds = "", servers = "";

	/** The home page's colors, for all of Minecraft's menus whatever the theme of ours is. */
	private static final int BLUE = 0xff2f8fe8, GLASS = 0x99101c32, GLASS_OVER = 0xb32c4266, FIELD = 0xa6060b16;

	/** Where the slider being drawn starts, for the filled part up to its handle. */
	private static int sliderX, sliderY;

	private static String skinOf;
	private static CompletableFuture<Optional<PlayerSkin>> skin;

	/** A picture from the icon sheet and the color of the tile it sits on. */
	private record Icon(String glyph, int color) {
	}

	private static final Icon DEFAULT = new Icon("\uea06", 0xff6e7a8f);

	/** The icon for a button by what its label is translated from; null for none. */
	private static Icon icon(String key) {
		return switch (key) {
			case "menu.singleplayer" -> new Icon("\ueb00", 0xff34c759);
			case "menu.multiplayer" -> new Icon("\ueb01", 0xff0a84ff);
			case "menu.online" -> new Icon("\ueb02", 0xffaf52de);
			case "modmenu.title" -> new Icon("\ueb03", 0xffff9f0a);
			case "accounts" -> new Icon("\ueb04", 0xffff375f);
			case "menu.options" -> new Icon("\ueb05", 0xff7c8798);
			case "ias.add.microsoft" -> new Icon("\ueb06", 0xff34c759);
			case "ias.add.offline", "ias.accounts.offlineLogin" -> new Icon("\ueb09", 0xff7c8798);
			case "ias.accounts.add" -> new Icon("\ueb07", 0xff0a84ff);
			case "ias.accounts.login" -> new Icon("\ueb08", 0xff34c759);
			case "ias.accounts.edit" -> new Icon("\ueb0a", 0xffff9f0a);
			case "ias.accounts.delete", "ias.accounts.deleteAll", "ias.delete" -> new Icon("\ueb0b", 0xffff453a);
			case "ias.accounts.openImport" -> new Icon("\ueb0d", 0xff0a84ff);
			case "ias.accounts.bulkImport" -> new Icon("\ueb0e", 0xffaf52de);
			case "ias.accounts.checkUsernames" -> new Icon("\ueb0f", 0xff34c759);
			case "ias.accounts.checkHypixel" -> new Icon("\ueb10", 0xffff9f0a);
			case "ias.providers" -> new Icon("\ueb15", 0xffff9f0a);
			case "gui.back" -> new Icon("\ueb11", 0xff7c8798);
			default -> null;
		};
	}

	/** An icon on a small colored tile, like those in a phone's settings. */
	private static void chip(GuiGraphicsExtractor g, Icon icon, float x, float y, float size, float alpha) {
		MenuDraw.shape(g, x, y, size, size, size * 0.28F, false, IceUi.fade(icon.color, alpha));
		float glyph = size * 0.74F;
		MenuDraw.ICON.draw(g, icon.glyph, x + (size - MenuDraw.ICON.width(icon.glyph, glyph)) / 2, y + (size - glyph) / 2, glyph, IceUi.fade(-1, alpha));
	}

	public static boolean active() {
		return Config.instance.menuRestyle;
	}

	/** Draws one of Minecraft's widget sprites our way; false leaves it to Minecraft. */
	public static boolean sprite(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h, int color) {
		if (!active()) return false;
		if (sprite.getNamespace().equals("ias") && sprite.getPath().startsWith("button_")) {
			// The account switcher's button is a black picture; this is the same button in the menu's look, with the account's name where it is wide.
			boolean over = sprite.getPath().endsWith("focus"), wide = w > 2 * h;
			if (home && accounts != null) {
				tile(g, x, y, w, h, over ? 0x38ffffff : 0x1affffff, over ? 0x73ffffff : 0x14ffffff, 1);
				card(g, accounts, "accounts", "Accounts");
				return true;
			}
			if (wide) MenuDraw.shape(g, x, y, w, h, h / 2F, false, over ? 0xff4ba3f2 : BLUE);
			else box(g, x, y, w, h, over ? GLASS_OVER : GLASS, over ? 0x73ffffff : 0x1fffffff, 1);
			String label = Minecraft.getInstance().getUser().getName();
			float icon = h * 0.6F, size = h * 0.44F, text = MenuDraw.BOLD.width(label, size), gap = h * 0.2F;
			float start = x + (w - MenuDraw.ICON.width("\uea12", icon) - (wide ? gap + text : 0)) / 2;
			MenuDraw.ICON.draw(g, "\uea12", start, y + (h - icon) / 2, icon, -1);
			if (wide) MenuDraw.BOLD.draw(g, label, start + MenuDraw.ICON.width("\uea12", icon) + gap, y + (h - size) / 2, size, -1);
			return true;
		}
		if (row != null && sprite.getPath().startsWith("warning")) {
			MenuDraw.ICON.draw(g, "\ueb14", x + 1, y + 4, 8, 0xffffd60a);
			return true;
		}
		if (!sprite.getNamespace().equals("minecraft")) return false;
		graphics = g;
		float alpha = (color >>> 24) / 255F;
		if (home && sprite.getPath().startsWith("widget/button")) {
			boolean over = sprite.getPath().endsWith("highlighted"), off = sprite.getPath().endsWith("disabled");
			tile(g, x, y, w, h, over ? 0x38ffffff : off ? 0x0affffff : 0x1affffff, over ? 0x73ffffff : 0x14ffffff, alpha);
			return true;
		}
		if (sprite.getPath().startsWith("widget/slider") && !sprite.getPath().contains("handle")) {
			sliderX = x;
			sliderY = y;
		}
		switch (sprite.getPath()) {
			case "widget/button", "widget/slider" -> box(g, x, y, w, h, GLASS, 0x1fffffff, alpha);
			case "widget/button_highlighted", "widget/slider_highlighted" -> box(g, x, y, w, h, GLASS_OVER, 0x73ffffff, alpha);
			case "widget/button_disabled" -> box(g, x, y, w, h, GLASS, 0x0fffffff, alpha * 0.55F);
			case "widget/text_field" -> box(g, x, y, w, h, FIELD, 0x1fffffff, alpha);
			case "widget/text_field_highlighted" -> box(g, x, y, w, h, FIELD, BLUE, alpha);
			case "widget/slider_handle", "widget/slider_handle_highlighted" -> {
				boolean over = sprite.getPath().endsWith("highlighted");
				if (sliderY == y && sliderX <= x) {
					float filled = x + w - sliderX;
					MenuDraw.shape(g, sliderX, y, filled, h, Math.min(radius(h), filled / 2), false, IceUi.fade(BLUE & 0xffffff | (over ? 0xb3000000 : 0x80000000), alpha));
				} else MenuDraw.shape(g, x + 1.5F, y + 3, w - 3, h - 6, (w - 3) / 2F, false, IceUi.fade(over ? -1 : BLUE, alpha));
			}
			case "widget/checkbox", "widget/checkbox_highlighted" ->
				box(g, x, y, w, h, FIELD, sprite.getPath().endsWith("highlighted") ? BLUE : 0x33ffffff, alpha);
			case "widget/checkbox_selected", "widget/checkbox_selected_highlighted" -> {
				box(g, x, y, w, h, BLUE, sprite.getPath().endsWith("highlighted") ? -1 : BLUE, alpha);
				MenuDraw.ICON.draw(g, "\uea05", x + (w - MenuDraw.ICON.width("\uea05", h * 0.7F)) / 2, y + h * 0.15F, h * 0.7F, IceUi.fade(-1, alpha));
			}
			case "widget/tab", "widget/tab_highlighted" -> {
				int hover = sprite.getPath().endsWith("highlighted") ? 0x1fffffff : 0x0affffff;
				MenuDraw.shape(g, x + 1, y + 2, w - 2, h - 4, (h - 4) / 2F, false, IceUi.fade(hover, alpha));
			}
			case "widget/tab_selected", "widget/tab_selected_highlighted" ->
				MenuDraw.shape(g, x + 1, y + 2, w - 2, h - 4, (h - 4) / 2F, false, IceUi.fade(BLUE & 0xffffff | 0x80000000, alpha));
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
		if (home && key(message).equals("menu.quit") && inWindow(widget.getX(), widget.getY())) {
			float size = widget.getHeight() * 0.5F;
			if (widget.isHovered()) MenuDraw.shape(g, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), widget.getHeight() / 2F, false, IceUi.fade(0xffe5484d, widget.getAlpha()));
			MenuDraw.ICON.draw(g, "\uea1e", widget.getX() + (widget.getWidth() - MenuDraw.ICON.width("\uea1e", size)) / 2, widget.getY() + (widget.getHeight() - size) / 2, size, IceUi.fade(-1, widget.getAlpha()));
			return true;
		}
		if (plain != null && home && widget.getWidth() > 60 && inWindow(widget.getX(), widget.getY())) {
			card(g, widget, key(message), plain.text);
			return true;
		}
		float size = Math.min(9, widget.getHeight() * 0.45F), room = widget.getWidth() - 2 * margin;
		if (plain == null || MenuDraw.MEDIUM.width(plain.text, size) > room) return false;
		String text = plain.text;
		Icon icon = accountPage() ? icon(key(message)) : null;
		float chip = icon == null ? 0 : Math.min(12, widget.getHeight() - 8), gap = icon == null ? 0 : 5, width = MenuDraw.MEDIUM.width(text, size);
		if (chip + gap + width > room) chip = gap = 0;
		float x = widget.getX() + (widget.getWidth() - width - chip - gap) / 2;
		if (chip > 0) chip(g, icon, x, widget.getY() + (widget.getHeight() - chip) / 2, chip, widget.getAlpha() * (widget.active ? 1 : 0.35F));
		x += chip + gap;
		int color = IceUi.fade(!widget.active ? 0xff8e8e96 : plain.color == null ? -1 : plain.color.getValue() | 0xff000000, widget.getAlpha());
		MenuDraw.MEDIUM.draw(g, text, x,
			widget.getY() + (widget.getHeight() - size) / 2, size, color);
		return true;
	}

	private static String key(Component message) {
		return message.getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
	}

	private static boolean inWindow(int x, int y) {
		return x >= left && x < right && y >= top && y < bottom;
	}

	private static void tile(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int edge, float alpha) {
		float r = w <= h ? h / 2F : Math.min(IceUi.cardRadius() * 0.55F * scale, h / 2F);
		MenuDraw.shape(g, x, y, w, h, r, false, IceUi.fade(fill, alpha));
		MenuDraw.shape(g, x, y, w, h, r, true, IceUi.fade(edge, alpha));
	}

	/** A home page button's icon and name: side by side, or the name under the icon on the tall ones. */
	private static void card(GuiGraphicsExtractor g, AbstractWidget widget, String key, String text) {
		float opacity = widget.getAlpha() * (widget.active ? 1 : 0.4F), h = widget.getHeight();
		boolean tall = h > 30 * scale;
		float pad = (tall ? 6 : 4) * scale, chip = tall ? 16 * scale : h - 2 * pad, x = widget.getX() + pad, y = widget.getY() + pad;
		Icon icon = icon(key);
		chip(g, icon == null ? DEFAULT : icon, x, y, chip, opacity);
		MenuDraw.Face face = tall ? MenuDraw.BOLD : MenuDraw.MEDIUM;
		float textX = tall ? x : x + chip + 5 * scale, size = (tall ? 8.5F : 7.5F) * scale;
		size *= Math.min(1, (widget.getRight() - pad - textX) / face.width(text, size));
		String count = !tall ? "" : key.equals("menu.singleplayer") ? worlds : servers;
		MenuDraw.MEDIUM.draw(g, count, widget.getRight() - pad - MenuDraw.MEDIUM.width(count, 6.5F * scale), y + (chip - 6.5F * scale) / 2, 6.5F * scale, IceUi.fade(0x99e4ecf7, opacity));
		face.draw(g, text, textX, tall ? widget.getBottom() - pad - size : widget.getY() + (h - size) / 2, size, IceUi.fade(-1, opacity));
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

	private static boolean says(FormattedCharSequence text, String name) {
		StringBuilder plain = new StringBuilder();
		text.accept((index, style, codepoint) -> {
			plain.appendCodePoint(codepoint);
			return true;
		});
		return plain.indexOf(name) >= 0;
	}

	/** Text in a row of one of Minecraft's lists, in the menu's font; false leaves it to Minecraft, as for text in several colors. */
	public static boolean listText(GuiGraphicsExtractor g, FormattedCharSequence text, int x, int y, int color) {
		if (g == page && inWindow(x, y) && says(text, Privacy.hide(Minecraft.getInstance().getUser().getName()))) return true;
		if (row != null && rowText(g, text, x, y, color)) return true;
		if (!inList && !home && !accountPage() || !active() || ARGB.alpha(color) == 0) return false;
		Plain plain = plain(text, MenuDraw.MEDIUM);
		if (plain == null) return false;
		if (home && y >= g.guiHeight() - 24) {
			// The version, copyright and modpack lines: small and grey, the right ones still ending at the edge.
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

	/** The loading bar as a thin blue track; false leaves it to Minecraft. */
	public static boolean loadingBar(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float progress, float alpha) {
		if (!active()) return false;
		int a = Math.round(alpha * 255), middle = (y0 + y1) / 2;
		g.fill(x0, middle - 1, x1, middle + 1, ARGB.color(a / 5, 255, 255, 255));
		g.fill(x0, middle - 1, x0 + Math.round((x1 - x0) * progress), middle + 1, ARGB.color(a, BLUE));
		return true;
	}

	/** The row picked in one of Minecraft's lists. */
	public static boolean selection(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused) {
		if (!active()) return false;
		MenuDraw.shape(g, x, y, w, h, 8, false, 0x1fffffff);
		MenuDraw.shape(g, x, y, w, h, 8, true, focused ? BLUE : 0x40ffffff);
		return true;
	}

	/** The line under a screen's header or above its footer. */
	public static boolean separator(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w) {
		if (!active() || !texture.getNamespace().equals("minecraft") || !texture.getPath().endsWith("_separator.png")) return false;
		if (texture.getPath().endsWith("header_separator.png")) y++;
		if (!accountPage()) g.fill(x, y, x + w, y + 1, 0x1affffff);
		return true;
	}

	/** Darkens what is behind a screen a little; the blur behind it stays. */
	public static boolean background(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (!active()) return false;
		g.fill(x, y, x + w, y + h, 0x4d05070c);
		return true;
	}

	/** Puts the title screen's buttons, those of other mods included, into one window with the account on top. */
	private static void window(GuiGraphicsExtractor g, Screen screen) {
		int middle = screen.width / 2, reach = Math.max(130, Math.round(125 * scale));
		List<AbstractWidget> small = new ArrayList<>(), tiles = new ArrayList<>(), rest = new ArrayList<>();
		AbstractWidget quit = null;
		accounts = null;
		for (var child : screen.children()) {
			// The copyright line at the bottom is lower than a button.
			if (!(child instanceof AbstractWidget widget) || !widget.isVisible()) continue;
			if (switcher(widget)) {
				accounts = widget;
				continue;
			}
			if (widget.getHeight() < 16 || widget.getX() < middle - reach || widget.getRight() > middle + reach) continue;
			String key = key(widget.getMessage());
			// Both are in Options as well.
			if (key.equals("options.language") || key.equals("options.accessibility")) widget.setVisible(false);
			else if (key.equals("menu.quit")) quit = widget;
			else if (widget.getWidth() <= 20 && small.size() < 4) small.add(widget);
			else if (key.equals("menu.singleplayer") || key.equals("menu.multiplayer")) tiles.add(widget);
			else rest.add(widget);
		}
		if (tiles.isEmpty() && rest.isEmpty()) return;
		Comparator<AbstractWidget> order = Comparator.comparingInt(AbstractWidget::getY).thenComparingInt(AbstractWidget::getX);
		tiles.sort(order);
		rest.sort(order);
		if (accounts != null) rest.add(Math.max(0, rest.size() - 1), accounts);
		int rows = (rest.size() + 1) / 2, units = HEADER + (tiles.isEmpty() ? 0 : 45) + rows * 24 + 6;
		scale = Math.clamp((screen.height - 40F) / units, 0.8F, 1);
		int pad = px(11), gap = px(5), half = px(103);
		left = middle - half;
		right = middle + half;
		top = Math.max(4, (screen.height - px(units)) / 2);
		int y = top + px(HEADER);
		if (!tiles.isEmpty()) y = row(tiles, y, px(40), pad, gap);
		// With an odd number the first one gets a whole row, so Options keeps its corner.
		int first = rest.size() % 2;
		if (first == 1) y = row(rest.subList(0, 1), y, px(19), pad, gap);
		for (int i = first; i < rest.size(); i += 2) y = row(rest.subList(i, i + 2), y, px(19), pad, gap);
		bottom = y - gap + px(11);
		int free = right - pad;
		if (quit != null) {
			free -= px(16);
			quit.setRectangle(px(16), px(16), free, top + px(16));
			free -= px(6);
		}
		for (AbstractWidget widget : small) {
			free -= 20;
			widget.setPosition(free, top + px(24) - 10);
			free -= 4;
		}
		page = g;

		float alpha = (tiles.isEmpty() ? rest : tiles).getFirst().getAlpha(), r = IceUi.windowRadius() * 0.7F * scale;
		int w = right - left, h = bottom - top;
		MenuDraw.shadow(g, left, top, w, h, r, 18, IceUi.fade(0x59000000, alpha));
		MenuDraw.glass(g, left, top, w, h, r, 0x8c0b1424, alpha);
		MenuDraw.shape(g, left, top, w, h, r, true, IceUi.fade(0x2effffff, alpha));
		Minecraft minecraft = Minecraft.getInstance();
		String name = minecraft.getUser().getName();
		int face = px(26), x = left + pad + face + px(8);
		g.blit(MenuDraw.AVATAR, face(minecraft, name).body().texturePath(), left + pad, top + pad, 0, 0, face, face, face, face, IceUi.fade(-1, alpha));
		LocalDateTime now = LocalDateTime.now();
		int hour = now.getHour();
		String greeting = hour < 5 || hour >= 21 ? "Good night, " : hour < 12 ? "Good morning, " : hour < 17 ? "Good afternoon, " : "Good evening, ";
		float room = free - x;
		header(g, MenuDraw.MEDIUM, "Hello!", x, 11, 7, room, 0xffa9d3ff, alpha);
		header(g, MenuDraw.BOLD, greeting + name, x, 19, 10.5F, room, -1, alpha);
		header(g, MenuDraw.MEDIUM, now.format(DateTimeFormatter.ofPattern("EEEE, MMM d \u00b7 h:mm a", Locale.ENGLISH)), x, 31.5F, 6.5F, room, 0xa6e4ecf7, alpha);
		if (screen != counted) count(minecraft, screen);
	}

	private static void header(GuiGraphicsExtractor g, MenuDraw.Face face, String text, float x, float y, float size, float room, int color, float alpha) {
		float fit = size * scale * Math.min(1, room / face.width(text, size * scale));
		face.draw(g, text, x, top + (y + size / 2) * scale - fit / 2, fit, IceUi.fade(color, alpha));
	}

	/** How many worlds and servers there are, once each time the page opens. */
	private static void count(Minecraft minecraft, Screen screen) {
		counted = screen;
		File[] saves = minecraft.getLevelSource().getBaseDir().toFile().listFiles(file -> new File(file, "level.dat").isFile());
		ServerList list = new ServerList(minecraft);
		list.load();
		worlds = amount(saves == null ? 0 : saves.length, "world");
		servers = amount(list.size(), "server");
	}

	private static String amount(int count, String of) {
		return count == 0 ? "" : count + " " + of + (count == 1 ? "" : "s");
	}

	/** The account switcher draws its own windows, buttons and rows, so they are recognized by the class of the screen. */
	private static final String SWITCHER = "ru.vidtu.ias.screen.";
	/** The row of its list being drawn: where it is, and whether its name was drawn yet. */
	private static LayoutElement row;
	private static boolean named;
	/** How far a row's own text and tooltips move, to make room for the bigger face. */
	public static final int ROW_X = 18, ROW_Y = 6;
	private static final int ROW = 26;

	public static boolean accountPage() {
		Screen screen = Minecraft.getInstance().gui.screen();
		return active() && screen != null && screen.getClass().getName().startsWith(SWITCHER);
	}

	/** How high a row of this list should be, or 0 to leave it. */
	public static int rowHeight(Object list) {
		return active() && list.getClass().getName().startsWith(SWITCHER) ? ROW : 0;
	}

	/** Starts one of the switcher's rows; false for any other list. */
	public static boolean startRow(GuiGraphicsExtractor g, LayoutElement entry, boolean over) {
		if (!active() || !entry.getClass().getName().startsWith(SWITCHER)) return false;
		row = entry;
		named = false;
		MenuDraw.shape(g, entry.getX(), entry.getY() + 1, entry.getWidth(), ROW - 2, 8, false, over ? 0x24ffffff : 0x12ffffff);
		return true;
	}

	public static void endRow() {
		row = null;
	}

	/** The face in one of the switcher's rows, bigger and round. */
	public static boolean face(GuiGraphicsExtractor g, PlayerSkin skin) {
		if (row == null) return false;
		g.blit(MenuDraw.AVATAR, skin.body().texturePath(), row.getX() + 6 - ROW_X, row.getY() + 4 - ROW_Y, 0, 0, 18, 18, 18, 18, -1);
		return true;
	}

	/** The name in a row, with a mark on the account in use, then the small signs behind it. */
	private static boolean rowText(GuiGraphicsExtractor g, FormattedCharSequence text, int x, int y, int color) {
		StringBuilder plain = new StringBuilder();
		text.accept((index, style, codepoint) -> {
			plain.appendCodePoint(codepoint);
			return true;
		});
		String string = plain.toString();
		if (!named && MenuDraw.MEDIUM.covers(string) && string.length() > 1) {
			named = true;
			MenuDraw.MEDIUM.draw(g, string, x + 2, y - 0.5F, 9, -1);
			if ((color & 0xffffff) != 0xffffff) {
				float width = MenuDraw.MEDIUM.width("In use", 7) + 12, left = row.getX() + row.getWidth() - ROW_X - width - 7;
				MenuDraw.shape(g, left, row.getY() + 7 - ROW_Y, width, 12, 6, false, 0x4034c759);
				MenuDraw.MEDIUM.draw(g, "In use", left + 6, row.getY() + 9.5F - ROW_Y, 7, 0xff6ee38c);
			}
			return true;
		}
		String icon = string.length() != 1 ? null : switch (color & 0xffffff) {
			case 0x00ff00 -> "\uea05";
			case 0xff4040 -> "\uea1e";
			default -> null;
		};
		if (icon == null) return false;
		MenuDraw.ICON.draw(g, icon, x + 2, y, 8, icon.equals("\uea05") ? 0xff34c759 : 0xffff453a);
		return true;
	}

	/** Other mods' buttons that paint themselves: those in the switcher's windows, and the proxy manager's. */
	public static boolean button(GuiGraphicsExtractor g, AbstractWidget widget) {
		if (!active()) return false;
		String type = widget.getClass().getName();
		boolean popup = type.equals(SWITCHER + "PopupButton");
		if (!popup && !type.endsWith(".vproxymanager.ui.BlackProxyButton")) return false;
		boolean over = widget.active && (widget.isHovered() || widget.isFocused());
		box(g, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), over ? GLASS_OVER : popup ? 0x1affffff : GLASS, over ? 0x73ffffff : 0x1fffffff, widget.active ? 1 : 0.5F);
		graphics = g;
		if (!label(widget, widget.getMessage(), 2)) g.centeredText(Minecraft.getInstance().font, widget.getMessage(), widget.getX() + widget.getWidth() / 2, widget.getY() + (widget.getHeight() - 8) / 2, -1);
		return true;
	}

	/** The switcher's windows and text boxes, which it fills by hand: one shape each, and nothing for their edges. */
	public static boolean fill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		if (color != 0xf8202030 && color != 0xff000000 && color != -1 || !accountPage()) return false;
		int w = x1 - x0, h = y1 - y0;
		if (color == 0xf8202030) {
			if (w == 1 || h == 1) return true;
			MenuDraw.shadow(g, x0 - 4, y0 - 4, w + 8, h + 8, 14, 20, 0x80000000);
			MenuDraw.shape(g, x0 - 4, y0 - 4, w + 8, h + 8, 14, false, 0xf5131c2e);
			MenuDraw.shape(g, x0 - 4, y0 - 4, w + 8, h + 8, 14, true, 0x2effffff);
			return true;
		}
		if (color == -1) return w == 1 || h == 1;
		if (h < 12) return false;
		box(g, x0, y0, w, h, FIELD, 0x33ffffff, 1);
		return true;
	}

	/** Centered text on the switcher's pages, in the middle by the menu font's own width. */
	public static boolean centered(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
		if (!accountPage() || row != null) return false;
		Plain plain = plain(text.getVisualOrderText(), MenuDraw.BOLD);
		if (plain == null) return false;
		MenuDraw.BOLD.draw(g, plain.text, x - MenuDraw.BOLD.width(plain.text, 8.5F) / 2, y + 0.25F, 8.5F, plain.color == null ? color : color & 0xff000000 | plain.color.getValue());
		return true;
	}

	/** Glass behind the switcher's list and behind the buttons under it. */
	private static void accountPanels(GuiGraphicsExtractor g, Screen screen) {
		AbstractSelectionList<?> list = null;
		for (var child : screen.children()) if (child instanceof AbstractSelectionList<?> found) list = found;
		if (list == null) return;
		int middle = screen.width / 2, x0 = middle, x1 = middle, y0 = screen.height, y1 = 0;
		for (var child : screen.children()) {
			if (!(child instanceof AbstractWidget widget) || widget == list || widget.getY() < list.getBottom() || widget.getX() < middle - 200 || widget.getRight() > middle + 200) continue;
			x0 = Math.min(x0, widget.getX());
			x1 = Math.max(x1, widget.getRight());
			y0 = Math.min(y0, widget.getY());
			y1 = Math.max(y1, widget.getBottom());
		}
		int reach = list.getRowWidth() / 2 + 14;
		panel(g, middle - reach, list.getY() - 3, 2 * reach, list.getHeight() - 1);
		if (y1 > 0) panel(g, x0 - 6, y0 - 5, x1 - x0 + 12, Math.min(y1 + 5, screen.height - 1) - y0 + 5);
	}

	private static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		MenuDraw.shape(g, x, y, w, h, 12, false, 0x660b1424);
		MenuDraw.shape(g, x, y, w, h, 12, true, 0x1fffffff);
	}

	private static boolean switcher(AbstractWidget widget) {
		return widget.getMessage().getString().equals("In-Game Account Switcher");
	}

	/** Puts the account switcher's button at the top left of the server list with the account's name on it, in place of its text over the title. */
	private static void servers(GuiGraphicsExtractor g, Screen screen) {
		for (var child : screen.children()) {
			if (!(child instanceof AbstractWidget widget) || !switcher(widget)) continue;
			widget.setRectangle(34 + (int) MenuDraw.BOLD.width(Minecraft.getInstance().getUser().getName(), 8.8F), 20, 8, 6);
			page = g;
			left = top = 0;
			right = screen.width;
			bottom = 32;
		}
	}

	private static int px(float units) {
		return Math.round(units * scale);
	}

	/** Spreads the buttons over a row of the window; returns where the next row starts. */
	private static int row(List<AbstractWidget> row, int y, int height, int pad, int gap) {
		int room = right - left - 2 * pad, width = (room - (row.size() - 1) * gap) / row.size();
		for (int i = 0; i < row.size(); i++) row.get(i).setRectangle(width, height, left + pad + i * (width + gap), y);
		return y + height + gap;
	}

	/** The account's skin, looked up off the game's thread, which would freeze while Mojang doesn't answer; the default one until then. */
	private static PlayerSkin face(Minecraft minecraft, String name) {
		if (!name.equals(skinOf)) {
			skinOf = name;
			skin = CompletableFuture.supplyAsync(minecraft::getGameProfile).thenCompose(minecraft.getSkinManager()::get).exceptionally(e -> Optional.empty());
		}
		UUID id = minecraft.getUser().getProfileId();
		return Privacy.skin(id, skin.getNow(Optional.empty()).orElseGet(() -> DefaultPlayerSkin.get(id)));
	}

	/** The living background in place of the panorama: sharp on the title screen, blurred behind Minecraft's other menus. */
	public static boolean panorama(GuiGraphicsExtractor g, Screen screen) {
		if (!Config.instance.homeScreen) return false;
		boolean title = screen instanceof TitleScreen;
		Minecraft minecraft = Minecraft.getInstance();
		var window = minecraft.getWindow();
		// Blurred here: Minecraft only blurs what was drawn before the layer its panorama is in.
		Scene.draw(g, (float) minecraft.mouseHandler.getScaledXPos(window), (float) minecraft.mouseHandler.getScaledYPos(window), title ? (float) Config.instance.menuBlur : 7, !title);
		if (title) window(g, screen);
		else if (screen instanceof JoinMultiplayerScreen) servers(g, screen);
		else if (active() && screen.getClass().getName().equals(SWITCHER + "AccountScreen")) accountPanels(g, screen);
		return true;
	}

	private static float radius(float h) {
		return Math.min(IceUi.cardRadius() / 2F, h * 0.4F);
	}

	private static void box(GuiGraphicsExtractor g, float x, float y, float w, float h, int fill, int edge, float alpha) {
		float r = radius(h);
		MenuDraw.shape(g, x, y, w, h, r, false, IceUi.fade(fill, alpha));
		MenuDraw.shape(g, x, y, w, h, r, true, IceUi.fade(edge, alpha));
	}
}
