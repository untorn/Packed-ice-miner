package dev.icebreaker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import java.time.LocalTime;
import java.util.Objects;

/** Minecraft's own buttons, sliders, fields, tabs and lists, drawn in the style of the menu. */
public final class MenuSkin {
	private MenuSkin() {
	}

	/** The graphics the last widget sprite went to, for the label that follows it; used once, so a label never gets an old frame's. */
	private static GuiGraphicsExtractor graphics;

	/** Set while one of Minecraft's lists draws its rows, a text box its text, or the title screen draws. */
	public static boolean inList;

	public static boolean active() {
		return Config.instance.menuRestyle;
	}

	/** Draws one of Minecraft's widget sprites our way; false leaves it to Minecraft. */
	public static boolean sprite(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h, int color) {
		if (!active() || !sprite.getNamespace().equals("minecraft")) return false;
		graphics = g;
		float alpha = (color >>> 24) / 255F;
		int accent = IceUi.accent(), back = IceUi.background();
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
		int color = IceUi.fade(!widget.active ? 0xff8e8e96 : plain.color == null ? -1 : plain.color.getValue() | 0xff000000, widget.getAlpha());
		MenuDraw.MEDIUM.draw(g, text, widget.getX() + (widget.getWidth() - MenuDraw.MEDIUM.width(text, size)) / 2,
			widget.getY() + (widget.getHeight() - size) / 2, size, color);
		return true;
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
		if (!inList || !active() || ARGB.alpha(color) == 0) return false;
		Plain plain = plain(text, MenuDraw.MEDIUM);
		if (plain == null) return false;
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

	/** The mod's name and a greeting in place of the Minecraft logo; false leaves it to Minecraft. */
	public static boolean logo(GuiGraphicsExtractor g, int width, float alpha) {
		if (!Config.instance.homeScreen) return false;
		int hour = LocalTime.now().getHour();
		String name = "Packed Ice Miner", greeting = (hour < 5 || hour >= 18 ? "Good evening, " : hour < 12 ? "Good morning, " : "Good afternoon, ")
			+ Minecraft.getInstance().getUser().getName();
		float x = (width - 34 - MenuDraw.BOLD.width(name, 24)) / 2;
		IceUi.logo(g, x, 32, 28, alpha);
		MenuDraw.BOLD.draw(g, name, x + 34, 34, 24, IceUi.fade(-1, alpha));
		MenuDraw.MEDIUM.draw(g, greeting, (width - MenuDraw.MEDIUM.width(greeting, 10)) / 2, 66, 10, IceUi.fade(0xffc9d3e6, alpha));
		return true;
	}

	/** The frozen lake in place of the panorama: sharp on the title screen, blurred behind Minecraft's other menus. */
	public static boolean panorama(GuiGraphicsExtractor g, boolean title) {
		if (!Config.instance.homeScreen) return false;
		Minecraft minecraft = Minecraft.getInstance();
		var window = minecraft.getWindow();
		// Blurred here: Minecraft only blurs what was drawn before the layer its panorama is in.
		Scene.draw(g, (int) minecraft.mouseHandler.getScaledXPos(window), (int) minecraft.mouseHandler.getScaledYPos(window), title ? (float) Config.instance.menuBlur : 7, !title);
		return true;
	}

	private static void box(GuiGraphicsExtractor g, float x, float y, float w, float h, int fill, int edge, float alpha) {
		float r = Math.min(6, h / 2);
		MenuDraw.shape(g, x, y, w, h, r, false, IceUi.fade(fill & 0xffffff | 0xd9000000, alpha));
		MenuDraw.shape(g, x, y, w, h, r, true, IceUi.fade(edge, alpha));
	}
}
