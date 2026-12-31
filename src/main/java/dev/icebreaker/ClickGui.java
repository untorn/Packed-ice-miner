package dev.icebreaker;

import static dev.icebreaker.IceUi.*;
import static dev.icebreaker.MenuDraw.*;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.lwjgl.glfw.GLFW;

public class ClickGui extends Screen {
	private static final String[] MODES = Config.MODES;
	private static final String[] STYLES = Config.STYLES;
	private static final String[] HINTS = {
		"Open Block Rules to choose what to mine or protect.",
		"Hold sprint to fly twice as fast. Scroll while flying changes speed.",
		"Rotate Camera on: the mouse moves only the camera and the miner keeps working. Arrow keys turn the other view.",
		"Prefers level ground. No Drops rules out lower routes. Move to cancel.",
		"Extras show matching blocks where the schematic expects air. Range only affects highlights, animals and items.",
		"Never wins over all other rules.",
		"Drag the preview in Move HUD. Reset Position restores automatic placement.",
		"Glide slides the outline between blocks. Corner Length only affects the Corners style.",
		"Bigger On Big Falls makes the wave grow with the height you fell.",
		"The ribbon fades out close to you, so it stays out of your view.",
		"Around fills the air near you. Attack bursts when you hit something.",
		"Swing Ticks: 6 is vanilla, lower is faster. Only changes how it looks.",
		"Effects covers blindness, darkness and nausea.",
		"Circle fills up as your attack recharges.",
		"Only changes what you see. The server keeps its own time and weather.",
		"Shows in third person, FreeLook and Freecam.",
		"The player must be close enough for the server to show them. Your own body stays where it is.",
		"Hidden things still work. Hiding redstone also skips its chunk updates.",
		"Turn off for the classic menu and notifications. Your theme colors stay the same.",
		"Only you see the change. Without a name in Skin Of, players look like Steve.",
		"Hold the Move Item: right click places the outline, scrolling moves it 1 block where you look.",
		"Replaces the game's name tags. Only shows what the server sends you.",
		"Tracers are lines from the middle of your screen.",
		"Every kind has its own color. Lower the range if it costs FPS.",
		"Flashes red when your target gets hurt.",
		"Green hits something alive. Minecraft adds random spread, so it can land a block or two off.",
		"Only My Kills: things that die within 6 seconds of your hit.",
		"They stay around you and out of blocks.",
		"Shows in third person, FreeLook and Freecam. Hidden while you wear an elytra.",
		"Dropped items lie flat on the ground and tumble while they fall.",
		"Hold right click. 1 tick places 20 a second, 4 is the normal speed. Some servers don't allow it.",
		"Select Order reads your orders and lets you pick one. Order Drop empties it, Esc stops it."
	};
	private static final int[] COLORS = {0xC8A9FF, 0xFFB993, 0xFF7272, 0xFF9975, 0xA7DCFF, 0xF9DB64, 0x6DE4A8, 0x72CCFF, 0xFF91DA, 0xFFF8F0};


	private static final String[] NAMES = {"Ice Miner", "Freecam", "FreeLook", "Auto Walk", "Render", "Block Rules", "HUD",
		"Block Outline", "Jump Circle", "Trails", "Particles", "Hand View", "No Render", "Crosshair", "Ambience", "China Hat", "Spectate", "Farm Mode", "iOS Look", "Privacy", "Build Outline",
		"Name Tags", "ESP", "Storage ESP", "Target Effect", "Flight Paths", "Kill Effect", "Fireflies", "Wings", "Item Physics", "Fast Place", "Order Drop"};
	private static final String[] DESC = {
		"Break eligible blocks within vanilla reach.", "Explore with a detached camera.",
		"Look around without turning your player.", "Walk to reachable schematic targets.",
		"Highlight extras, blocks and entities.", "Choose what to mine, protect or highlight.",
		"Position and customize mining statistics.",
		"Animated outline on the block you look at.", "Waves across the ground when you jump or land.",
		"A ribbon that follows behind you.", "Stars, hearts and sparkles around you.",
		"Resize, tilt and move your held items.", "Hide fire, fog, shakes and overlays.",
		"Replace the crosshair with your own.", "Change time, weather, sky and fog.",
		"A glowing cone hat for your player.", "Watch the world from another player.",
		"Hide TNT, items and particles for more FPS.", "Liquid Glass menu and Dynamic Island alerts.",
		"Hide names, skins and armor trims on your screen.",
		"See where a build of any size will fit.",
		"Names with health, armor and held items.", "See players, mobs and items through walls.",
		"See chests, shulkers and spawners through walls.", "Lights circle what you are fighting.",
		"See where pearls and arrows will land.", "Sparks when something dies.",
		"Small lights that wander around you.", "Glowing wings on your back.",
		"Dropped items lie on the ground.",
		"Place blocks and XP bottles faster.",
		"Drop the items your orders collected."
	};
	private static final String[] CATEGORIES = {"Ice Miner", "Modules", "Movement", "Render", "Visuals", "Themes", "Settings"};
	private static final String[] ABOUT = {"Mine extras, follow schematics and track your progress.", "Every module in one place.",
		"Move the camera away from your player.", "See what matters and hide the rest.", "Cosmetic effects for you and the world.",
		"Choose the colors of your menu.", "Menu, keybinds and profiles."};
	private static final int IOS = 18, PRIVACY = 19, BUILD = 20;
	private static final int TAGS = BUILD + 1, ESP = BUILD + 2, STORAGE = BUILD + 3, TARGET = BUILD + 4, FLIGHT = BUILD + 5, KILL = BUILD + 6, FLIES = BUILD + 7,
		WINGS = BUILD + 8, ITEMS = BUILD + 9, FAST = BUILD + 10, DROPS = BUILD + 11;
	/** Modules on each tab; the Modules tab shows all of them. */
	private static final int[][] GROUPS = {{0, 5, 3, 4, 6, 20, FAST, DROPS}, {}, {1, 2, 16}, {TAGS, ESP, STORAGE, 17, 12, 19},
		{7, 8, 9, 10, 11, 13, 14, 15, TARGET, FLIGHT, KILL, FLIES, WINGS, ITEMS, 18}};
	private static final int MINER = 0, ALL = 1, THEME_TAB = 5, SETTINGS = 6, SEARCH = 7;
	private static final int GRID_ROWS = 6;
	private static final String[] DECOR = {"gingerbread", "tree", "candycane", "igloo"};
	private static final String[] ICONS = {"\uea1f", "\uea0e", "\uea0f", "\uea1d", "\uea1c", "\uea19", "\uea14", "\uea17"};
	private static final String[] APP_ICONS = {"\uea1f", "\uea0f", "\uea1d", "\uea18", "\uea17", "\uea05", "\uea06", "\uea11", "\uea1a",
		"\uea10", "\uea19", "\uea03", "\uea1e", "\uea13", "\uea1c", "\uea1b", "\uea12", "\uea14", "", "\ueb10", "\ueb00",
		"\ueb30", "\ueb31", "\ueb32", "\ueb33", "\uea07", "\ueb34", "\ueb35", "\ueb36", "\ueb37", "\ueb38", "\ueb39"};
	private static final int[] APP_COLORS = {0x0A84FF, 0x5E5CE6, 0x30B0C7, 0x30C050, 0xFF9500, 0xFF453A, 0xAF52DE, 0xFF375F, 0x00B8A9,
		0x32ADE6, 0xF5B800, 0xA2845E, 0xE0382E, 0x30C050, 0x5E5CE6, 0xFF7A1A, 0x0A84FF, 0x7C7C84, 0x3A3A3C, 0x34A853, 0x1E9BD7,
		0x0A84FF, 0xFF453A, 0xD98A2B, 0xFF375F, 0x30B0C7, 0x8E44EC, 0x7DB700, 0x32ADE6, 0xA2845E, 0xFF9500, 0x30C050};
	private record Region(float x, float y, float w, float h, int button, Runnable action) {
		boolean contains(float mx, float my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}
	private interface Setting {
		String label();
	}
	private record Choice(String label, String[] options, IntSupplier value, IntConsumer update) implements Setting {
		/** Whether the options fit next to each other instead of cycling. */
		boolean fits() {
			for (String option : options) {
				if (BOLD.width(option, 12) + 6 > 208F / options.length) return false;
			}
			return true;
		}
	}
	private record Action(String label, Supplier<String> value, Runnable action) implements Setting {}
	private record Toggle(String label, BooleanSupplier state, Runnable action) implements Setting {}
	private record ColorButton(String label, IntSupplier color, IntConsumer update) implements Setting {}
	private record TextField(String label, Supplier<String> value, Consumer<String> update, boolean numbers) implements Setting {
		TextField(String label, Supplier<String> value, Consumer<String> update) {
			this(label, value, update, false);
		}
	}
	private record Keybind(String label, KeyMapping mapping) implements Setting {}
	private final List<Region> regions = new ArrayList<>();
	private final Map<String, Float> eases = new HashMap<>(), speeds = new HashMap<>();
	private int railLabel, pickDrag;
	private boolean options;
	private ColorButton picker;
	private final float[] hsb = new float[3];
	private final List<List<Setting>> modules = new ArrayList<>();
	Config config = Config.instance;
	private final List<List<Setting>> general = new ArrayList<>();
	private long lastTickSound;
	private long frame, transitionStarted, entranceStarted, resetUntil, pasteUntil, noteUntil;
	private String note = "";
	private float unit, ox, oy, mx, my, dt, opacity, transitionFrom, dragTrack, popHeight;
	float alpha, paneX;
	/** Where the menu was closed; it opens there again. */
	private static int category, moduleRow, page = -1;
	private int theme, faint = -9276551;
	int accent, background, muted = MUTED;
	private boolean closing, searching, selectAll;
	private Slider slider, hovered;
	private String query = "";
	private KeyMapping listening;
	private TextField typing;
	BlockEditor editor;
	/** Current text and the one it replaced, per place on screen. */
	private final Map<String, String[]> words = new HashMap<>();
	private float clipTop = -1000, clipBottom = 1000, gradientAngle;
	private long[] typedAt = {};
	private String typed = "";
	private String railText = "", footerText = "";
	private int footerColor;
	private int rail, wipeFrom = -1;
	private long wipeStarted;
	private Hud.Notification previousNotice = Hud.latest();

	void sound(String name, float pitch) {
		if (config.menuSounds) {
			SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("packed-ice-miner", "menu." + name));
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, (float)config.menuVolume * 0.65F));
		}
	}

	private void toggle(Toggle setting) {
		setting.action.run();
		sound("boolean_value", setting.state.getAsBoolean() ? 1.08F : 0.92F);
	}

	/** What a click on the module's card does, for its key. */
	static void toggleModule(String name) {
		int index = List.of(Config.MODULES).indexOf(name);
		Toggle module = (Toggle) new ClickGui().settings(index).getFirst();
		module.action.run();
		Config.save();
		boolean on = module.state.getAsBoolean();
		Hud.notify(NAMES[index] + (on ? " on" : " off"), on ? Hud.ON : Hud.OFF);
	}

	public ClickGui() {
		super(Component.literal("Ice Miner"));
	}

	@Override
	protected void init() {
		if (modules.isEmpty()) {
			buildSettings();
			selectPage(page);
			frame = transitionStarted = entranceStarted = System.nanoTime();
			eases.put("open", 0F);
			sound("guiopen", 1);
		}
	}

	/** Sliders copy their value when built, so they are rebuilt after a pasted config. */
	private void buildSettings() {
		config = Config.instance;
		modules.clear();
		for (int i = 0; i < NAMES.length; i++) {
			List<Setting> rows = settings(i);
			KeyMapping key = PackedIceMiner.MODULE_KEYS.get(Config.MODULES[i]);
			if (key != null) rows.add(new Keybind(NAMES[i] + " Key", key));
			modules.add(rows);
		}
		general.clear();
		general.add(List.of(
			new Toggle("Menu Sounds", () -> config.menuSounds, () -> config.menuSounds = !config.menuSounds),
			new Slider("Sound Volume", 0, 1, 0.05, config.menuVolume, v -> config.menuVolume = v),
			new Slider("Menu Scale", 0.5, 1.5, 0.05, config.menuScale, v -> config.menuScale = v),
			new Toggle("Holiday Effects", () -> config.menuSnow, () -> config.menuSnow = !config.menuSnow),
			new Action("Theme", () -> THEMES[theme], () -> category(THEME_TAB)),
			new Toggle("Notifications", () -> config.notifications, () -> config.notifications = !config.notifications),
			new Action("HUD Layout", () -> "Edit", this::moveHud),
			new Toggle("Auto Update", () -> config.autoUpdate, Updater::toggle),
			new Toggle("Update Messages", () -> config.updateMessages, () -> config.updateMessages = !config.updateMessages),
			new Action("Reset All Settings", () -> frame < resetUntil ? "Confirm" : "Reset", () -> {
				if (frame >= resetUntil) {
					resetUntil = frame + 3000000000L;
					return;
				}
				resetUntil = 0;
				minecraft.keyboardHandler.setClipboard(Config.export());
				if (IceMiner.isEnabled()) IceMiner.setEnabled(minecraft, false);
				Config.reset();
				buildSettings();
				showNote("Reset. Your old config was copied");
			})));
		general.add(List.of(
			new Keybind("Open Menu", PackedIceMiner.GUI_KEY), new Keybind("Ice Miner", PackedIceMiner.TOGGLE_KEY),
			new Keybind("Freecam", PackedIceMiner.FREECAM_KEY), new Keybind("FreeLook", PackedIceMiner.FREELOOK_KEY),
			new Keybind("Spectate", PackedIceMiner.SPECTATE_KEY),
			new Keybind("Farm Mode", PackedIceMiner.FARM_KEY), new Keybind("Order Drop", PackedIceMiner.DROP_KEY), new Keybind("Select Order", PackedIceMiner.SELECT_KEY),
			new Keybind("Zoom", PackedIceMiner.ZOOM_KEY), new Keybind("Next Profile", PackedIceMiner.PROFILE_KEY)));
		List<Setting> profiles = new ArrayList<>();
		profiles.add(new Action("Profile", Profiles::label, () -> {
			Profiles.cycle();
			overwriteUntil = 0;
		}));
		profiles.add(new Action("Save", () -> frame < overwriteUntil ? "Overwrite?" : "Save", () -> {
			if (Profiles.occupied() && frame >= overwriteUntil) {
				overwriteUntil = frame + 3000000000L;
				return;
			}
			overwriteUntil = 0;
			showNote(Profiles.save(Profiles.name()));
		}));
		profiles.add(new Action("Rename", () -> "Paste name", () -> {
			showNote(Profiles.rename(minecraft.keyboardHandler.getClipboard().strip()));
		}));
		profiles.add(new Action("Load", () -> "Apply", () -> {
			showNote(Profiles.load(minecraft));
			buildSettings();
		}));
		general.add(profiles);
		general.add(List.of(
			new Slider("Blur", 0, 20, 0.5, config.menuBlur, v -> config.menuBlur = v),
			new Slider("Tint", 0.1, 1, 0.05, config.menuOpacity, v -> config.menuOpacity = v),
			new Toggle("Curved Edge", () -> config.menuBend, () -> config.menuBend = !config.menuBend),
			new Toggle("Theme Color Cards", () -> config.menuCards, () -> config.menuCards = !config.menuCards)));
		general.add(List.of(
			new Toggle("Moving Gradient", () -> config.menuGradient, () -> config.menuGradient = !config.menuGradient),
			new ColorButton("Color", () -> config.menuGradientColor, v -> config.menuGradientColor = v),
			new Slider("Strength", 0, 1, 0.05, config.menuGradientStrength, v -> config.menuGradientStrength = v),
			new Slider("Speed", 0, 5, 0.1, config.menuGradientSpeed, v -> config.menuGradientSpeed = v)));
		general.add(List.of(
			new Choice("Behind the menu", Config.BACKGROUNDS, () -> config.menuBackground, v -> config.menuBackground = v),
			new Toggle("Holiday Effects", () -> config.menuSnow, () -> config.menuSnow = !config.menuSnow),
			new Toggle("Home Screen", () -> config.homeScreen, () -> config.homeScreen = !config.homeScreen),
			new Toggle("Restyle Menus", () -> config.menuRestyle, () -> config.menuRestyle = !config.menuRestyle)));
		general.add(List.of(
			new Keybind("Corner A", PackedIceMiner.FIRST_KEY), new Keybind("Corner B", PackedIceMiner.SECOND_KEY),
			new Keybind("Copy Block Coords", PackedIceMiner.COORDS_KEY), new Keybind("Copy Outline Corners", PackedIceMiner.CORNERS_KEY)));
		theme = theme();
	}

	private void configAction(int button) {
		sound("gui_click", 1);
		if (button == 0) {
			minecraft.keyboardHandler.setClipboard(page >= 0 ? Config.exportModule(page) : Config.export());
			showNote("Copied " + (page >= 0 ? NAMES[page] : "full") + " config");
		} else if (frame < pasteUntil) {
			pasteUntil = 0;
			try {
				int count = Config.paste(minecraft.keyboardHandler.getClipboard());
				buildSettings();
				selectPage(page);
				showNote(count + " settings pasted");
			} catch (RuntimeException e) {
				showNote("Clipboard has no config");
			}
		} else {
			pasteUntil = frame + 3000000000L;
			noteUntil = 0;
		}
	}

	private void showNote(String text) {
		note = text;
		noteUntil = frame + 2500000000L;
	}

	/** Copy and paste config icons in the bottom right, with their label to the left. */
	private void drawFooterButtons(GuiGraphics g) {
		String[] icons = {"\uea08", "\uea0d"};
		String[] names = {"Copy " + (page >= 0 ? NAMES[page] : "full") + " config", "Paste config from clipboard"};
		String label = frame < noteUntil ? note : frame < pasteUntil ? "Click again to paste config" : null;
		for (int i = 0; i < icons.length; i++) {
			int index = i;
			float x = 722 + 28 * i;
			boolean hover = over(x, 473, 28, 24);
			float shown = ease("corner:" + i, hover || frame < pasteUntil && i == 1 ? 1 : 0, 16);
			ICON.draw(g, icons[i], x + 6, 477, 16, fade(ARGB.srgbLerp(shown, faint, accent)));
			click(x, 473, 28, 24, () -> configAction(index));
			if (hover && label == null) label = names[i];
		}
		boolean warn = label == null && editor == null && IceMiner.emptyWhitelist();
		if (warn) label = "Block Rules needs an allowed block";
		float base = opacity, show = ease("footer:label", label != null ? 1 : 0, 16);
		if (label != null) {
			footerText = label;
			footerColor = warn ? 0xffff9975 : -3223598;
		}
		if (show < 0.02F) return;
		opacity = base * show;
		float w = ease("footer:w", MEDIUM.width(footerText, 11.5F) + 18, 16), y = 474 + 4 * (1 - show);
		rect(g, 714 - w, y, w, 22, 11, rail);
		shape(g, 714 - w, y, w, 22, 11, true, fade(0x1affffff));
		text(g, footerText, 705 - MEDIUM.width(footerText, 11.5F), y + 4, 11.5F, footerColor);
		opacity = base;
	}

	private void drawCountChip(GuiGraphics g, float x) {
		List<Integer> shown = shownModules();
		shown.remove(Integer.valueOf(5));
		long on = shown.stream().filter(i -> ((Toggle) modules.get(i).getFirst()).state.getAsBoolean()).count();
		String chip = on + "/" + shown.size();
		rect(g, x, 18, ease("chip:w", BOLD.width(chip, 11.5F) + 14, 16), 20, 10, deep());
		swap(g, BOLD, "chip:" + category + searching, chip, x + 7, 21.5F, 11.5F, light(), 0);
	}

	private void drawSearch(GuiGraphics g, long now) {
		float x = 576, y = 18, w = 202, h = 30;
		boolean typing = editor != null || searching;
		float hover = ease("search:hover", over(x, y, w, h) || typing ? 1 : 0, 16);
		if (ios()) {
			rect(g, x, y, w, h, h / 2, (Holiday.active() ? 0x40000000 : 0x24ffffff) + (Math.round(12 * hover) << 24));
			shape(g, x, y, w, h, h / 2, true, fade(typing ? accent & 0xb0ffffff : 0x14ffffff));
		} else {
			panel(g, x, y, w, h, ARGB.srgbLerp(0.05F * hover, rail | 0xff000000, -1) & 0xd9ffffff, typing ? accent & 0x80ffffff : 0x1affffff);
		}
		ICON.draw(g, "\uea17", x + 10, y + 8.5F, 13, fade(ARGB.srgbLerp(hover, faint, -3223598)));
		if (typing) {
			String value = editor != null ? editor.query : query;
			if (!value.equals(typed)) {
				int same = 0;
				while (same < Math.min(value.length(), typed.length()) && value.charAt(same) == typed.charAt(same)) same++;
				typedAt = java.util.Arrays.copyOf(typedAt, value.length());
				for (int i = same; i < typedAt.length; i++) typedAt[i] = now + Math.min(i - same, 5) * 20000000L;
				typed = value;
			}
			int first = 0;
			while (MEDIUM.width(value, 13) > w - 44) {
				value = value.substring(1);
				first++;
			}
			if (selectAll) rect(g, x + 30, y + 6, MEDIUM.width(value, 13), 18, 3, accent & 0x80ffffff);
			if (value.isEmpty()) text(g, "Search", x + 30, y + 8, 13, faint);
			for (int i = 0; i < value.length(); i++) {
				float in = 1 - (float) Math.pow(1 - Mth.clamp((now - typedAt[first + i]) / 2.2E8F, 0, 1), 3);
				MEDIUM.draw(g, value.substring(i, i + 1), x + 30 + MEDIUM.width(value.substring(0, i), 13), y + 8 + 5 * (1 - in), 13, fade(-3223598, opacity * in));
			}
			float caret = ease("caret", value.isEmpty() ? 0 : MEDIUM.width(value, 13), 24);
			if (now / 500000000 % 2 == 0) rect(g, x + 31 + caret, y + 8, 1, 14, 0, -3223598);
		} else {
			text(g, "CTRL + F", x + 30, y + 8, 13, faint);
		}
		click(x, y, w, h, () -> {
			if (!typing) {
				category(ALL);
				searching = true;
			}
		});
	}

	private List<Integer> shownModules() {
		List<Integer> shown = new ArrayList<>();
		for (int group = 0; group < GROUPS.length; group++) {
			if (category != ALL && category != group) continue;
			for (int index : GROUPS[group]) {
				if (!searching || matches(NAMES[index] + " " + DESC[index]) || matchingSetting(index) != null) {
					shown.add(index);
				}
			}
		}
		return shown;
	}

	private static int tab(int module) {
		for (int group = 0; group < GROUPS.length; group++) {
			for (int index : GROUPS[group]) {
				if (index == module) return group;
			}
		}
		return ALL;
	}

	private boolean matches(String text) {
		return text.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT));
	}

	private String matchingSetting(int index) {
		return modules.get(index).stream().map(Setting::label).filter(this::matches).findFirst().orElse(null);
	}

	private List<Setting> settings(int page) {
		List<Setting> rows = new ArrayList<>();
		if (page == 1) {
			rows.add(new Toggle("Freecam", Freecam::active, () -> Freecam.setEnabled(minecraft, !Freecam.active())));
			rows.add(new Slider("Speed", 0.1, 50, 0.1, config.flySpeed, value -> config.flySpeed = value));
			rows.add(new Slider("Vertical Speed", 0.2, 5, 0.05, config.verticalSpeed, value -> config.verticalSpeed = value));
			rows.add(new Slider("Sensitivity", 0.1, 2, 0.05, config.flySensitivity, value -> config.flySensitivity = value));
			rows.add(new Toggle("Scroll Speed", () -> config.scrollSpeed, () -> config.scrollSpeed = !config.scrollSpeed));
			rows.add(new Keybind("Freecam Key", PackedIceMiner.FREECAM_KEY));
			rows.add(new Toggle("Smoothing", () -> config.smoothing, () -> config.smoothing = !config.smoothing));
			rows.add(new Toggle("Show Body", () -> config.showBody, () -> config.showBody = !config.showBody));
			rows.add(new Toggle("Show Hands", () -> config.showHands, () -> config.showHands = !config.showHands));
			rows.add(new Toggle("Keep Movement", () -> config.keepInput, () -> config.keepInput = !config.keepInput));
		} else if (page == 2) {
			rows.add(new Toggle("FreeLook", FreeLook::active, () -> FreeLook.setEnabled(minecraft, !FreeLook.active())));
			rows.add(new Toggle("Rotate Camera", () -> config.lookCamera, () -> config.lookCamera = !config.lookCamera));
			rows.add(new Slider("Sensitivity", 0.1, 2, 0.05, config.lookSensitivity, value -> config.lookSensitivity = value));
			rows.add(new Toggle("Arrow Control", () -> config.arrowControl, () -> config.arrowControl = !config.arrowControl));
			rows.add(new Slider("Arrow Speed", 0, 10, 0.5, config.arrowSpeed, value -> config.arrowSpeed = value));
			rows.add(new Keybind("FreeLook Key", PackedIceMiner.FREELOOK_KEY));
			rows.add(new Toggle("Hold Key", () -> config.lookHold, () -> config.lookHold = !config.lookHold));
			rows.add(new Toggle("Third Person", () -> config.thirdPerson, () -> config.thirdPerson = !config.thirdPerson));
			rows.add(new Toggle("Through Walls", () -> config.throughWalls, () -> config.throughWalls = !config.throughWalls));
			rows.add(new Slider("Distance", 1, 20, 0.5, config.lookDistance, value -> config.lookDistance = value));
			rows.add(new Toggle("Scroll Distance", () -> config.scrollDistance, () -> config.scrollDistance = !config.scrollDistance));
		} else if (page == 3) {
			rows.add(new Toggle("Auto Walk", () -> config.autoWalk, () -> config.autoWalk = !config.autoWalk));
			rows.add(new Choice("Style", STYLES, () -> config.walkStyle, value -> config.walkStyle = value));
			rows.add(new Toggle("Sprint", () -> config.sprint, () -> config.sprint = !config.sprint));
			rows.add(new Toggle("No Drops", () -> config.noDrops, () -> config.noDrops = !config.noDrops));
			rows.add(new Toggle("Show Path", () -> config.showPath, () -> config.showPath = !config.showPath));
			rows.add(new Slider("Turn Smoothing", 1, 10, 0.5, config.turnSmooth, value -> config.turnSmooth = value));
			rows.add(new Slider("Camera Smoothing", 1, 10, 0.5, config.cameraSmooth, value -> config.cameraSmooth = value));
			rows.add(new Toggle("Smooth Path", () -> config.smoothPath, () -> config.smoothPath = !config.smoothPath));
			rows.add(new Toggle("Mark Unreachable", () -> config.showUnreachable, () -> config.showUnreachable = !config.showUnreachable));
			rows.add(new Slider("Cleanup Section Size", 2, 32, 1, config.sectionSize, value -> config.sectionSize = (int) value));
			rows.add(new Slider("Route Retries", 1, 8, 1, config.routeRetries, value -> config.routeRetries = (int) value));
			rows.add(new Slider("Retry Delay (seconds)", 2, 60, 1, config.retrySeconds, value -> config.retrySeconds = (int) value));
		} else if (page == 4) {
			rows.add(new Toggle("Show Extras", () -> config.renderExtras, () -> config.renderExtras = !config.renderExtras));
			rows.add(new Action("Extras Debug Log", ExtraTrace::label, ExtraTrace::toggle));
			rows.add(new Toggle("Highlight Blocks", () -> config.renderHighlights, () -> config.renderHighlights = !config.renderHighlights));
			rows.add(new Toggle("Animals & Items", () -> config.renderEntities, () -> config.renderEntities = !config.renderEntities));
			rows.add(new Toggle("Through Blocks", () -> config.throughBlocks, () -> config.throughBlocks = !config.throughBlocks));
			rows.add(new Slider("Range", 4, 48, 1, config.highlightRange, value -> config.highlightRange = (int) value));
			rows.add(listButton("Highlights", config.highlights));
			rows.add(new Toggle("Filled", () -> config.filled, () -> config.filled = !config.filled));
			rows.add(new Slider("Opacity", 0.05, 1, 0.05, config.opacity, value -> config.opacity = value));
			rows.add(new Slider("Line Width", 1, 5, 0.5, config.lineWidth, value -> config.lineWidth = value));
			rows.add(new ColorButton("Extra Color", () -> config.extraColor, value -> config.extraColor = value));
			rows.add(new ColorButton("Block Color", () -> config.highlightColor, value -> config.highlightColor = value));
			rows.add(new Keybind("Copy Block Coords", PackedIceMiner.COORDS_KEY));
			rows.add(new Keybind("Zoom Key", PackedIceMiner.ZOOM_KEY));
			rows.add(new Toggle("Toggle Zoom", () -> config.zoomToggle, () -> config.zoomToggle = !config.zoomToggle));
			rows.add(new Toggle("Smooth Zoom", () -> config.smoothZoom, () -> config.smoothZoom = !config.smoothZoom));
			rows.add(new Slider("Zoom Factor", 1.5, 12, 0.5, config.zoomFactor, value -> config.zoomFactor = value));
			rows.add(new Toggle("Fullbright", () -> config.fullbright, () -> config.fullbright = !config.fullbright));
			rows.add(new Slider("Brightness", 0, 1, 0.05, config.brightness, value -> config.brightness = value));
		} else if (page == 5) {
			rows.add(modeButton(config));
		} else if (page == 6) {
			rows.add(new Toggle("HUD", () -> config.hud, () -> config.hud = !config.hud));
			rows.add(new Toggle("Schematic", () -> config.hudSchematic, () -> config.hudSchematic = !config.hudSchematic));
			rows.add(new Toggle("History", () -> config.hudHistory, () -> config.hudHistory = !config.hudHistory));
			rows.add(new Toggle("Rate", () -> config.hudRate, () -> config.hudRate = !config.hudRate));
			rows.add(new Toggle("Notifications", () -> config.notifications, () -> config.notifications = !config.notifications));
			rows.add(new Action("Reset Stats", () -> frame < resetUntil ? "Confirm" : "Reset", () -> {
				if (frame < resetUntil) {
					IceMiner.resetStats();
					resetUntil = 0;
				} else {
					resetUntil = frame + 3000000000L;
				}
			}));
			rows.add(new Slider("Scale", 0.7, 1.5, 0.05, config.hudScale, value -> config.hudScale = value));
			rows.add(new Action("Move HUD", () -> "Edit", this::moveHud));
			rows.add(new Action("Reset Layout", () -> "Auto", Hud::resetLayout));
			rows.add(new Toggle("Tool Durability", () -> config.hudDurability, () -> config.hudDurability = !config.hudDurability));
			rows.add(new Toggle("Split Panels", () -> config.hudSplit, () -> config.hudSplit = !config.hudSplit));
			rows.add(new Toggle("Diagnostics", () -> config.hudDiagnostics, () -> config.hudDiagnostics = !config.hudDiagnostics));
			rows.add(new Toggle("Cleanup ETA", () -> config.hudEta, () -> config.hudEta = !config.hudEta));
			rows.add(new Toggle("Walk Status", () -> config.hudWalk, () -> config.hudWalk = !config.hudWalk));
			rows.add(new Toggle("Edit in Chat", () -> config.hudEditor, () -> config.hudEditor = !config.hudEditor));
		} else if (page == 7) {
			rows.add(new Toggle("Block Outline", () -> config.blockOutline, () -> config.blockOutline = !config.blockOutline));
			rows.add(new Choice("Style", Config.OUTLINES, () -> config.outlineStyle, value -> config.outlineStyle = value));
			rows.add(new Choice("Colors", Config.OUTLINE_COLORS, () -> config.outlineColors, value -> config.outlineColors = value));
			rows.add(new ColorButton("Color", () -> config.outlineColor, value -> config.outlineColor = value));
			rows.add(new ColorButton("Second Color", () -> config.outlineSecondColor, value -> config.outlineSecondColor = value));
			rows.add(new Slider("Opacity", 0.1, 1, 0.05, config.outlineOpacity, value -> config.outlineOpacity = value));
			rows.add(new Slider("Line Width", 0.5, 5, 0.5, config.outlineWidth, value -> config.outlineWidth = value));
			rows.add(new Slider("Fill", 0, 0.8, 0.02, config.outlineFill, value -> config.outlineFill = value));
			rows.add(new Slider("Corner Length", 0.1, 0.5, 0.05, config.outlineCorner, value -> config.outlineCorner = value));
			rows.add(new Toggle("Glide", () -> config.outlineGlide, () -> config.outlineGlide = !config.outlineGlide));
			rows.add(new Toggle("Pulse", () -> config.outlinePulse, () -> config.outlinePulse = !config.outlinePulse));
			rows.add(new Toggle("Through Blocks", () -> config.outlineThrough, () -> config.outlineThrough = !config.outlineThrough));
		} else if (page == 8) {
			rows.add(new Toggle("Jump Circle", () -> config.jumpCircle, () -> config.jumpCircle = !config.jumpCircle));
			rows.add(new Choice("Style", Config.JUMPS, () -> config.jumpStyle, value -> config.jumpStyle = value));
			rows.add(new Choice("Trigger", Config.TRIGGERS, () -> config.jumpTrigger, value -> config.jumpTrigger = value));
			rows.add(new Slider("Radius", 1, 14, 0.5, config.jumpRadius, value -> config.jumpRadius = value));
			rows.add(new Slider("Time (seconds)", 0.3, 2, 0.05, config.jumpTime, value -> config.jumpTime = value));
			rows.add(new Slider("Tile Fill", 0, 1, 0.05, config.jumpFill, value -> config.jumpFill = value));
			rows.add(new Toggle("Bigger On Big Falls", () -> config.jumpPower, () -> config.jumpPower = !config.jumpPower));
			rows.add(new Toggle("Theme Color", () -> config.jumpTheme, () -> config.jumpTheme = !config.jumpTheme));
			rows.add(new ColorButton("Color", () -> config.jumpColor, value -> config.jumpColor = value));
		} else if (page == 9) {
			rows.add(new Toggle("Trails", () -> config.trails, () -> config.trails = !config.trails));
			rows.add(new Slider("Life Time (seconds)", 0.4, 4, 0.1, config.trailTime, value -> config.trailTime = value));
			rows.add(new Slider("Height", 0.2, 2.5, 0.1, config.trailHeight, value -> config.trailHeight = value));
			rows.add(new Slider("Opacity", 0.1, 1, 0.05, config.trailOpacity, value -> config.trailOpacity = value));
			rows.add(new Toggle("First Person", () -> config.trailFirstPerson, () -> config.trailFirstPerson = !config.trailFirstPerson));
			rows.add(new Toggle("Theme Color", () -> config.trailTheme, () -> config.trailTheme = !config.trailTheme));
			rows.add(new ColorButton("Start Color", () -> config.trailColor, value -> config.trailColor = value));
			rows.add(new ColorButton("End Color", () -> config.trailEndColor, value -> config.trailEndColor = value));
		} else if (page == 10) {
			rows.add(new Toggle("Particles", () -> config.particles, () -> config.particles = !config.particles));
			rows.add(new Choice("Shape", Config.SHAPES, () -> config.particleShape, value -> config.particleShape = value));
			rows.add(new Toggle("Around", () -> config.particlesAround, () -> config.particlesAround = !config.particlesAround));
			rows.add(new Toggle("Running", () -> config.particlesRunning, () -> config.particlesRunning = !config.particlesRunning));
			rows.add(new Toggle("Attack", () -> config.particlesAttack, () -> config.particlesAttack = !config.particlesAttack));
			rows.add(new Slider("Count", 2, 40, 1, config.particleCount, value -> config.particleCount = (int) value));
			rows.add(new Slider("Radius", 4, 32, 1, config.particleRadius, value -> config.particleRadius = value));
			rows.add(new Toggle("Glow", () -> config.particleGlow, () -> config.particleGlow = !config.particleGlow));
			rows.add(new Toggle("Theme Color", () -> config.particleTheme, () -> config.particleTheme = !config.particleTheme));
			rows.add(new ColorButton("Color", () -> config.particleColor, value -> config.particleColor = value));
		} else if (page == 11) {
			rows.add(new Toggle("Hand View", () -> config.handView, () -> config.handView = !config.handView));
			rows.add(new Slider("Item Size", 0.2, 1.5, 0.05, config.handSize, value -> config.handSize = value));
			rows.add(new Slider("Slant", -90, 90, 1, config.handSlant, value -> config.handSlant = value));
			rows.add(new Slider("Turn", -90, 90, 1, config.handTurn, value -> config.handTurn = value));
			rows.add(new Slider("Tilt", -90, 90, 1, config.handTilt, value -> config.handTilt = value));
			rows.add(new Slider("Position X", -1, 1, 0.01, config.handX, value -> config.handX = value));
			rows.add(new Slider("Position Y", -1, 1, 0.01, config.handY, value -> config.handY = value));
			rows.add(new Slider("Position Z", -1, 1, 0.01, config.handZ, value -> config.handZ = value));
			rows.add(new Toggle("Off Hand Too", () -> config.offHandToo, () -> config.offHandToo = !config.offHandToo));
			rows.add(new Slider("Swing Ticks", 1, 20, 1, config.swingTicks, value -> config.swingTicks = (int) value));
			rows.add(new Choice("Swing Style", Config.SWINGS, () -> config.swingStyle, value -> config.swingStyle = value));
			rows.add(new Toggle("Spin On Switch", () -> config.handSpin, () -> config.handSpin = !config.handSpin));
		} else if (page == 12) {
			rows.add(new Toggle("No Render", () -> config.noRender, () -> config.noRender = !config.noRender));
			rows.add(new Toggle("Fire Overlay", () -> config.hideFire, () -> config.hideFire = !config.hideFire));
			rows.add(new Toggle("Entity Fire", () -> config.hideEntityFire, () -> config.hideEntityFire = !config.hideEntityFire));
			rows.add(new Toggle("Lava Fog", () -> config.hideLavaFog, () -> config.hideLavaFog = !config.hideLavaFog));
			rows.add(new Toggle("Effects", () -> config.hideEffects, () -> config.hideEffects = !config.hideEffects));
			rows.add(new Toggle("Totem Animation", () -> config.hideTotem, () -> config.hideTotem = !config.hideTotem));
			rows.add(new Toggle("Hurt Shake", () -> config.hideHurtShake, () -> config.hideHurtShake = !config.hideHurtShake));
			rows.add(new Toggle("Explosions", () -> config.hideExplosions, () -> config.hideExplosions = !config.hideExplosions));
			rows.add(new Toggle("Scoreboard", () -> config.hideScoreboard, () -> config.hideScoreboard = !config.hideScoreboard));
			rows.add(new Toggle("Boss Bar", () -> config.hideBossBar, () -> config.hideBossBar = !config.hideBossBar));
		} else if (page == 13) {
			rows.add(new Toggle("Crosshair", () -> config.crosshair, () -> config.crosshair = !config.crosshair));
			rows.add(new Choice("Style", Config.CROSSHAIRS, () -> config.crosshairStyle, value -> config.crosshairStyle = value));
			rows.add(new Slider("Size", 1, 10, 0.5, config.crosshairSize, value -> config.crosshairSize = value));
			rows.add(new Toggle("Theme Color", () -> config.crosshairTheme, () -> config.crosshairTheme = !config.crosshairTheme));
			rows.add(new ColorButton("Color", () -> config.crosshairColor, value -> config.crosshairColor = value));
		} else if (page == 14) {
			rows.add(new Toggle("Ambience", () -> config.ambience, () -> config.ambience = !config.ambience));
			rows.add(new Choice("Time", Config.TIMES, () -> config.ambienceTime, value -> config.ambienceTime = value));
			rows.add(new Slider("Custom Time", 0, 24000, 100, config.customTime, value -> config.customTime = (int) value));
			rows.add(new Choice("Weather", Config.WEATHERS, () -> config.ambienceWeather, value -> config.ambienceWeather = value));
			rows.add(new Toggle("Custom Sky", () -> config.customSky, () -> config.customSky = !config.customSky));
			rows.add(new ColorButton("Sky Color", () -> config.skyColor, value -> config.skyColor = value));
			rows.add(new Toggle("Custom Fog", () -> config.customFog, () -> config.customFog = !config.customFog));
			rows.add(new Toggle("Theme Fog Color", () -> config.fogTheme, () -> config.fogTheme = !config.fogTheme));
			rows.add(new ColorButton("Fog Color", () -> config.fogColor, value -> config.fogColor = value));
			rows.add(new Slider("Fog Start", 0, 512, 4, config.fogStart, value -> config.fogStart = (int) value));
			rows.add(new Slider("Fog End", 0, 512, 4, config.fogEnd, value -> config.fogEnd = (int) value));
		} else if (page == 17) {
			rows.add(new Toggle("Farm Mode", () -> config.farmMode, Farm::toggle));
			rows.add(new Toggle("Hide TNT", () -> config.farmTnt, () -> config.farmTnt = !config.farmTnt));
			rows.add(new Toggle("Hide Dropped Items", () -> config.farmItems, () -> config.farmItems = !config.farmItems));
			rows.add(new Slider("Show Items Within", 0, 16, 1, config.farmItemRange, value -> config.farmItemRange = value));
			rows.add(new Toggle("Hide XP Orbs", () -> config.farmXp, () -> config.farmXp = !config.farmXp));
			rows.add(new Toggle("Hide Falling Blocks", () -> config.farmFalling, () -> config.farmFalling = !config.farmFalling));
			rows.add(new Toggle("Hide Explosions", () -> config.farmExplosions, () -> config.farmExplosions = !config.farmExplosions));
			rows.add(new Toggle("Hide Block Particles", () -> config.farmBlocks, () -> config.farmBlocks = !config.farmBlocks));
			rows.add(new Toggle("Hide Notes", () -> config.farmNotes, () -> config.farmNotes = !config.farmNotes));
			rows.add(new Choice("Redstone", Config.REDSTONE, () -> config.farmRedstone, value -> config.farmRedstone = value));
			rows.add(new Toggle("Instant Pistons", () -> config.farmPistons, () -> config.farmPistons = !config.farmPistons));
			rows.add(new Toggle("Delay Farm Updates", () -> config.farmDelay, () -> config.farmDelay = !config.farmDelay));
			rows.add(new Toggle("Mute Repeated Sounds", () -> config.farmSounds, () -> config.farmSounds = !config.farmSounds));
			rows.add(new Slider("Repeats Allowed", 1, 20, 1, config.farmSoundLimit, value -> config.farmSoundLimit = (int) value));
			rows.add(new Keybind("Farm Mode Key", PackedIceMiner.FARM_KEY));
		} else if (page == IOS) {
			rows.add(new Toggle("iOS Look", () -> config.iosLook, () -> config.iosLook = !config.iosLook));
		} else if (page == PRIVACY) {
			rows.add(new Toggle("Privacy", () -> config.privacy, () -> config.privacy = !config.privacy));
			rows.add(new Toggle("Hide Name", () -> config.hideNames, () -> config.hideNames = !config.hideNames));
			rows.add(new TextField("Shown As", () -> config.privacyName, value -> config.privacyName = value));
			rows.add(new Toggle("Hide Skin", () -> config.hideSkins, () -> config.hideSkins = !config.hideSkins));
			rows.add(new TextField("Skin Of", () -> config.privacySkin, value -> config.privacySkin = value));
			rows.add(new Toggle("Hide Armor Trims", () -> config.hideTrims, () -> config.hideTrims = !config.hideTrims));
			rows.add(new Toggle("Everyone Too", () -> config.privacyEveryone, () -> config.privacyEveryone = !config.privacyEveryone));
		} else if (page == BUILD) {
			rows.add(new Toggle("Build Outline", () -> config.buildOutline, () -> BuildOutline.toggle(minecraft)));
			rows.add(new TextField("Size (X Y Z)", () -> config.buildSize, value -> config.buildSize = value, true));
			rows.add(new Choice("Move With", Config.MOVES, () -> config.buildMove, value -> config.buildMove = value));
			rows.add(new Toggle("Scroll Moves It", () -> config.buildScroll, () -> config.buildScroll = !config.buildScroll));
			rows.add(new Action("Move Item", BuildOutline::itemName, () ->
				showNote(BuildOutline.useHeldItem(minecraft) ? "Move Item is what you hold" : "Hold the item you want first")));
			rows.add(new Action("Bring To Me", () -> "Spawn", () -> {
				config.buildOutline = true;
				showNote(BuildOutline.spawn(minecraft) ? "Outline is in front of you" : "Type the size first");
			}));
			rows.add(cornerButton("Top Corner", true));
			rows.add(cornerButton("Bottom Corner", false));
			rows.add(new Keybind("Copy Both Key", PackedIceMiner.CORNERS_KEY));
			rows.add(new Action("Mining Area", () -> "Use Outline", () -> {
				var box = BuildOutline.box();
				if (box == null) showNote("Spawn the outline first");
				else if (WorkArea.set(minecraft, BuildOutline.top(box), BuildOutline.bottom(box))) {
					config.areaMiner = true;
					showNote("Area Miner mines inside it");
				} else showNote("Over 1 million blocks");
			}));
			rows.add(new Action("My Schematic", () -> "Move Here", () -> {
				var box = BuildOutline.box();
				showNote(box == null ? "Spawn the outline first" : Survey.moveSchematic(new BlockPos(box.minX(), box.minY(), box.minZ())));
			}));
			rows.add(new Toggle("Corner Labels", () -> config.buildLabels, () -> config.buildLabels = !config.buildLabels));
			rows.add(new ColorButton("Color", () -> config.buildColor, value -> config.buildColor = value));
		} else if (page == TAGS) {
			rows.add(new Toggle("Name Tags", () -> config.nameTags, () -> config.nameTags = !config.nameTags));
			rows.add(new Toggle("Players", () -> config.tagPlayers, () -> config.tagPlayers = !config.tagPlayers));
			rows.add(new Toggle("Mobs", () -> config.tagMobs, () -> config.tagMobs = !config.tagMobs));
			rows.add(new Toggle("Dropped Items", () -> config.tagItems, () -> config.tagItems = !config.tagItems));
			rows.add(new Toggle("Only With Armor", () -> config.tagArmored, () -> config.tagArmored = !config.tagArmored));
			rows.add(new Toggle("Health", () -> config.tagHealth, () -> config.tagHealth = !config.tagHealth));
			rows.add(new Toggle("Armor", () -> config.tagArmor, () -> config.tagArmor = !config.tagArmor));
			rows.add(new Toggle("Held Items", () -> config.tagHands, () -> config.tagHands = !config.tagHands));
			rows.add(new Slider("Size", 0.5, 2, 0.05, config.tagSize, value -> config.tagSize = value));
			rows.add(new Slider("Background", 0, 1, 0.05, config.tagOpacity, value -> config.tagOpacity = value));
		} else if (page == ESP) {
			rows.add(new Toggle("ESP", () -> config.esp, () -> config.esp = !config.esp));
			rows.add(new Choice("Style", Config.BOXES, () -> config.espStyle, value -> config.espStyle = value));
			rows.add(new Toggle("Players", () -> config.espPlayers, () -> config.espPlayers = !config.espPlayers));
			rows.add(new Toggle("Mobs", () -> config.espMobs, () -> config.espMobs = !config.espMobs));
			rows.add(new Toggle("Dropped Items", () -> config.espItems, () -> config.espItems = !config.espItems));
			rows.add(new Toggle("Only With Armor", () -> config.espArmored, () -> config.espArmored = !config.espArmored));
			rows.add(new Toggle("Tracers", () -> config.espTracers, () -> config.espTracers = !config.espTracers));
			rows.add(new Toggle("Theme Color", () -> config.espTheme, () -> config.espTheme = !config.espTheme));
			rows.add(new ColorButton("Color", () -> config.espColor, value -> config.espColor = value));
			rows.add(new Slider("Line Width", 1, 5, 0.5, config.espWidth, value -> config.espWidth = value));
			rows.add(new Slider("3D Box Fill", 0, 0.5, 0.05, config.espFill, value -> config.espFill = value));
		} else if (page == STORAGE) {
			rows.add(new Toggle("Storage ESP", () -> config.storage, () -> config.storage = !config.storage));
			rows.add(new Slider("Range", 16, 256, 16, config.storageRange, value -> config.storageRange = (int) value));
			rows.add(new Slider("Fill", 0, 0.6, 0.05, config.storageFill, value -> config.storageFill = value));
			rows.add(new Toggle("Only Below Y 0", () -> config.storageDeep, () -> config.storageDeep = !config.storageDeep));
			rows.add(new Toggle("Chests", () -> config.storageChests, () -> config.storageChests = !config.storageChests));
			rows.add(new Toggle("Ender Chests", () -> config.storageEnder, () -> config.storageEnder = !config.storageEnder));
			rows.add(new Toggle("Shulker Boxes", () -> config.storageShulkers, () -> config.storageShulkers = !config.storageShulkers));
			rows.add(new Toggle("Barrels", () -> config.storageBarrels, () -> config.storageBarrels = !config.storageBarrels));
			rows.add(new Toggle("Spawners", () -> config.storageSpawners, () -> config.storageSpawners = !config.storageSpawners));
			rows.add(new Toggle("Hoppers", () -> config.storageHoppers, () -> config.storageHoppers = !config.storageHoppers));
			rows.add(new Toggle("Droppers & Crafters", () -> config.storageMachines, () -> config.storageMachines = !config.storageMachines));
			rows.add(new Toggle("Furnaces", () -> config.storageFurnaces, () -> config.storageFurnaces = !config.storageFurnaces));
		} else if (page == TARGET) {
			rows.add(new Toggle("Target Effect", () -> config.targetEffect, () -> config.targetEffect = !config.targetEffect));
			rows.add(new Choice("Style", Config.TARGET_STYLES, () -> config.targetStyle, value -> config.targetStyle = value));
			rows.add(new Choice("Target", Config.TARGET_PICKS, () -> config.targetPick, value -> config.targetPick = value));
			rows.add(new Slider("Speed", 0.2, 3, 0.1, config.targetSpeed, value -> config.targetSpeed = value));
			rows.add(new Toggle("Theme Color", () -> config.targetTheme, () -> config.targetTheme = !config.targetTheme));
			rows.add(new ColorButton("Color", () -> config.targetColor, value -> config.targetColor = value));
		} else if (page == FLIGHT) {
			rows.add(new Toggle("Flight Paths", () -> config.flightPaths, () -> config.flightPaths = !config.flightPaths));
			rows.add(new Toggle("Pearls & Throwables", () -> config.flightThrown, () -> config.flightThrown = !config.flightThrown));
			rows.add(new Toggle("Bow, Crossbow, Trident", () -> config.flightArrows, () -> config.flightArrows = !config.flightArrows));
			rows.add(new Toggle("Already In The Air", () -> config.flightAir, () -> config.flightAir = !config.flightAir));
			rows.add(new Toggle("Landing Time", () -> config.flightTime, () -> config.flightTime = !config.flightTime));
			rows.add(new Toggle("Theme Color", () -> config.flightTheme, () -> config.flightTheme = !config.flightTheme));
			rows.add(new ColorButton("Color", () -> config.flightColor, value -> config.flightColor = value));
		} else if (page == KILL) {
			rows.add(new Toggle("Kill Effect", () -> config.killEffect, () -> config.killEffect = !config.killEffect));
			rows.add(new Choice("Style", Config.KILL_STYLES, () -> config.killStyle, value -> config.killStyle = value));
			rows.add(new Slider("Length", 0.5, 2, 0.1, config.killTime, value -> config.killTime = value));
			rows.add(new Toggle("Only My Kills", () -> config.killMine, () -> config.killMine = !config.killMine));
			rows.add(new Toggle("Only Players", () -> config.killPlayers, () -> config.killPlayers = !config.killPlayers));
			rows.add(new Toggle("Theme Color", () -> config.killTheme, () -> config.killTheme = !config.killTheme));
			rows.add(new ColorButton("Color", () -> config.killColor, value -> config.killColor = value));
		} else if (page == FLIES) {
			rows.add(new Toggle("Fireflies", () -> config.fireflies, () -> config.fireflies = !config.fireflies));
			rows.add(new Slider("Count", 5, 120, 1, config.fireflyCount, value -> config.fireflyCount = (int) value));
			rows.add(new Slider("Radius", 4, 32, 1, config.fireflyRadius, value -> config.fireflyRadius = value));
			rows.add(new Toggle("Theme Color", () -> config.fireflyTheme, () -> config.fireflyTheme = !config.fireflyTheme));
			rows.add(new ColorButton("Color", () -> config.fireflyColor, value -> config.fireflyColor = value));
		} else if (page == WINGS) {
			rows.add(new Toggle("Wings", () -> config.wings, () -> config.wings = !config.wings));
			rows.add(new Toggle("On Everyone", () -> config.wingsEveryone, () -> config.wingsEveryone = !config.wingsEveryone));
			rows.add(new Slider("Size", 0.4, 1.6, 0.05, config.wingSize, value -> config.wingSize = value));
			rows.add(new Slider("Fill", 0, 0.8, 0.05, config.wingFill, value -> config.wingFill = value));
			rows.add(new Toggle("Theme Color", () -> config.wingTheme, () -> config.wingTheme = !config.wingTheme));
			rows.add(new ColorButton("Color", () -> config.wingColor, value -> config.wingColor = value));
		} else if (page == ITEMS) {
			rows.add(new Toggle("Item Physics", () -> config.itemPhysics, () -> config.itemPhysics = !config.itemPhysics));
		} else if (page == FAST) {
			rows.add(new Toggle("Fast Place", () -> config.fastPlace, () -> config.fastPlace = !config.fastPlace));
			rows.add(new Slider("Delay (Ticks)", 1, 4, 1, config.fastDelay, value -> config.fastDelay = (int) value));
			rows.add(new Toggle("Blocks", () -> config.fastBlocks, () -> config.fastBlocks = !config.fastBlocks));
			rows.add(new Toggle("XP Bottles", () -> config.fastBottles, () -> config.fastBottles = !config.fastBottles));
		} else if (page == DROPS) {
			rows.add(new Toggle("Order Drop", OrderDrop::running, () -> OrderDrop.toggle(minecraft)));
			rows.add(new Choice("Orders", Config.ORDERS, () -> config.dropWhich, value -> config.dropWhich = value));
			rows.add(new Slider("Order Number", 1, 45, 1, config.dropOrder, value -> config.dropOrder = (int) value) {
				@Override
				String text() {
					int index = config.dropOrder - 1;
					return index < OrderDrop.orders().size() ? Hud.fit(super.text() + "  " + OrderDrop.orders().get(index).name(), 12.5F, 118) : super.text();
				}
			});
			rows.add(new Action("Select Order", () -> "Select", () -> OrderDrop.select(minecraft)));
			rows.add(new Toggle("Until Empty", () -> config.dropUntilEmpty, () -> config.dropUntilEmpty = !config.dropUntilEmpty));
			rows.add(new Slider("Pages", 1, 1000, 1, config.dropPages, value -> config.dropPages = (int) value));
			rows.add(new Slider("Delay (seconds)", 0, 5, 0.05, config.dropDelay, value -> config.dropDelay = value));
			rows.add(new Toggle("Show Orders", () -> config.dropHud, () -> config.dropHud = !config.dropHud));
			rows.add(new Keybind("Order Drop Key", PackedIceMiner.DROP_KEY));
			rows.add(new Keybind("Select Order Key", PackedIceMiner.SELECT_KEY));
		} else if (page == 16) {
			rows.add(new Toggle("Spectate", Spectate::enabled, () -> Spectate.setEnabled(minecraft, !Spectate.enabled())));
			rows.add(new TextField("Player", () -> config.spectateName, value -> config.spectateName = value));
			rows.add(new Action("Pick Nearby", () -> Spectate.nearby(minecraft).size() + " in range", () -> Spectate.next(minecraft)));
			rows.add(new Choice("View", Config.VIEWS, () -> config.spectateView, value -> config.spectateView = value));
			rows.add(new Choice("Camera", new String[] {"Locked", "Free"}, () -> config.spectateFree ? 1 : 0, value -> config.spectateFree = value == 1));
			rows.add(new Toggle("Smooth Camera", () -> config.spectateSmooth, () -> config.spectateSmooth = !config.spectateSmooth));
			rows.add(new Slider("Smoothness", 1, 10, 0.5, config.spectateSmoothness, value -> config.spectateSmoothness = value));
			rows.add(new Slider("Distance", 1, 20, 0.5, config.spectateDistance, value -> config.spectateDistance = value));
			rows.add(new Toggle("Through Walls", () -> config.spectateWalls, () -> config.spectateWalls = !config.spectateWalls));
			rows.add(new Toggle("Control My Player", () -> config.spectateControl, () -> config.spectateControl = !config.spectateControl));
			rows.add(new Keybind("Spectate Key", PackedIceMiner.SPECTATE_KEY));
		} else if (page == 15) {
			rows.add(new Toggle("China Hat", () -> config.chinaHat, () -> config.chinaHat = !config.chinaHat));
			rows.add(new Toggle("Theme Color", () -> config.hatTheme, () -> config.hatTheme = !config.hatTheme));
			rows.add(new ColorButton("Color", () -> config.hatColor, value -> config.hatColor = value));
		} else {
			rows.add(new Toggle("Enabled", IceMiner::isEnabled, () -> IceMiner.setEnabled(minecraft, !IceMiner.isEnabled())));
			rows.add(modeButton(config));
			rows.add(new Toggle("Silent Aim", () -> config.silentAim, () -> config.silentAim = !config.silentAim));
			rows.add(new Toggle("Move Fix", () -> config.moveFix, () -> config.moveFix = !config.moveFix));
			rows.add(new Slider("Aim Speed", Config.MIN_SPEED, Config.MAX_SPEED, 1, config.aimSpeed, value -> config.aimSpeed = (int) value));
			rows.add(new Toggle("Break Effects", () -> config.breakEffects, () -> config.breakEffects = !config.breakEffects));
			rows.add(new Toggle("Range Circle", () -> config.rangeCircle, () -> config.rangeCircle = !config.rangeCircle));
			rows.add(new Toggle("Circle Theme Color", () -> config.rangeTheme, () -> config.rangeTheme = !config.rangeTheme));
			rows.add(new ColorButton("Circle Color", () -> config.rangeColor, value -> config.rangeColor = value));
			rows.add(new Slider("Circle Width", 0.5, 5, 0.5, config.rangeWidth, value -> config.rangeWidth = value));
			rows.add(new Keybind("Toggle Key", PackedIceMiner.TOGGLE_KEY));
			rows.add(new Keybind("Menu Key", PackedIceMiner.GUI_KEY));
			rows.add(new Action("Block Rules", () -> "Edit", () -> selectPage(5)));
			rows.add(new Action("Auto Walk", () -> "Settings", () -> selectPage(3)));

			rows.add(new Slider("Durability Reserve", 5, 200, 1, config.durabilityReserve, value -> config.durabilityReserve = (int) value));
			rows.add(new Toggle("Area Miner", () -> config.areaMiner, () -> {
				if (IceMiner.isEnabled()) IceMiner.setEnabled(minecraft, false);
				config.areaMiner = !config.areaMiner;
			}));
			rows.add(new Keybind("Corner A", PackedIceMiner.FIRST_KEY));
			rows.add(new Keybind("Corner B", PackedIceMiner.SECOND_KEY));
			rows.add(new Toggle("Show Area", () -> config.showArea, () -> config.showArea = !config.showArea));
			rows.add(new Toggle("Layer Mining", () -> config.layerMining, () -> config.layerMining = !config.layerMining));
			rows.add(new Toggle("Bottom Up", () -> config.bottomUp, () -> config.bottomUp = !config.bottomUp));
			rows.add(new Toggle("Smart Cleanup", () -> config.smartCleanup, () -> config.smartCleanup = !config.smartCleanup));
			rows.add(new Toggle("Fluid Guard", () -> config.fluidGuard, () -> config.fluidGuard = !config.fluidGuard));
			rows.add(new Toggle("Ice Last Across Area", () -> config.iceLast, () -> config.iceLast = !config.iceLast));
			rows.add(new Action("Clear area", () -> "Reset", WorkArea::clear));
			rows.add(new Toggle("Auto Eat", () -> config.autoEat, () -> config.autoEat = !config.autoEat));
			rows.add(new Slider("Hunger Threshold", 1, 19, 1, config.hungerThreshold, value -> config.hungerThreshold = (int) value));
			rows.add(new Toggle("Auto Mend", () -> config.autoMend, () -> config.autoMend = !config.autoMend));
			rows.add(new Slider("Mend Below", 5, 500, 1, config.mendAt, value -> config.mendAt = (int) value));
			rows.add(new Toggle("Stop When Attacked", () -> config.stopAttacked, () -> config.stopAttacked = !config.stopAttacked));
			rows.add(new Toggle("Stop At Low Health", () -> config.stopLowHealth, () -> config.stopLowHealth = !config.stopLowHealth));
			rows.add(new Slider("Low Health (hearts)", 0.5, 9.5, 0.5, config.stopHearts, value -> config.stopHearts = value));
			rows.add(new Toggle("Stop When Inventory Full", () -> config.stopFull, () -> config.stopFull = !config.stopFull));
		}
		return rows;
	}

	private void moveHud() {
		minecraft.setScreen(new HudEditor(this));
	}

	private void choose(Choice choice, int index) {
		choice.update.accept(index);
		sound("boolean_value", 0.95F + 0.0375F * index);
	}

	private Action modeButton(Config config) {
		return new Action("Mode", () -> MODES[config.mode], () -> { options = true; eases.put("options", 0F); });
	}

	private Action cornerButton(String name, boolean top) {
		return new Action(name, () -> BuildOutline.corner(top), () -> {
			if (BuildOutline.box() == null) {
				showNote("Spawn the outline first");
				return;
			}
			minecraft.keyboardHandler.setClipboard(BuildOutline.corner(top));
			showNote("Copied " + BuildOutline.corner(top));
		});
	}

	private Action listButton(String name, List<String> selected) {
		return new Action(name, () -> selected.size() + "  >", () -> {
			editor = new BlockEditor(name, selected);
			editor.filter("");
			selectAll = false;
		});
	}


	private float popScroll, popRange;
	private long overwriteUntil;

	private void selectPage(int index) {
		popScroll = 0;
		eases.put("pop:scroll", 0F);
		overwriteUntil = 0;
		if (index != page) sound("expand_module", index >= 0 ? 1 : 0.88F);
		page = index;
		options = false;
		picker = null;
		pickDrag = 0;
		listening = null;
		typing = null;
		editor = null;
		if (index == 5) {
			editor = new BlockEditor("Block Rules", config.whitelist);
			editor.filter("");
			selectAll = false;
		}
		slider = null;
		resetUntil = 0;
		previousNotice = Hud.latest();
		eases.put("pop:in", 0F);
		eases.put("pop:slide", 0F);
	}

	private void category(int index) {
		category = index;
		moduleRow = 0;
		query = "";
		searching = false;
		selectAll = false;
		selectPage(-1);
		entranceStarted = System.nanoTime();
	}

	float ease(String key, float target, float speed) {
		float v = eases.getOrDefault(key, target);
		v += (target - v) * (1 - (float) Math.exp(-dt * speed));
		if (Math.abs(target - v) < 0.0008F) v = target;
		eases.put(key, v);
		return v;
	}

	/** Like {@link #ease}, but overshoots a little and settles. */
	private float spring(String key, float target) {
		float v = eases.getOrDefault(key, target), speed = speeds.getOrDefault(key, 0F);
		int steps = Math.max(1, Math.round(dt * 240));
		for (int i = 0; i < steps && dt > 0; i++) {
			speed += ((target - v) * 380 - speed * 25) * dt / steps;
			v += speed * dt / steps;
		}
		if (Math.abs(target - v) < 0.0008F && Math.abs(speed) < 0.01F) {
			v = target;
			speed = 0;
		}
		eases.put(key, v);
		speeds.put(key, speed);
		return v;
	}

	int fade(int color) {
		return IceUi.fade(color, opacity);
	}

	void rect(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
		shape(g, x, y, w, h, r, false, fade(color));
	}

	/** Frosted panel in the theme color; colors with their own alpha keep it as their tint. */
	void panel(GuiGraphics g, float x, float y, float w, float h, int color, int edge) {
		float r = h > 360 ? windowRadius() : Math.min(cardRadius(), h / 2);
		shadow(g, x, y, w, h, r, 10, fade(0x26000000));
		surface(g, x, y, w, h, r, color);
		if (Holiday.active() && w < 800 && color >>> 24 == 255) Holiday.card(g, x, y, w, h, r, opacity);
		shape(g, x, y, w, h, r, true, fade(edge));
	}

	/** Light translucent card inside a window. */
	private void cell(GuiGraphics g, float x, float y, float w, float h, int edge) {
		if (!ios() || Holiday.active() || config.menuCards) {
			panel(g, x, y, w, h, card(), edge);
			return;
		}
		int top = fade(0x2affffff), bottom = fade(0x1cffffff);
		new Batch(g).gradient(x, y, w, h, cardRadius(), top, top, bottom, bottom).draw(g);
		shape(g, x, y, w, h, cardRadius(), true, fade(edge));
	}

	private void surface(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
		int alpha = color >>> 24 == 255 ? Math.round(255 * (float) config.menuOpacity) : color >>> 24;
		glass(g, x, y, w, h, r, color & 0xffffff | alpha << 24, opacity);
		if (!config.menuGradient) return;
		int[] corners = new int[4];
		for (int i = 0; i < 4; i++) {
			float weight = 0.5F + 0.5F * (float) Math.cos(gradientAngle - Math.PI * (1.25 + i * 0.5));
			corners[i] = fade(config.menuGradientColor | 0xff000000, opacity * 0.9F * (float) config.menuGradientStrength * weight);
		}
		new Batch(g).gradient(x, y, w, h, r, corners[0], corners[1], corners[2], corners[3]).draw(g);
	}

	private static int fade(int color, float opacity) {
		return IceUi.fade(color, opacity);
	}

	private int card() {
		return config.menuCards ? ARGB.srgbLerp(0.3F, 0xff1c1828, accent) & 0xe6ffffff : ARGB.srgbLerp(0.04F, background, -1);
	}

	/** Dark shade of the theme for the rail and input fields; colorful themes keep more of their color. */
	private int rail() {
		if (Holiday.active()) return Holiday.rail() & 0xd9ffffff;
		float[] hsb = java.awt.Color.RGBtoHSB(background >> 16 & 255, background >> 8 & 255, background & 255, null);
		float colorful = smooth((hsb[1] - 0.12F) / 0.33F) * smooth((hsb[2] - 0.12F) / 0.28F);
		float bright = 1 - 0.65F * smooth((hsb[2] - 0.04F) / 0.16F);
		return ARGB.srgbLerp(0.56F * Math.min(1 - 0.58F * colorful, bright), background, 0xff000000) & 0xd9ffffff;
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0, 1);
		return x * x * (3 - 2 * x);
	}

	private int light() {
		return ARGB.srgbLerp(0.5F, accent, -1);
	}

	private int deep() {
		return ARGB.srgbLerp(0.42F, 0xff2a2638, accent);
	}

	/** Text that slides up into place when it changes; align is 0 for left, 1 for right. */
	private void swap(GuiGraphics g, Face face, String key, String value, float x, float y, float size, int color, float align) {
		String[] word = words.computeIfAbsent(key, k -> new String[] {value, null});
		if (!value.equals(word[0])) {
			word[1] = word[0];
			word[0] = value;
			eases.put(key, 0F);
		}
		float in = ease(key, 1, 13);
		if (word[1] != null && in < 1) {
			face.draw(g, word[1], x - face.width(word[1], size) * align, y - in * 6, size, fade(color, opacity * (1 - in)));
		}
		face.draw(g, value, x - face.width(value, size) * align, y + (1 - in) * 6, size, fade(color, opacity * in));
	}

	void text(GuiGraphics g, String value, float x, float y, float size, int color) {
		MEDIUM.draw(g, value, x, y, size, fade(color));
	}

	boolean over(float x, float y, float w, float h) {
		return !closing && my >= clipTop && my < clipBottom && mx >= x && mx < x + w && my >= y && my < y + h;
	}

	void click(float x, float y, float w, float h, Runnable action) {
		click(x, y, w, h, 0, action);
	}

	private void click(float x, float y, float w, float h, int button, Runnable action) {
		float top = Math.max(y, clipTop);
		regions.add(new Region(x, top, w, Math.min(y + h, clipBottom) - top, button, action));
	}

	private void knob(GuiGraphics g, float x, float y, float w, float h) {
		shadow(g, x, y + 1, w, h, h / 2, 3, fade(0x50000000));
		rect(g, x, y, w, h, h / 2, -1);
	}

	/** Text and icons on top of the accent color; bright accents need dark ones. */
	private int onAccent() {
		return (accent >> 16 & 255) * 0.3F + (accent >> 8 & 255) * 0.59F + (accent & 255) * 0.11F > 170 ? 0xff1c1c1e : -1;
	}

	/** Rounded app-style icon of a module. */
	private void appIcon(GuiGraphics g, int index, float x, float y, float size) {
		IceUi.appIcon(g, index == IOS ? null : APP_ICONS[index], APP_COLORS[index], x, y, size, opacity);
		if (index == IOS) {
			float w = size * 0.32F, h = size * 0.58F, px = x + (size - w) / 2, py = y + (size - h) / 2, edge = size * 0.05F;
			rect(g, px, py, w, h, size * 0.09F, -1);
			rect(g, px + edge, py + edge, w - 2 * edge, h - 2 * edge, size * 0.05F, APP_COLORS[index] | 0xff000000);
			rect(g, px + w * 0.34F, py + 2 * edge, w * 0.32F, edge, edge / 2, -1);
		}
	}

	private void drawSwitch(GuiGraphics g, float x, float y, float on) {
		if (!ios()) {
			rect(g, x, y, 34, 20, 10, ARGB.srgbLerp(on, ARGB.srgbLerp(0.18F, background, -1), accent));
			rect(g, x + 3 + 14 * on, y + 3, 14, 14, 7, ARGB.srgbLerp(on, -7435620, -1));
			if (Holiday.active() && on > 0.05F) Holiday.hat(g, x + 3 + 14 * on, y + 3, on, opacity);
			return;
		}
		rect(g, x, y, 34, 20, 10, ARGB.srgbLerp(on, 0x52a0a0aa, accent));
		float stretch = 3 * Mth.sin(on * Mth.PI);
		knob(g, x + 2 + (10 - stretch) * on, y + 2, 20 + stretch, 16);
		if (Holiday.active() && on > 0.05F) Holiday.hat(g, x + 5 + 10 * on, y + 3, on, opacity);
	}

	/** Size of the window with everything beside it. */
	float wide() {
		return 800 + 246 * ease("layout:side", page >= 0 ? 1 : 0, 10);
	}

	float tall() {
		return 504;
	}

	/** Runs once the menu has faded out. */
	void closed() {
		super.onClose();
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		if (minecraft.level != null) {
			g.nextStratum();
			if (config.menuBackground == 1) g.blurBeforeThisStratum();
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		long now = System.nanoTime();
		dt = Math.min(0.1F, (now - frame) * 1E-9F);
		frame = now;
		regions.clear();
		hovered = null;
		float phase = Math.min(1, (now - transitionStarted) / 2.2E8F);
		alpha = Mth.lerp(transition(phase), transitionFrom, closing ? 0F : 1F);
		if (closing && phase == 1) {
			closed();
			return;
		}
		opacity = alpha;
		float size = ease("size", (float)config.menuScale, 10);
		float w = wide(), h = tall();
		float guiScale = minecraft.getWindow().getGuiScale();
		float inset = 32 / guiScale;
		unit = Math.max(0.05F, Math.min(size / guiScale, Math.min((width - inset) / w, (height - inset) / h))) * (closing || !ios() ? 0.94F + 0.06F * alpha : 0.86F + 0.14F * spring("open", 1));
		ox = (width - w * unit) / 2;
		oy = (height - h * unit) / 2;
		mx = (mouseX - ox) / unit;
		my = (mouseY - oy) / unit;
		gradientAngle = (gradientAngle + dt * (float) (config.menuGradientSpeed * Math.PI / 4)) % Mth.TWO_PI;
		captureBlur((float) config.menuBlur);
		float progress = wipeFrom < 0 ? 1 : (now - wipeStarted) / 1.6E9F;
		if (progress >= 1) wipeFrom = -1;
		float wiped = Mth.clamp((progress - 0.1F) / 0.72F, 0, 1);
		wiped = wiped < 0.5F ? 4 * wiped * wiped * wiped : 1 - (float) Math.pow(2 - 2 * wiped, 3) / 2;
		if (config.menuBackground == 2) triangles(g, fade(accent()));
		if (Holiday.active()) Holiday.background(g, width, height, alpha * wiped);
		if (wipeFrom >= 0) {
			IceUi.shown = wipeFrom;
			if (Holiday.active()) Holiday.background(g, width, height, alpha * (1 - wiped));
			IceUi.shown = -1;
		}
		g.pose().pushMatrix();
		g.pose().translate(ox, oy);
		g.pose().scale(unit, unit);
		if (wipeFrom < 0) {
			drawMenu(g, now);
		} else {
			int line = Math.round(33 + 787 * wiped);
			g.enableScissor(-300, -200, line, 800);
			drawMenu(g, now);
			g.disableScissor();
			// The same menu again in the old theme, on the side the line has not reached.
			dt = 0;
			regions.clear();
			g.enableScissor(line, -200, 1400, 800);
			IceUi.shown = wipeFrom;
			drawMenu(g, now);
			IceUi.shown = -1;
			g.disableScissor();
			opacity = alpha;
			Holiday.wipeLine(g, line, progress, alpha);
		}
		g.pose().popMatrix();
	}

	void colors() {
		accent = accent();
		background = background();
		rail = rail();
		// Grey text disappears on the colorful holiday windows.
		muted = Holiday.active() ? 0xffc9c5cf : ios() ? 0xacebebf5 : MUTED;
		faint = Holiday.active() ? 0xffaaa6b2 : ios() ? 0x8cebebf5 : -9276551;
		opacity = alpha;
	}

	void drawMenu(GuiGraphics g, long now) {
		colors();
		panel(g, 0, 0, 800, 504, background, 587202559);
		if (Holiday.active()) Holiday.wash(g, alpha);
		drawRail(g);
		float elapsed = (frame - entranceStarted) * 1E-9F;
		float content = 1 - (float)Math.exp(-11 * elapsed);
		opacity = alpha * content;
		g.pose().pushMatrix();
		g.pose().translate(0, 10 * (1 - content));
		String title = editor != null ? editor.name : searching ? "Search" : CATEGORIES[category];
		String subtitle = page == 5 ? "Search by name or ID. Changes apply immediately." : editor != null ? "Search block IDs and click to toggle." : searching ? "Results for \""+query+"\"" : ABOUT[category];
		// The snow on holiday themes hangs into the top of the window.
		int large = Holiday.active() || !ios() ? 21 : 26;
		BOLD.draw(g, title, 86, 37 - large, large, fade(-1));
		text(g, subtitle, 86, ios() ? 44 : 43, 11.5F, muted);
		if (editor == null && category < THEME_TAB) drawCountChip(g, 96 + BOLD.width(title, large));
		drawSearch(g, now);
		if (editor != null) drawEditor(g);
		else if (category == THEME_TAB) drawThemes(g);
		else if (category == SETTINGS) drawSettings(g);
		else drawPanelRows(g, elapsed);
		drawFooterButtons(g);
		if (ios()) rect(g, 330, 496, 140, 3, 1.5F, 0x60ffffff);
		g.pose().popMatrix();
		opacity = alpha;
		if (page >= 0) drawPopover(g);
		opacity = alpha;
		if (Holiday.active()) {
			// The snow lies on top of the outline.
			if (page >= 0) Holiday.border(g, paneX, 240, 504, alpha * ease("pop:in", 1, 11));
			Holiday.decorations(g, page >= 0 && ease("pop:in", 1, 11) > 0.9F ? paneX + 240 : 800, alpha);
		}
		if (picker != null) drawPicker(g);
		else if (options) drawOptions(g);
		else drawRailLabel(g);
		opacity = alpha;
	}

	private void drawRailLabel(GuiGraphics g) {
		int hovered = -1;
		for (int i = 0; i < ICONS.length; i++) {
			if (over(9, 67 + i * 44, 48, 40)) hovered = i;
		}
		boolean avatar = minecraft.player != null && over(14, 449, 38, 38);
		if (hovered >= 0 || avatar) {
			railLabel = hovered >= 0 ? 87 + hovered * 44 : 468;
			railText = avatar ? minecraft.player.getName().getString() : hovered == SEARCH ? "Search" : CATEGORIES[hovered];
		}
		float show = ease("rail:label", hovered >= 0 || avatar ? 1 : 0, 14);
		if (show < 0.02F) {
			words.remove("rail:text");
			eases.put("rail:labely", (float) railLabel);
			eases.put("rail:labelw", MEDIUM.width(railText, 12) + 20);
			return;
		}
		float y = ease("rail:labely", railLabel, 16), w = ease("rail:labelw", MEDIUM.width(railText, 12) + 20, 16);
		float x = 62 + 4 * show;
		opacity = alpha * show;
		panel(g, x, y - 13, w, 26, rail, 0x1affffff);
		g.enableScissor((int) x, (int) y - 13, (int) (x + w), (int) y + 13);
		swap(g, MEDIUM, "rail:text", railText, x + 10, y - 6, 12, -1, 0);
		g.disableScissor();
	}

	private void drawPicker(GuiGraphics g) {
		float x = paneX + 16, y = 215;
		float in = ease("picker", 1, 16);
		opacity = alpha * in;
		regions.clear();
		panel(g, x - 8, y - 36, 224, 192, background, 0x44ffffff);
		text(g, picker.label, x, y - 26, 13, -1);
		ICON.draw(g, "\uea1e", x + 190, y - 26, 14, fade(muted));
		int hue = fade(java.awt.Color.HSBtoRGB(hsb[0], 1, 1)), white = fade(-1), black = fade(0xff000000);
		Batch b = new Batch(g).gradient(x, y, 208, 96, 6, white, hue, hue, white).gradient(x, y, 208, 96, 6, 0, 0, black, black);
		for (int i = 0; i < 6; i++) {
			int from = fade(java.awt.Color.HSBtoRGB(i / 6F, 1, 1)), to = fade(java.awt.Color.HSBtoRGB((i + 1) / 6F, 1, 1));
			b.part(x + i * 208 / 6F, y + 103, 208 / 6F, 10, x, y + 103, 208, 10, 5, 0, from, to, to, from);
		}
		b.draw(g);
		shape(g, x + hsb[1] * 208 - 5, y + 96 * (1 - hsb[2]) - 5, 10, 10, 5, true, fade(-1));
		rect(g, x + 208 * hsb[0] - 2, y + 101, 4, 14, 2, -1);
		click(x, y, 208, 96, () -> { pickDrag = 1; updateColor(); });
		click(x, y + 100, 208, 16, () -> { pickDrag = 2; updateColor(); });
		for (int i = 0; i < COLORS.length; i++) {
			int color = COLORS[i];
			rect(g, x + i * 21, y + 125, 17, 17, 8, color|0xff000000);
			click(x + i * 21, y + 125, 17, 17, () -> { picker.update.accept(color); picker = null; });
		}
	}

	private void updateColor() {
		float v = Mth.clamp((mx - paneX - 16) / 208, 0, 1);
		if (pickDrag == 2) hsb[0] = v;
		else {
			hsb[1] = v;
			hsb[2] = 1 - Mth.clamp((my - 215) / 96, 0, 1);
		}
		picker.update.accept(java.awt.Color.HSBtoRGB(hsb[0], hsb[1], hsb[2])&0xffffff);
	}

	private void drawOptions(GuiGraphics g) {
		regions.clear();
		float x = paneX + 16;
		float in = ease("options", 1, 16);
		opacity = alpha * in;
		float y = 120 + 6 * (1 - in);
		panel(g, x - 4, y, 216, MODES.length * 27 + 8, background, 0x44ffffff);
		for (int i = 0; i < MODES.length; i++) {
			int index = i;
			float top = y + 4 + i * 27;
			if (over(x, top, 208, 27) || config.mode == i) rect(g, x, top, 208, 27, 7, 0x24ffffff);
			text(g, MODES[i], x + 10, top + 6, 12.5F, config.mode == i ? accent : -1);
			click(x, top, 208, 27, () -> { config.mode = index; if (page == 5) editor.filter(editor.query); options = false; sound("boolean_value", 0.95F + 0.0375F * index); });
		}
	}

	private void drawRail(GuiGraphics g) {
		int corner = ios() ? 23 : 10;
		if (Holiday.active() || !ios()) surface(g, 7, 7, 52, 490, corner, rail);
		else rect(g, 7, 7, 52, 490, corner, 0x1cffffff);
		shape(g, 7, 7, 52, 490, corner, true, fade(ios() ? 0x18ffffff : 0x10ffffff));
		logo(g, 12, 12, 42, opacity);
		int line = fade(0x24ffffff);
		new Batch(g).gradient(15, 61, 18, 1, 0, 0xffffff, line, line, 0xffffff).gradient(33, 61, 18, 1, 0, line, 0xffffff, 0xffffff, line).draw(g);
		rect(g, 28, 61, 10, 1, 0, accent);
		rect(g, 20, 109, 24, 1, 0, 0x24ffffff);
		int current = searching ? SEARCH : category;
		float y = ios() ? spring("rail:slide", 70 + current * 44) : ease("rail:slide", 70 + current * 44, 13);
		if (!ios()) rect(g, 3, y + 9, 3, 16, 1.5F, accent);
		rect(g, 15, y, 34, 34, ios() ? 12 : 10, ios() ? accent : deep());
		for (int i = 0; i < ICONS.length; i++) {
			int index = i;
			int top = 70 + i * 44;
			float hover = ease("rail:"+i, over(15, top, 34, 34) ? 1 : 0, 16);
			rect(g, 15, top, 34, 34, ios() ? 12 : 10, Math.round(18 * hover)<<24|0xffffff);
			ICON.draw(g, ICONS[i], 32 - ICON.width(ICONS[i], 17) / 2, top + 8, 17, fade(ARGB.srgbLerp(ease("rail:on"+i, current == i ? 1 : 0, 10), ARGB.srgbLerp(hover * 0.8F, muted, -1777931), ios() ? onAccent() : light())));
			click(9, top - 3, 48, 40, () -> {
				category(index == SEARCH ? ALL : index);
				searching = index == SEARCH;
			});
		}
		if (minecraft.player != null) {
			float ring = ease("avatar", over(14, 449, 38, 38) ? 1 : 0, 16), grow = 2.5F + 0.8F * ring;
			shape(g, 17 - grow, 452 - grow, 32 + 2 * grow, 32 + 2 * grow, 16 + grow, true, fade(accent, opacity * (0.55F + 0.45F * ring)));
			g.blit(MenuDraw.AVATAR, minecraft.player.getSkin().body().texturePath(), 17, 452, 0, 0, 32, 32, 32, 32, fade(-1));
			rect(g, 38, 473, 12, 12, 6, rail | 0xff000000);
			rect(g, 40, 475, 8, 8, 4, 0xff49df93);
		}
	}

	private void drawPanelRows(GuiGraphics g, float elapsed) {
		float base = opacity;
		List<Integer> shown = shownModules();
		int hidden = Math.max(0, (shown.size() + 1) / 2 - GRID_ROWS);
		moduleRow = Mth.clamp(moduleRow, 0, hidden);
		float scroll = ease("grid:row", moduleRow, 12);
		clipTop = 62;
		clipBottom = 473;
		g.enableScissor(70, 62, 798, 473);
		for (int i = 0; i < shown.size(); i++) {
			float y = 70 + 68 * (i / 2 - scroll);
			if (y < 0 || y > 473) continue;
			float r = reveal(elapsed, Math.max(0, i - moduleRow * 2));
			opacity = base * r;
			drawPanelRow(g, 86 + 351 * (i % 2), y + 6 * (1 - r), shown.get(i));
		}
		g.disableScissor();
		clipTop = -1000;
		clipBottom = 1000;
		opacity = base;
		if (hidden > 0) {
			float bar = 398F * GRID_ROWS / (GRID_ROWS + hidden), y = 70 + (398 - bar) * scroll / hidden;
			rect(g, 785, y, 3, bar, 1.5F, 0x67ffffff);
			if (Holiday.active()) Holiday.candyBar(g, 785, y, 3, bar, opacity);
		}
		opacity = base;
		if (shown.isEmpty()) text(g, "No matching modules", 86, 78, 13, -6514514);
		String[] parts = {Integer.toString(NAMES.length), " modules", "Left click", "  on / off", "Right click", "  settings"};
		float x = 86;
		for (int i = 0; i < parts.length; i++) {
			if (i > 0 && i % 2 == 0) {
				rect(g, x + 12, 479, 1, 12, 0, 0x26ffffff);
				x += 24;
			}
			text(g, parts[i], x, 478, 11.5F, i % 2 == 0 ? -2698526 : -8488304);
			x += MEDIUM.width(parts[i], 11.5F);
		}
	}

	private void drawPanelRow(GuiGraphics g, float x, float y, int index) {
		float scale = ios() ? 1 - 0.09F * spring("press:"+index, 0) : 1;
		g.pose().pushMatrix();
		g.pose().translate((x + 170.5F) * (1 - scale), (y + 29) * (1 - scale));
		g.pose().scale(scale);
		Toggle module = index == 5 ? null : (Toggle)modules.get(index).getFirst();
		float on = ease("knob:"+index, module != null && module.state.getAsBoolean() ? 1 : 0, 14);
		float hover = ease("row:"+index, over(x, y, 341, 58) ? 1 : 0, 16);
		float pick = ease("open:"+index, page == index ? 1 : 0, 14);
		cell(g, x, y, 341, 58, ARGB.srgbLerp(pick, 0x12ffffff, accent&0xd9ffffff));
		rect(g, x, y, 341, 58, cardRadius(), Math.round(14 * hover) << 24 | 0xffffff);
		int inset = ios() ? 57 : 16;
		if (ios()) appIcon(g, index, x + 12, y + 12, 34);
		text(g, NAMES[index], x + inset, y + 13, 14, -1);
		String found = searching && !query.isEmpty() && !matches(NAMES[index] + " " + DESC[index]) ? matchingSetting(index) : null;
		marquee(g, found != null ? "Setting: " + found : DESC[index], x + inset, y + 34, 325 - inset, 11.5F, found != null ? accent : muted);
		KeyMapping own = PackedIceMiner.MODULE_KEYS.get(Config.MODULES[index]);
		for (Setting row : modules.get(index)) {
			if (row instanceof Keybind key && key.mapping != PackedIceMiner.GUI_KEY && !key.mapping.isUnbound() && (own == null || own.isUnbound() || key.mapping == own)) {
				String label = key.mapping.getTranslatedKeyMessage().getString();
				float w = Math.max(20, MEDIUM.width(label, 10.5F) + 10);
				if (w < 120) {
					rect(g, x + 285 - w, y + 11, w, 20, ios() ? 10 : 6, 0x33000000);
					text(g, label, x + 285 - (w + MEDIUM.width(label, 10.5F)) / 2, y + 15, 10.5F, -3882798);
				}
				break;
			}
		}
		if (index == 5) {
			text(g, "Edit  >", x + 285, y + 14, 12, accent);
			click(x, y, 341, 58, () -> { press(index); selectPage(5); });
		} else {
			drawSwitch(g, x + 293, y + 11, on);
			click(x, y, 341, 58, () -> { press(index); toggle(module); });
		}
		click(x, y, 341, 58, 1, () -> { press(index); selectPage(page == index ? -1 : index); });
		g.pose().popMatrix();
	}

	private void press(int index) {
		if (ios()) speeds.put("press:"+index, 14F);
	}

	private void drawThemes(GuiGraphics g) {
		for (int i = 0; i < THEMES.length; i++) {
			int index = i, x = 74 + i % 4 * 180, y = 66 + i / 4 * 62;
			float hover = ease("theme:"+i, over(x, y, 168, 52) ? 1 : 0, 16);
			IceUi.panel(g, x, y, 168, 52, ARGB.srgbLerp(0.06F * hover, BACKS[i] | 0xff000000, -1), i == theme ? accent : 0x33ffffff, opacity);
			rect(g, x + 14, y + 17, 18, 18, 9, ACCENTS[i]|0xff000000);
			text(g, THEMES[i], x + 42, y + 18, 13, -1);
			if (i >= 8) image(g, DECOR[i - 8], x + 126, y + 10, 32, fade(-1));
			click(x, y, 168, 52, () -> {
				if (index == theme) return;
				wipeFrom = theme;
				wipeStarted = frame;
				theme = config.menuTheme = index;
				sound("expand_module", 1);
			});
		}
		String[] titles = {"Glass", "Gradient", "Background"};
		String[] notes = {"", "", "Holiday Effects need a holiday theme."};
		for (int i = 0; i < 3; i++) drawColumn(g, 74 + 238 * i, 254, 216, titles[i], general.get(3 + i), notes[i]);
	}

	private void drawSettings(GuiGraphics g) {
		String[] titles = {"Menu", "Keybinds", "Profiles"};
		String[] notes = {Updater.status(), "Click a key, then press the new one. Escape clears it. Other modules have their key on their own page.", "Profiles keep every setting. Rename uses the name on your clipboard."};
		for (int i = 0; i < 3; i++) drawColumn(g, 74 + 238 * i, 66, i == 2 ? 204 : 404, titles[i], general.get(i), notes[i]);
		drawColumn(g, 550, 278, 192, "Corners & Coords", general.get(6), "");
		text(g, "Scroll over a slider for fine adjustments.", 86, 478, 11.5F, muted);
	}

	private void drawColumn(GuiGraphics g, float x, float y, float h, String title, List<Setting> rows, String note) {
		cell(g, x, y, 232, h, 0x12ffffff);
		x += 12;
		BOLD.draw(g, title, x, y + 13, 13.5F, fade(accent));
		y += 36;
		for (Setting row : rows) {
			if (ios() && row != rows.getFirst()) separator(g, x, y, 220);
			y += drawSetting(g, row, x, y);
		}
		wrap(g, note, x, y + 10);
	}

	private void separator(GuiGraphics g, float x, float y, float width) {
		rect(g, x, y - 1, width, 1, 0, 0x14ffffff);
	}

	private void drawPopover(GuiGraphics g) {
		float in = ease("pop:in", 1, 11);
		opacity = alpha * in;
		paneX = 806 - (ios() ? 26 * (1 - spring("pop:slide", 1)) : 18 * (1 - in));
		float x = paneX + 16;
		panel(g, paneX, 0, 240, 504, background, 587202559);
		if (page == 5) {
			drawRuleSettings(g, x);
			return;
		}
		Toggle master = (Toggle)modules.get(page).getFirst();
		if (ios()) {
			appIcon(g, page, x, 16, 26);
		} else {
			rect(g, x, 16, 26, 26, 8, deep());
			ICON.draw(g, ICONS[tab(page)], x + 6, 22, 14, fade(light()));
		}
		BOLD.draw(g, NAMES[page], x + 34, 20, 15, fade(-1));
		drawSwitch(g, x + 174, 19, ease("master:"+page, master.state.getAsBoolean() ? 1 : 0, 14));
		click(x, 15, 208, 28, () -> toggle(master));
		marquee(g, DESC[page], x, 52, 208, 11, muted);
		if (!ios()) rect(g, x, 76, 208, 1, 0, 0x22ffffff);
		List<Setting> rows = modules.get(page);
		float scroll = ease("pop:scroll", popScroll, 12), y = 88 - scroll;
		clipTop = 78;
		clipBottom = 447;
		g.enableScissor((int) paneX, 78, (int) paneX + 240, 447);
		if (ios() && rows.size() > 1) rect(g, x - 8, y - 4, 224, popHeight + 8, 16, 0x1cffffff);
		for (int i = 1; i < rows.size(); i++) {
			Setting row = rows.get(i);
			int h = row instanceof Slider ? 40 : row instanceof Choice choice && choice.fits() ? 52 : 30;
			if (y + h > 78 && y < 447) {
				float edge = Math.min(scroll > 0 ? (y + h - 78) / 26 : 1, scroll < popRange ? (447 - y) / 26 : 1);
				opacity = alpha * in * Mth.clamp(in * 1.6F - Math.min(i, 12) * 0.05F, 0, 1) * Mth.clamp(edge, 0, 1);
				if (ios() && i > 1) separator(g, x, y, 216);
				drawSetting(g, row, x, y);
			}
			y += h;
		}
		g.disableScissor();
		clipTop = -1000;
		clipBottom = 1000;
		opacity = alpha * in;
		popHeight = y + scroll - 88;
		popRange = Math.max(0, y + scroll - (ios() ? 441 : 447));
		popScroll = Math.min(popScroll, popRange);
		if (popRange > 0) {
			float bar = 359 * 359 / (359 + popRange), top = 88 + (359 - bar) * scroll / popRange;
			float right = x + (ios() ? 218 : 215);
			rect(g, right, top, 3, bar, 1.5F, 0x67ffffff);
			if (Holiday.active()) Holiday.candyBar(g, right, top, 3, bar, opacity);
		}
		Hud.Notification notice = Hud.latest();
		String hint = HINTS[page];
		if (page == 0 && popScroll > popRange * 0.33F && popScroll < popRange) {
			hint = "A " + WorkArea.corner(true) + "   B " + WorkArea.corner(false) + "   Fluid Guard skips ice and exposed liquids.";
		} else if (page == 0 && popRange > 0 && popScroll == popRange) {
			hint = "Uses hotbar food and offhand XP bottles. A stop also ends Auto Walk.";
		} else if (page == BUILD && BuildOutline.size() == null) {
			hint = "Type 3 numbers for the size: X, Y, Z. For example 83 26 81.";
		} else if (page == BUILD && config.buildMove == 1) {
			hint = "Hold the Move Item: the outline follows your aim. Right click locks it, and picks it up again.";
		}
		String note = notice != null && notice != previousNotice ? notice.text() : hint;
		wrap(g, note, x, 455);
	}

	/** Text that slides back and forth when it is wider than its space. */
	void marquee(GuiGraphics g, String value, float x, float y, float w, float size, int color) {
		float extra = MEDIUM.width(value, size) - w;
		if (extra <= 0) {
			text(g, value, x, y, size, color);
			return;
		}
		float travel = extra / 20, leg = travel + 1.5F;
		float at = Math.abs(frame / 1000000 % (long) (leg * 2000) / 1000F - leg);
		g.enableScissor((int) x, (int) y - 3, (int) (x + w), (int) (y + size + 5));
		text(g, value, x - extra * Mth.clamp((leg - at - 0.75F) / travel, 0, 1), y, size, color);
		g.disableScissor();
	}

	private void wrap(GuiGraphics g, String note, float x, float ty) {
		String line = "";
		for (String word : note.split(" ")) {
			if (MEDIUM.width(line + word, 10.5F) > 208) {
				text(g, line, x, ty, 10.5F, muted);
				line = "";
				ty += 13;
			}
			line += word+" ";
		}
		text(g, line, x, ty, 10.5F, muted);
	}

	/** Draws one setting and returns its height. */
	private float drawSetting(GuiGraphics g, Setting row, float x, float y) {
		if (row instanceof Slider s) {
			drawSlider(g, s, x, y, 208);
			return 40;
		}
		if (row instanceof Choice c && c.fits()) {
			text(g, c.label, x, y + 2, 12.5F, -1645840);
			rect(g, x, y + 20, 208, 26, ios() ? 13 : 9, ios() ? 0x3da0a0aa : rail);
			if (!ios()) shape(g, x, y + 20, 208, 26, 9, true, fade(0x15ffffff));
			float w = 208F / c.options.length;
			int now = c.value.getAsInt();
			String slide = "choice:"+page+":"+c.label;
			rect(g, x + (ios() ? spring(slide, now) : ease(slide, now, 16)) * w + 2, y + 22, w - 4, 22, ios() ? 11 : 7, ios() ? 0x5cffffff : deep());
			for (int k = 0; k < c.options.length; k++) {
				int index = k;
				Face face = now == k ? BOLD : MEDIUM;
				face.draw(g, c.options[k], x + (k + 0.5F) * w - face.width(c.options[k], 12) / 2, y + 26, 12, fade(now != k ? -4672314 : ios() ? -1 : light()));
				click(x + k * w, y + 20, w, 26, () -> choose(c, index));
			}
			return 52;
		}
		if (over(x, y, 208, 30)) rect(g, x - 5, y, 218, 30, ios() ? 9 : 6, 0x10ffffff);
		if (row instanceof Toggle t) {
			text(g, t.label, x, y + 7, 12.5F, -1645840);
			drawSwitch(g, x + 174, y + 5, ease("switch:"+page+":"+t.label, t.state.getAsBoolean() ? 1 : 0, 14));
			click(x, y, 208, 30, () -> toggle(t));
		} else if (row instanceof Keybind k) {
			String name = listening == k.mapping ? "Press a key" : k.mapping.isUnbound() ? "None" : k.mapping.getTranslatedKeyMessage().getString();
			value(g, x, y, k.label, name);
			click(x, y, 208, 30, () -> listening = k.mapping);
		} else if (row instanceof TextField f) {
			String text = f.value.get();
			if (typing == f) words.remove("text:"+page+f.label);
			value(g, x, y, f.label, typing == f ? text + (frame / 500000000 % 2 == 0 ? "|" : " ") : text.isEmpty() ? f.numbers ? "83 26 81" : "Type a name" : text);
			click(x, y, 208, 30, () -> typing = f);
		} else if (row instanceof Choice c) {
			value(g, x, y, c.label, c.options[c.value.getAsInt()]);
			click(x, y, 208, 30, () -> choose(c, (c.value.getAsInt() + 1) % c.options.length));
			click(x, y, 208, 30, 1, () -> choose(c, (c.value.getAsInt() < 1 ? c.options.length : c.value.getAsInt()) - 1));
		} else if (row instanceof Action a) {
			value(g, x, y, a.label, a.value.get());
			click(x, y, 208, 30, a.action);
		} else if (row instanceof ColorButton b) {
			text(g, b.label, x, y + 7, 12.5F, -1645840);
			if (ios()) rect(g, x + 188, y + 5, 20, 20, 10, b.color.getAsInt()|0xff000000);
			else rect(g, x + 179, y + 6, 29, 18, 5, b.color.getAsInt()|0xff000000);
			click(x, y, 208, 30, () -> {
				picker = b;
				int rgb = b.color.getAsInt();
				java.awt.Color.RGBtoHSB(rgb>>16&255, rgb>>8&255, rgb&255, hsb);
				eases.put("picker", 0F);
			});
		}
		return 30;
	}

	private void value(GuiGraphics g, float x, float y, String label, String value) {
		text(g, label, x, y + 7, 12.5F, -1645840);
		float size = Math.min(12, 95 / Math.max(1, MEDIUM.width(value, 1)));
		float width = MEDIUM.width(value, size);
		float box = ease("value:"+page+label, width, 16);
		int pad = ios() ? 8 : 6;
		rect(g, x + 208 - 2 * pad - box, y + 4, box + 2 * pad, 22, ios() ? 11 : 7, ios() ? 0x24ffffff : 0x18ffffff);
		swap(g, MEDIUM, "text:"+page+label, value, x + 208 - pad, y + 8, size, light(), 1);
	}

	private void drawSlider(GuiGraphics g, Slider s, float x, float y, float width) {
		text(g, s.label, x, y + 2, 12.5F, -1645840);
		String value = s.text();
		if (slider == s) words.put("text:"+page+s.label, new String[] {value, null});
		swap(g, MEDIUM, "text:"+page+s.label, value, x + width, y + 2, 12.5F, -6514514, 1);
		float ratio = ease("fill:"+page + s.label, (float)s.value, 22);
		if (ios()) {
			rect(g, x, y + 25, width, 4, 2, 0x52a0a0aa);
			rect(g, x, y + 25, 12 + (width - 24) * ratio, 4, 2, accent);
			knob(g, x + (width - 24) * ratio, y + 19, 24, 16);
		} else {
			rect(g, x, y + 24, width, 5, 2.5F, ARGB.srgbLerp(0.1F, rail | 0xff000000, -1));
			rect(g, x, y + 24, 7 + (width - 14) * ratio, 5, 2.5F, accent);
			rect(g, x + (width - 14) * ratio, y + 19.5F, 14, 14, 7, -1);
		}
		if (over(x, y, width, 39)) hovered = s;
		click(x, y + 14, width, 22, () -> {
			slider = s;
			sound("gui_click", 1);
			dragTrack = x + (ios() ? 12 : 7);
			applySlider();
		});
	}

	private void applySlider() {
		double before = slider.amount();
		slider.setValue((mx - dragTrack) / (ios() ? 184 : 194));
		if (before != slider.amount() && frame - lastTickSound > 22000000L) {
			sound("gui_slider", 0.9F + 0.35F * (float)slider.value);
			lastTickSound = frame;
		}
	}

	private void drawRuleSettings(GuiGraphics g, float x) {
		if (ios()) {
			appIcon(g, 5, x, 18, 32);
		} else {
			rect(g, x, 18, 32, 32, 10, accent & 0x30ffffff);
			ICON.draw(g, ICONS[MINER], x + 8, 26, 16, fade(accent));
		}
		BOLD.draw(g, "Mining rules", x + 42, 16, 16, fade(-1));
		text(g, config.areaMiner ? "Selected area" : config.autoWalk || config.layerMining || config.mode == 2 || config.mode == 3 ? "Schematic only" : "Nearby blocks", x + 42, 37, 11.5F, muted);
		rect(g, x, 67, 208, 1, 0, 0x24ffffff);
		value(g, x, 83, "Block type", MODES[config.mode]);
		click(x, 83, 208, 30, modeButton(config).action);
		text(g, "Only mine allowed", x, 132, 12.5F, -1);
		if (config.mode == 3) {
			text(g, "Required", x + 150, 132, 12, accent);
		} else {
			drawSwitch(g, x + 174, 127, ease("rules:allow", config.useWhitelist ? 1 : 0, 16));
			click(x, 122, 208, 30, () -> {
				config.useWhitelist = !config.useWhitelist;
				editor.filter(editor.query);
			});
		}
		boolean empty = IceMiner.emptyWhitelist();
		text(g, empty ? "Check Allow for at least one block." : IceMiner.requiresList() ? "Only checked blocks can be mined." : "Your Allow list is inactive.", x, 155, 11.5F, empty ? PEACH : muted);
		rect(g, x, 185, 208, 1, 0, 0x24ffffff);
		String[] titles = {"Never", "In schematic", "Highlight"};
		String[] lines = {"Always skip this block, even", "Allow matching blocks that the", "Show selected blocks in the"};
		String[] ends = {"when Allow is checked.", "schematic requires.", "world without changing mining."};
		for (int i = 0; i < 3; i++) {
			int y = 205 + i * 74;
			rect(g, x, y + 5, 7, 7, 3.5F, i == 0 ? 0xffff8989 : i == 1 ? PEACH : accent);
			BOLD.draw(g, titles[i], x + 16, y, 13, fade(-1));
			text(g, lines[i], x + 16, y + 21, 11.5F, muted);
			text(g, ends[i], x + 16, y + 36, 11.5F, muted);
		}
		drawSwitch(g, x + 174, 351, ease("rules:highlight", config.renderHighlights ? 1 : 0, 16));
		click(x, 345, 208, 30, () -> config.renderHighlights = !config.renderHighlights);
		boolean done = over(x, 444, 208, 38);
		if (ios()) rect(g, x, 444, 208, 38, 19, done ? ARGB.srgbLerp(0.15F, accent, -1) : accent);
		else rect(g, x, 444, 208, 38, 10, accent & (done ? 0x5affffff : 0x36ffffff));
		BOLD.draw(g, "Done", x + 104 - BOLD.width("Done", 13) / 2, 455, 13, fade(ios() ? onAccent() : accent));
		click(x, 444, 208, 38, this::back);
	}

	private void drawRules(GuiGraphics g) {
		List<List<String>> lists = List.of(config.whitelist, config.blacklist, config.included, config.highlights);
		String[] labels = {"Allow", "Never", "In schematic", "Highlight"};
		int[] centers = {439, 518, 620, 733};
		panel(g, 86, 70, 692, 354, 0x09ffffff, 0x20ffffff);
		rect(g, 98, 106, 668, 1, 0, 0x26ffffff);
		BOLD.draw(g, "Block", 100, 81, 12, fade(-3223598));
		BOLD.draw(g, "Status", 286, 81, 12, fade(-3223598));
		for (int k = 0; k < lists.size(); k++) {
			String count = Integer.toString(lists.get(k).size());
			float w = BOLD.width(labels[k], 11.5F);
			float badge = Math.max(17, MEDIUM.width(count, 10) + 8);
			float left = centers[k] - (w + 5 + badge) / 2;
			int color = k == 1 ? 0xffff8989 : k == 2 ? PEACH : accent;
			BOLD.draw(g, labels[k], left, 81, 11.5F, fade(-3223598));
			rect(g, left + w + 5, 79, badge, 17, 6, lists.get(k).isEmpty() ? 0x14ffffff : color & 0x36ffffff);
			text(g, count, left + w + 5 + (badge - MEDIUM.width(count, 10)) / 2, 82, 10, lists.get(k).isEmpty() ? muted : color);
		}
		for (int i = 0; i < editor.limit && editor.offset + i < editor.matches.size(); i++) {
			String id = editor.matches.get(editor.offset + i);
			int y = 108 + i * 35;
			boolean denied = config.blacklist.contains(id);
			boolean matches = IceMiner.matchesMode(BuiltInRegistries.BLOCK.getValue(Identifier.parse(id)));
			String result = denied ? "Blocked" : !matches ? "Wrong mode" : IceMiner.requiresList() && !config.whitelist.contains(id) ? "Not allowed" : "Eligible";
			if (i > 0) rect(g, 98, y - 1, 668, 1, 0, 0x10ffffff);
			if (over(90, y, 684, 34)) rect(g, 90, y, 684, 34, 7, 0x10ffffff);
			g.renderItem(editor.icons.get(id), 96, y + 8);
			String name = editor.names.get(id);
			text(g, name, 120, y + 9, Math.min(13, 156 / Math.max(1, MEDIUM.width(name, 1))), -1);
			int status = denied ? 0xffff8989 : result.equals("Eligible") ? 0xff79dba8 : muted;
			rect(g, 286, y + 13, 6, 6, 3, status);
			text(g, result, 299, y + 9, 12, status);
			for (int k = 0; k < lists.size(); k++) {
				List<String> list = lists.get(k);
				int x = centers[k];
				boolean on = list.contains(id);
				int color = k == 1 ? 0xffff8989 : k == 2 ? PEACH : accent;
				boolean hover = over(x - 30, y, 60, 32);
				rect(g, x - 9, y + 7, 18, 18, ios() ? 9 : 5, on ? ios() ? color : color & 0x50ffffff : hover ? 0x24ffffff : 0x08ffffff);
				shape(g, x - 9, y + 7, 18, 18, ios() ? 9 : 5, true, fade(on || hover ? color : 0x48ffffff));
				float check = ios() ? 11 : 13;
				if (on) ICON.draw(g, "\uea05", x - ICON.width("\uea05", check) / 2, y + 16 - check / 2, check, fade(ios() ? 0xff1c1c1e : color));
				click(x - 30, y, 60, 32, () -> {
					if (!list.remove(id)) list.add(id);
					editor.filter(editor.query);
				});
			}
		}
		if (editor.matches.isEmpty()) text(g, "No matching blocks", 98, 124, 13, muted);
		int total = editor.matches.size();
		text(g, total == 0 ? "0 results" : (editor.offset + 1) + " - " + Math.min(total, editor.offset + editor.limit) + " of " + total, 86, 439, 12, muted);
		rect(g, 626, 432, 152, 28, ios() ? 14 : 8, editor.onlyRules ? accent & 0x40ffffff : 0x18ffffff);
		String filter = editor.onlyRules ? "Show all blocks" : "Show my rules";
		text(g, filter, 702 - MEDIUM.width(filter, 12) / 2, 439, 12, accent);
		click(626, 432, 152, 28, () -> {
			editor.onlyRules = !editor.onlyRules;
			editor.filter(editor.query);
		});
		text(g, "Schematic blocks stay protected unless you check In schematic.", 86, 478, 11, muted);
	}

	private void drawEditor(GuiGraphics g) {
		if (page == 5) {
			drawRules(g);
			return;
		}
		for (int i = 0; i < editor.limit && editor.offset + i < editor.matches.size(); i++) {
			int index = editor.offset + i, y = 75 + i * 31;
			String id = editor.matches.get(index);
			boolean chosen = editor.selected.contains(id);
			rect(g, 86, y, 692, 28, 7, over(86, y, 692, 28) ? 0x28ffffff : 0x10ffffff);
			g.renderItem(editor.icons.get(id), 96, y + 6);
			text(g, editor.names.get(id), 120, y + 6, 13, chosen ? accent : -1);
			text(g, chosen ? "Remove" : "+ Add", 707, y + 6, 12, chosen ? accent : muted);
			click(86, y, 692, 28, () -> editor.toggle(index));
		}
		text(g, "Scroll for more blocks. Enter toggles the first result.", 86, 478, 12, muted);
	}

	private void back() {
		if (picker != null || options) { picker = null; options = false; }
		else if (page == 5) selectPage(-1);
		else if (editor != null) {
			editor = null;
			selectAll = false;
		} else if (page >= 0) selectPage(-1);
		else if (searching) category(ALL);
		else onClose();
	}

	@Override
	public void onClose() {
		if (!closing) {
			closing = true;
			sound("guiclose", 1);
			transitionStarted = System.nanoTime();
			transitionFrom = alpha;
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (closing || unit == 0) return true;
		if (listening != null) {
			if (event.button() != 0) bind(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			listening = null;
			return true;
		}
		typing = null;
		mx = (float)(event.x() - ox) / unit;
		my = (float)(event.y() - oy) / unit;
		for (Region r : regions.reversed()) {
			if (r.button == event.button() && r.contains(mx, my)) {
				r.action.run();
				return true;
			}
		}
		if (picker != null || options) { picker = null; options = false; return true; }
		if (page >= 0 && mx < paneX && editor == null) selectPage(-1);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (picker != null && pickDrag != 0) {
			mx = (float)(event.x() - ox) / unit;
			my = (float)(event.y() - oy) / unit;
			updateColor();
		} else if (slider != null) {
			mx = (float)(event.x() - ox) / unit;
			applySlider();
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		pickDrag = 0;
		slider = null;
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (picker != null || options) return true;
		if (page >= 0 && editor == null && popRange > 0 && (x - ox) / unit >= paneX) {
			// The wheel moves a long panel; arrow keys still fine-tune the slider under the mouse.
			popScroll = Mth.clamp(popScroll - 34 * (float) dy, 0, popRange);
		} else if (hovered != null) hovered.nudge((int)Math.signum(dy));
		else if (editor != null) editor.scroll(-3 * (int)Math.signum(dy));
		else moduleRow -= (int)Math.signum(dy);
		return true;
	}

	private void type(String value) {
		value = typing.numbers ? value.replaceAll("\\D+", " ").stripLeading() : value.replaceAll("\\s", "");
		typing.update.accept(value.substring(0, Math.min(32, value.length())));
		sound("type_click", 1);
	}

	private void search(String value) {
		selectAll = false;
		if (value.length() > 128) value = value.substring(0, 128);
		if (editor != null) editor.filter(value);
		else {
			query = value;
			moduleRow = 0;
			selectPage(-1);
			entranceStarted = System.nanoTime();
		}
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (typing != null) {
			if (event.isAllowedChatCharacter()) type(typing.value.get() + event.codepointAsString());
			return true;
		}
		if (listening == null && (editor != null || searching) && event.isAllowedChatCharacter()) {
			sound("type_click", 1);
			search((selectAll ? "" : editor != null ? editor.query : query) + event.codepointAsString());
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		boolean enter = event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER;
		if (listening != null) {
			bind(event.isEscape() ? listening == PackedIceMiner.GUI_KEY ? listening.getDefaultKey() : InputConstants.UNKNOWN : InputConstants.getKey(event));
			listening = null;
			return true;
		}
		if (typing != null) {
			String value = typing.value.get();
			if (enter || event.isEscape()) typing = null;
			else if (event.key() == GLFW.GLFW_KEY_BACKSPACE) type(value.substring(0, Math.max(0, value.length() - 1)));
			else if ((event.modifiers()&GLFW.GLFW_MOD_CONTROL) != 0 && event.key() == GLFW.GLFW_KEY_V) type(value + minecraft.keyboardHandler.getClipboard());
			return true;
		}
		if (event.isEscape()) back();
		else if (event.key() == GLFW.GLFW_KEY_F && (event.modifiers()&GLFW.GLFW_MOD_CONTROL) != 0 && editor == null) {
			category(ALL);
			searching = true;
		} else if (editor != null || searching) {
			String value = editor != null ? editor.query : query;
			if (PackedIceMiner.GUI_KEY.matches(event) && event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) onClose();
			else if (event.key() == GLFW.GLFW_KEY_BACKSPACE) search(selectAll ? "" : value.substring(0, Math.max(0, value.length() - 1)));
			else if ((event.modifiers()&GLFW.GLFW_MOD_CONTROL) != 0 && event.key() == GLFW.GLFW_KEY_A) selectAll = true;
			else if ((event.modifiers()&GLFW.GLFW_MOD_CONTROL) != 0 && event.key() == GLFW.GLFW_KEY_V) search((selectAll ? "" : value) + minecraft.keyboardHandler.getClipboard());
			else if (editor != null && page != 5 && enter) editor.toggle(editor.offset);
			else if (editor != null && event.key() == GLFW.GLFW_KEY_PAGE_DOWN) editor.scroll(editor.limit);
			else if (editor != null && event.key() == GLFW.GLFW_KEY_PAGE_UP) editor.scroll(-editor.limit);
		} else if (PackedIceMiner.GUI_KEY.matches(event)) onClose();
		else if (hovered != null && (event.isLeft() || event.isRight())) hovered.nudge(event.isRight() ? 1 : -1);
		return true;
	}
	private void bind(InputConstants.Key key) {
		listening.setKey(key);
		sound(listening.isUnbound() ? "bind_remove" : "bind_success", 1);
		KeyMapping.resetMapping();
		minecraft.options.save();
		String name = Component.translatable(listening.getName()).getString();
		if (listening.isUnbound()) {
			Hud.notify(name + " unbound", Hud.OFF);
			return;
		}
		Hud.notify(name + " set to " + key.getDisplayName().getString(), Hud.ON);
		for (KeyMapping other : minecraft.options.keyMappings) {
			if (other != listening && other.same(listening)) {
				Hud.notify("Key also used by " + Component.translatable(other.getName()).getString(), Hud.WARN);
				return;
			}
		}
	}

	@Override
	public void removed() {
		Config.save();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	class BlockEditor {
		private final String name;
		private final List<String> selected;
		private final Map<String, String> names = new HashMap<>();
		private final Map<String, ItemStack> icons = new HashMap<>();
		private final List<String> blocks = BuiltInRegistries.BLOCK.keySet().stream()
			.filter(id -> !BuiltInRegistries.BLOCK.getValue(id).defaultBlockState().isAir())
			.map(Identifier::toString).sorted().toList();
		private List<String> matches;
		private String query = "";
		private int offset;
		private final int limit = page == 5 ? 9 : 13;
		private boolean onlyRules;

		boolean hasRule(String id) {
			return selected.contains(id) || page == 5 && (config.blacklist.contains(id) || config.included.contains(id) || config.highlights.contains(id));
		}

		BlockEditor(String name, List<String> selected) {
			this.name = name;
			this.selected = selected;
			for (String id : blocks) {
				Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
				names.put(id, block.getName().getString());
				icons.put(id, new ItemStack(block));
			}
		}

		private int priority(String id) {
			if (page != 5) return selected.contains(id) ? 1 : 2;
			if (config.blacklist.contains(id)) return 4;
			if (config.whitelist.contains(id)) return 1;
			boolean eligible = !IceMiner.requiresList() && IceMiner.matchesMode(BuiltInRegistries.BLOCK.getValue(Identifier.parse(id)));
			if (eligible) return config.included.contains(id) ? 1 : 2;
			return hasRule(id) ? 3 : 5;
		}

		void filter(String value) {
			this.query = value;
			String text = value.strip().toLowerCase(Locale.ROOT);
			String query = text.replace(' ', '_');
			String exact = query.contains(":") ? query : "minecraft:" + query;
			matches = blocks.stream().filter(id -> !onlyRules || hasRule(id)).filter(id -> id.contains(query) || names.get(id).toLowerCase(Locale.ROOT).contains(text))
				.sorted(Comparator.<String>comparingInt(id -> id.equals(exact) || names.get(id).equalsIgnoreCase(text) ? 0 : priority(id))
					.thenComparing(id -> page == 5 ? names.get(id) : id, String.CASE_INSENSITIVE_ORDER)).toList();
			offset = 0;
		}

		void scroll(int change) {
			offset = Mth.clamp(offset + change, 0, Math.max(0, matches.size() - limit));
		}

		void toggle(int index) {
			if (index < matches.size()) {
				String id = matches.get(index);
				if (!selected.remove(id)) {
					selected.add(id);
				}
			}
		}

	}

	private class Slider implements Setting {
		private final String label;
		private final double min, max, step;
		private final DoubleConsumer setter;
		private double value;

		Slider(String label, double min, double max, double step, double initial, DoubleConsumer setter) {
			value = position(initial, min, max);
			this.label = label;
			this.min = min;
			this.max = max;
			this.step = step;
			this.setter = setter;

		}

		public String label() {
			return label;
		}

		private static double position(double amount, double min, double max) {
			return min > 0 && max / min >= 100 ? Math.log(amount / min) / Math.log(max / min) : (amount - min) / (max - min);
		}

		private double amount() {
			double raw = min > 0 && max / min >= 100 ? min * Math.pow(max / min, value) : min + value * (max - min);
			return Math.round((min + Math.round((raw - min) / step) * step) * 100) / 100.0;
		}

		String text() {
			return step == 1 ? Integer.toString((int) amount()) : Double.toString(amount());
		}

		private void nudge(int direction) {
			setValue(position(Mth.clamp(amount() + direction * step, min, max), min, max));
		}

		private void setValue(double next) {
			value = Mth.clamp(next, 0, 1);
			setter.accept(amount());
		}
	}
}
