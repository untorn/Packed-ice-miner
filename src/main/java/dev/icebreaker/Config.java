package dev.icebreaker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public class Config {
	public static final int MIN_SPEED = 1;
	public static final int MAX_SPEED = 10;
	static final String FORMAT = "icebreaker-config-2";
	static final String MODULE_FORMAT = "icebreaker-module-config-1";
	static final String[] MODULES = {"ice_miner", "freecam", "free_look", "auto_walk", "render", "block_lists", "hud",
		"block_outline", "jump_circle", "trails", "particles", "hand_view", "no_render", "crosshair", "ambience", "china_hat", "spectate", "farm_mode", "ios_look", "privacy", "build_outline",
		"name_tags", "esp", "storage_esp", "target_effect", "flight_paths", "kill_effect", "fireflies", "wings", "item_physics", "fast_place", "order_drop", "menu"};
	static final String[] MODES = {"Packed ice", "Packed + ice", "Every extra", "Whitelist only", "Ice only"};
	static final String[] STYLES = {"Relaxed", "Direct", "Careful"};
	static final String[] REDSTONE = {"Show", "No Dust", "Hide All", "Hide Farm"};
	static final String[] VIEWS = {"First", "Third", "Front"};
	static final String[] MOVES = {"Right Click", "Follow Aim"};
	static final String[] ORDERS = {"One", "All"};
	static final String[] BACKGROUNDS = {"Clear", "Blur", "Triangles"};
	static final String[] OUTLINES = {"Lines", "Corners", "Glow"};
	static final String[] OUTLINE_COLORS = {"Theme", "Custom", "Gradient", "Rainbow"};
	static final String[] JUMPS = {"Shockwave", "Ripple"};
	static final String[] TRIGGERS = {"Land", "Jump", "Both"};
	static final String[] SHAPES = {"Stars", "Hearts", "Bloom", "Sparkle"};
	static final String[] SWINGS = {"Vanilla", "Chop", "Slash", "Push", "Flip"};
	static final String[] BOXES = {"Corners", "3D Box"};
	static final String[] TARGET_STYLES = {"Ghosts", "Ring", "Cubes"};
	static final String[] TARGET_PICKS = {"Last Hit", "Looked At"};
	static final String[] KILL_STYLES = {"Afterglow", "Scan", "Vortex", "Ascend"};
	static final String[] CROSSHAIRS = {"Circle", "Cross", "Dot"};
	static final String[] TIMES = {"Server", "Day", "Night", "Midnight", "Custom"};
	static final String[] WEATHERS = {"Server", "Clear", "Rain", "Thunder"};
	private static final int VERSION = 3;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("packed-ice-miner.json");

	public static Config instance = new Config();

	public int version = VERSION;
	public boolean areaMiner;
	public boolean showArea = true;
	public boolean layerMining;
	public boolean bottomUp;
	public boolean smartCleanup;
	public boolean fluidGuard;
	public boolean iceLast;
	public boolean autoEat;
	public boolean autoMend;
	public int hungerThreshold = 14;
	public int mendAt = 100;
	public boolean stopAttacked = true, stopLowHealth = true, stopFull;
	public double stopHearts = 4;
	public boolean smoothPath = true;
	public int sectionSize = 8;
	public int routeRetries = 3;
	public int retrySeconds = 7;
	public boolean showUnreachable = true;
	public boolean fullbright;
	public boolean zoomToggle;
	public boolean smoothZoom = true;
	public double zoomFactor = 4.0;
	public double brightness = 1.0;
	public boolean hudSplit;
	public boolean hudDiagnostics;
	public boolean hudEta;
	public boolean hudWalk = true;
	public int hudSurveyX = -1;
	public int hudSurveyY = -1;
	public double hudSurveySize = 1;
	public int hudStatsX = -1;
	public int hudStatsY = -1;
	public double hudStatsSize = 1;
	public int hudHistoryX = -1;
	public int hudHistoryY = -1;
	public double hudHistorySize = 1;
	public int hudDiagX = -1;
	public int hudDiagY = -1;
	public double hudDiagSize = 1;
	public int hudWalkX = -1;
	public int hudWalkY = -1;
	public double hudWalkSize = 1;
	public int hudToolX = -1;
	public int hudToolY = -1;
	public double hudToolSize = 1;
	public boolean silentAim;
	public boolean moveFix;
	public int mode;
	public boolean useWhitelist;
	public List<String> whitelist = new ArrayList<>();
	public List<String> included = new ArrayList<>();
	public List<String> blacklist = new ArrayList<>();
	public List<String> highlights = new ArrayList<>();
	public boolean renderExtras;
	public boolean renderHighlights;
	public boolean renderEntities;
	public boolean filled = true;
	public boolean throughBlocks = true;
	public boolean showPath = true;
	public int extraColor = 0xFF9975;
	public int highlightColor = 0xA7DCFF;
	public double opacity = 0.65;
	public double lineWidth = 2;
	public int highlightRange = 24;
	public boolean autoWalk;
	public boolean sprint = true;
	public boolean noDrops;
	public int walkStyle;
	public double turnSmooth = 5;
	public double cameraSmooth = 5;
	public boolean hudSchematic = true;
	public boolean hudHistory = true;
	public boolean hudRate = true;
	public boolean hudDurability;
	public int hudX = -1;
	public int hudY = -1;
	public double hudScale = 1;
	public double hudSize = 1;
	public boolean hudEditor = true;
	public int aimSpeed = 6;
	public int durabilityReserve = 5;
	public double flySpeed = 1;
	public double verticalSpeed = 1;
	public double flySensitivity = 1;
	public boolean scrollSpeed = true;
	public boolean smoothing = true;
	public boolean showBody = true;
	public boolean showHands = true;
	public boolean keepInput;
	public boolean lookHold = true;
	public boolean lookCamera = true;
	public boolean thirdPerson = true;
	public boolean throughWalls;
	public double lookDistance = 4;
	public boolean scrollDistance = true;
	public double lookSensitivity = 1;
	public boolean arrowControl = true;
	public double arrowSpeed = 4;
	public boolean breakEffects = true;
	public boolean rangeCircle = true;
	public boolean rangeTheme;
	public int rangeColor = 0x72C7FF;
	public double rangeWidth = 2;
	public boolean hud = true;
	public boolean notifications = true;
	public int menuTheme;
	public boolean menuSounds;
	public double menuVolume = 1;
	public boolean menuSnow = true;
	public double menuBlur = 6;
	public double menuOpacity = 0.6;
	public boolean menuBend;
	public boolean menuCards;
	public boolean menuGradient;
	public int menuGradientColor = 0x3C78FF;
	public double menuGradientStrength = 0.5;
	public double menuGradientSpeed = 1;
	public int menuBackground;
	public double menuScale = 1;
	public boolean homeScreen = true;
	public boolean menuRestyle = true;

	public boolean blockOutline;
	public int outlineStyle;
	public int outlineColors;
	public int outlineColor = 0x5CC8FF;
	public int outlineSecondColor = 0xC86BFF;
	public double outlineOpacity = 1;
	public double outlineWidth = 2;
	public double outlineFill = 0.22;
	public double outlineCorner = 0.25;
	public boolean outlineGlide = true;
	public boolean outlinePulse;
	public boolean outlineThrough;
	public boolean jumpCircle;
	public int jumpStyle;
	public int jumpTrigger;
	public double jumpRadius = 5;
	public double jumpTime = 0.9;
	public double jumpFill = 0.6;
	public boolean jumpPower = true;
	public boolean jumpTheme = true;
	public int jumpColor = 0xC850FF;
	public boolean trails;
	public double trailTime = 1.8;
	public double trailHeight = 1.5;
	public double trailOpacity = 0.6;
	public boolean trailFirstPerson = true;
	public boolean trailTheme = true;
	public int trailColor = 0x00A6FF;
	public int trailEndColor = 0xFF00E5;
	public boolean particles;
	public int particleShape;
	public int particleCount = 10;
	public double particleRadius = 12;
	public boolean particlesAround = true;
	public boolean particlesRunning;
	public boolean particlesAttack = true;
	public boolean particleGlow = true;
	public boolean particleTheme = true;
	public int particleColor = 0x00B4FF;
	public boolean handView;
	public double handSize = 0.7;
	public double handSlant = 20;
	public double handTurn;
	public double handTilt;
	public double handX;
	public double handY;
	public double handZ;
	public boolean offHandToo = true;
	public int swingTicks = 6;
	public int swingStyle;
	public boolean handSpin;
	public boolean noRender;
	public boolean hideFire = true;
	public boolean hideEntityFire = true;
	public boolean hideLavaFog = true;
	public boolean hideEffects = true;
	public boolean hideTotem = true;
	public boolean hideHurtShake = true;
	public boolean hideExplosions;
	public boolean hideScoreboard;
	public boolean hideBossBar;
	public boolean crosshair;
	public int crosshairStyle;
	public double crosshairSize = 4;
	public boolean crosshairTheme = true;
	public int crosshairColor = 0xFFFFFF;
	public boolean ambience;
	public int ambienceTime = 1;
	public int customTime = 1000;
	public int ambienceWeather = 1;
	public boolean customSky = true;
	public int skyColor = 0x1E003C;
	public boolean customFog;
	public boolean fogTheme = true;
	public int fogColor = 0xFFC0CB;
	public int fogStart = 24;
	public int fogEnd = 160;
	/** Left out of LAYOUT on purpose: a pasted config must not turn on downloads. */
	public boolean autoUpdate;
	/** Left out of LAYOUT like Auto Update, as it goes online too. */
	public boolean updateMessages = true;
	/** The mod version that last started, to tell when it changed. */
	public String lastVersion = "";
	public boolean iosLook = true;
	public boolean farmMode;
	public boolean farmTnt = true;
	public boolean farmItems = true;
	public boolean farmExplosions = true;
	public boolean farmBlocks = true;
	public double farmItemRange;
	public boolean farmXp = true;
	public boolean farmFalling = true;
	public boolean farmNotes = true;
	public boolean farmPistons = true;
	public boolean farmSounds = true;
	public int farmSoundLimit = 5;
	public int farmRedstone = 2;
	public boolean farmDelay = true;
	public String spectateName = "";
	public int spectateView = 1;
	public boolean spectateFree;
	public boolean spectateSmooth = true;
	public double spectateSmoothness = 3;
	public double spectateDistance = 4;
	public boolean spectateWalls;
	public boolean spectateControl;
	public boolean privacy;
	public boolean hideNames = true;
	public String privacyName = "Player";
	public boolean hideSkins = true;
	public String privacySkin = "";
	public boolean hideTrims = true;
	public boolean privacyEveryone;
	public boolean buildOutline;
	/** Width, height and length, as typed. */
	public String buildSize = "16 16 16";
	public String buildItem = "minecraft:wooden_pickaxe";
	public int buildMove;
	public boolean buildScroll = true;
	public boolean buildLabels = true;
	public int buildColor = 0x72CCFF;
	/** Left out of LAYOUT on purpose: a shared config must not give away where you build. */
	public boolean buildPlaced;
	public int buildX, buildY, buildZ;
	public boolean nameTags;
	public boolean tagPlayers = true;
	public boolean tagMobs;
	public boolean tagItems;
	public boolean tagArmored;
	public boolean tagHealth = true;
	public boolean tagArmor = true;
	public boolean tagHands = true;
	public double tagSize = 1;
	public double tagOpacity = 0.7;
	public boolean esp;
	public int espStyle;
	public boolean espPlayers = true;
	public boolean espMobs;
	public boolean espItems;
	public boolean espArmored;
	public boolean espTracers;
	public boolean espTheme = true;
	public int espColor = 0xC8A9FF;
	public double espWidth = 2;
	public double espFill = 0.1;
	public boolean storage;
	public int storageRange = 96;
	public boolean storageDeep;
	public boolean storageChests = true;
	public boolean storageEnder = true;
	public boolean storageShulkers = true;
	public boolean storageBarrels = true;
	public boolean storageHoppers;
	public boolean storageMachines;
	public boolean storageFurnaces;
	public boolean storageSpawners = true;
	public double storageFill = 0.2;
	public boolean targetEffect;
	public int targetStyle;
	public int targetPick;
	public double targetSpeed = 1;
	public boolean targetTheme = true;
	public int targetColor = 0xC8A9FF;
	public boolean flightPaths;
	public boolean flightThrown = true;
	public boolean flightArrows = true;
	public boolean flightAir = true;
	public boolean flightTime = true;
	public boolean flightTheme = true;
	public int flightColor = 0x72CCFF;
	public boolean killEffect;
	public int killStyle;
	public double killTime = 1;
	public boolean killMine = true;
	public boolean killPlayers;
	public boolean killTheme = true;
	public int killColor = 0xC8A9FF;
	public boolean fireflies;
	public int fireflyCount = 25;
	public double fireflyRadius = 12;
	public boolean fireflyTheme;
	public int fireflyColor = 0xF9DB64;
	public boolean wings;
	public boolean wingsEveryone;
	public double wingSize = 1;
	public double wingFill = 0.3;
	public boolean wingTheme = true;
	public int wingColor = 0xC8A9FF;
	public boolean itemPhysics;
	public boolean fastPlace;
	public int fastDelay = 1;
	public boolean fastBlocks = true;
	public boolean fastBottles = true;
	public int dropWhich;
	public int dropOrder = 1;
	public boolean dropHud = true;
	public int dropHudX = -1;
	public int dropHudY = -1;
	public double dropHudSize = 1;
	public boolean dropUntilEmpty;
	public int dropPages = 1;
	public double dropDelay = 0.1;
	public boolean chinaHat;
	public boolean hatTheme = true;
	public int hatColor = 0xC8A9FF;

	static void load() {
		if (!Files.exists(PATH)) {
			return;
		}
		try {
			JsonObject json = JsonParser.parseString(Files.readString(PATH)).getAsJsonObject();
			Config loaded = GSON.fromJson(json, Config.class);
			if (loaded != null) {
				if (!json.has("mode") && json.has("includeIce") && json.get("includeIce").getAsBoolean()) {
					loaded.mode = 1;
				}
				if (!json.has("version")) {
					// Version 1 inverted FreeLook sensitivity, ran Freecam at 3x vanilla, and had the mouse turn the player in FreeLook.
					loaded.lookSensitivity = 1;
					loaded.flySensitivity = 1;
					loaded.lookCamera = true;
				}
				if (loaded.version < 3 || !json.has("version")) {
					// Turned on once: FreeLook was broken before version 3, so an old "off" says nothing.
					loaded.thirdPerson = true;
				}
				loaded.version = VERSION;
				loaded.sanitize();
				instance = loaded;
			}
		} catch (IOException | RuntimeException e) {
			Path broken = PATH.resolveSibling(PATH.getFileName() + ".broken");
			LogUtils.getLogger().warn("Could not read {}, using defaults and keeping it as {}", PATH, broken, e);
			try {
				Files.copy(PATH, broken, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException copy) {
				LogUtils.getLogger().warn("Could not keep {}", broken, copy);
			}
		}
	}

	/** Replaces the file in one step, so a crash halfway keeps the old one. */
	static void write(Path path, String text) throws IOException {
		Path temp = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");
		try {
			Files.writeString(temp, text);
			Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
		} finally {
			Files.deleteIfExists(temp);
		}
	}

	static void reset() {
		String version = instance.lastVersion;
		instance = new Config();
		instance.lastVersion = version;
		save();
	}

	static void save() {
		try {
			write(PATH, GSON.toJson(instance));
		} catch (IOException e) {
			LogUtils.getLogger().warn("Could not save {}", PATH, e);
		}
	}

	/** Copies a setting from or to the config, like pawly module configs: snake_case names and string values. */
	private static final String[][] LAYOUT = {
		{"silent_aim=silentAim", "move_fix=moveFix", "mode=mode", "aim_speed=aimSpeed", "durability_reserve=durabilityReserve", "break_effects=breakEffects", "range_circle=rangeCircle", "range_theme=rangeTheme", "range_color=rangeColor", "range_width=rangeWidth",
			"toggle_key=@toggle", "menu_key=@menu",
			"area_miner=areaMiner", "show_area=showArea", "layer_mining=layerMining", "bottom_up=bottomUp", "smart_cleanup=smartCleanup", "fluid_guard=fluidGuard", "ice_last=iceLast", "auto_eat=autoEat", "auto_mend=autoMend", "hunger_threshold=hungerThreshold", "mend_at=mendAt", "stop_attacked=stopAttacked", "stop_low_health=stopLowHealth", "low_health=stopHearts", "stop_full=stopFull", "first_key=@first", "second_key=@second", "profile_key=@profile"},
		{"speed=flySpeed", "vertical_speed=verticalSpeed", "sensitivity=flySensitivity", "scroll_speed=scrollSpeed",
			"smoothing=smoothing", "show_body=showBody", "show_hands=showHands", "keep_movement=keepInput", "key=@freecam"},
		{"rotate_camera=lookCamera", "sensitivity=lookSensitivity", "arrow_control=arrowControl", "arrow_speed=arrowSpeed",
			"hold_key=lookHold", "third_person=thirdPerson", "through_walls=throughWalls", "distance=lookDistance",
			"scroll_distance=scrollDistance", "key=@freelook"},
		{"enabled=autoWalk", "style=walkStyle", "sprint=sprint", "no_drops=noDrops", "show_path=showPath",
			"turn_smoothing=turnSmooth", "camera_smoothing=cameraSmooth",
			"smooth_path=smoothPath", "section_size=sectionSize", "route_retries=routeRetries", "retry_seconds=retrySeconds", "show_unreachable=showUnreachable"},
		{"show_extras=renderExtras", "highlight_blocks=renderHighlights", "animals_and_items=renderEntities",
			"through_blocks=throughBlocks", "range=highlightRange", "highlights=highlights", "filled=filled", "opacity=opacity",
			"line_width=lineWidth", "extra_color=extraColor", "block_color=highlightColor",
			"fullbright=fullbright", "zoom_toggle=zoomToggle", "smooth_zoom=smoothZoom", "zoom_factor=zoomFactor", "brightness=brightness", "zoom_key=@zoom", "coords_key=@coords"},
		{"use_whitelist=useWhitelist", "whitelist=whitelist", "blacklist=blacklist", "included_blocks=included"},
		{"enabled=hud", "schematic=hudSchematic", "history=hudHistory", "rate=hudRate", "durability=hudDurability", "notifications=notifications",
			"scale=hudScale", "x=hudX", "y=hudY", "size=hudSize", "edit_in_chat=hudEditor",
			"hud_split=hudSplit", "hud_diagnostics=hudDiagnostics", "hud_eta=hudEta", "hud_walk=hudWalk", "hud_survey_x=hudSurveyX", "hud_survey_y=hudSurveyY", "hud_survey_size=hudSurveySize", "hud_stats_x=hudStatsX", "hud_stats_y=hudStatsY", "hud_stats_size=hudStatsSize", "hud_history_x=hudHistoryX", "hud_history_y=hudHistoryY", "hud_history_size=hudHistorySize", "hud_diag_x=hudDiagX", "hud_diag_y=hudDiagY", "hud_diag_size=hudDiagSize", "hud_walk_x=hudWalkX", "hud_walk_y=hudWalkY", "hud_walk_size=hudWalkSize", "hud_tool_x=hudToolX", "hud_tool_y=hudToolY", "hud_tool_size=hudToolSize"},
		{"enabled=blockOutline", "style=outlineStyle", "colors=outlineColors", "color=outlineColor", "second_color=outlineSecondColor", "opacity=outlineOpacity", "width=outlineWidth", "fill=outlineFill", "corner_length=outlineCorner", "glide=outlineGlide", "pulse=outlinePulse", "through_blocks=outlineThrough"},
		{"enabled=jumpCircle", "style=jumpStyle", "trigger=jumpTrigger", "radius=jumpRadius", "time=jumpTime", "fill=jumpFill", "bigger_falls=jumpPower", "theme=jumpTheme", "color=jumpColor"},
		{"enabled=trails", "time=trailTime", "height=trailHeight", "opacity=trailOpacity", "first_person=trailFirstPerson", "theme=trailTheme", "color=trailColor", "end_color=trailEndColor"},
		{"enabled=particles", "shape=particleShape", "count=particleCount", "radius=particleRadius", "around=particlesAround", "running=particlesRunning", "attack=particlesAttack", "glow=particleGlow", "theme=particleTheme", "color=particleColor"},
		{"enabled=handView", "size=handSize", "slant=handSlant", "turn=handTurn", "tilt=handTilt", "x=handX", "y=handY", "z=handZ", "off_hand=offHandToo", "swing_ticks=swingTicks", "swing_style=swingStyle", "spin_on_switch=handSpin"},
		{"enabled=noRender", "fire=hideFire", "entity_fire=hideEntityFire", "lava_fog=hideLavaFog", "effects=hideEffects", "totem=hideTotem", "hurt_shake=hideHurtShake", "explosions=hideExplosions", "scoreboard=hideScoreboard", "boss_bar=hideBossBar"},
		{"enabled=crosshair", "style=crosshairStyle", "size=crosshairSize", "theme=crosshairTheme", "color=crosshairColor"},
		{"enabled=ambience", "time=ambienceTime", "custom_time=customTime", "weather=ambienceWeather", "custom_sky=customSky", "sky_color=skyColor", "custom_fog=customFog", "fog_theme=fogTheme", "fog_color=fogColor", "fog_start=fogStart", "fog_end=fogEnd"},
		{"enabled=chinaHat", "theme=hatTheme", "color=hatColor"},
		{"player=spectateName", "view=spectateView", "free_look=spectateFree", "smooth_camera=spectateSmooth", "smoothness=spectateSmoothness", "distance=spectateDistance",
			"through_walls=spectateWalls", "control_my_player=spectateControl", "key=@spectate"},
		{"enabled=farmMode", "tnt=farmTnt", "dropped_items=farmItems", "explosions=farmExplosions", "block_particles=farmBlocks",
			"show_items_within=farmItemRange", "xp_orbs=farmXp", "falling_blocks=farmFalling", "notes=farmNotes", "pistons=farmPistons", "sounds=farmSounds", "sound_limit=farmSoundLimit", "redstone=farmRedstone", "delay_updates=farmDelay", "key=@farm"},
		{"enabled=iosLook"},
		{"enabled=privacy", "names=hideNames", "shown_as=privacyName", "skins=hideSkins", "skin_of=privacySkin", "armor_trims=hideTrims", "everyone=privacyEveryone"},
		{"enabled=buildOutline", "size=buildSize", "move_with=buildMove", "scroll_moves=buildScroll", "item=buildItem", "labels=buildLabels", "color=buildColor", "copy_key=@corners"},
		{"enabled=nameTags", "players=tagPlayers", "mobs=tagMobs", "dropped_items=tagItems", "armored_only=tagArmored", "health=tagHealth", "armor=tagArmor", "held_items=tagHands", "size=tagSize", "opacity=tagOpacity"},
		{"enabled=esp", "style=espStyle", "players=espPlayers", "mobs=espMobs", "dropped_items=espItems", "armored_only=espArmored", "tracers=espTracers", "theme=espTheme", "color=espColor", "width=espWidth", "fill=espFill"},
		{"enabled=storage", "range=storageRange", "below_zero=storageDeep", "chests=storageChests", "ender_chests=storageEnder", "shulkers=storageShulkers", "barrels=storageBarrels",
			"hoppers=storageHoppers", "machines=storageMachines", "furnaces=storageFurnaces", "spawners=storageSpawners", "fill=storageFill"},
		{"enabled=targetEffect", "style=targetStyle", "target=targetPick", "speed=targetSpeed", "theme=targetTheme", "color=targetColor"},
		{"enabled=flightPaths", "thrown=flightThrown", "arrows=flightArrows", "in_the_air=flightAir", "landing_time=flightTime", "theme=flightTheme", "color=flightColor"},
		{"enabled=killEffect", "style=killStyle", "length=killTime", "only_mine=killMine", "players_only=killPlayers", "theme=killTheme", "color=killColor"},
		{"enabled=fireflies", "count=fireflyCount", "radius=fireflyRadius", "theme=fireflyTheme", "color=fireflyColor"},
		{"enabled=wings", "everyone=wingsEveryone", "size=wingSize", "fill=wingFill", "theme=wingTheme", "color=wingColor"},
		{"enabled=itemPhysics"},
		{"enabled=fastPlace", "delay=fastDelay", "blocks=fastBlocks", "bottles=fastBottles"},
		{"orders=dropWhich", "order=dropOrder", "until_empty=dropUntilEmpty", "pages=dropPages", "delay=dropDelay", "show_orders=dropHud", "x=dropHudX", "y=dropHudY", "size=dropHudSize", "key=@drop", "select_key=@select_order"},
		{"theme=menuTheme", "sounds=menuSounds", "volume=menuVolume", "snow=menuSnow", "scale=menuScale", "blur=menuBlur", "opacity=menuOpacity",
			"bend=menuBend", "theme_cards=menuCards", "gradient=menuGradient", "gradient_color=menuGradientColor",
			"gradient_strength=menuGradientStrength", "gradient_speed=menuGradientSpeed", "background=menuBackground",
			"home_screen=homeScreen", "restyle_menus=menuRestyle"},
	};

	private static List<String> layout(int index) {
		List<String> entries = new ArrayList<>(List.of(LAYOUT[index]));
		if (PackedIceMiner.MODULE_KEYS.containsKey(MODULES[index])) entries.add("key=@" + MODULES[index]);
		return entries;
	}

	private static KeyMapping key(String target) {
		return switch (target) {
			case "@first" -> PackedIceMiner.FIRST_KEY;
			case "@second" -> PackedIceMiner.SECOND_KEY;
			case "@zoom" -> PackedIceMiner.ZOOM_KEY;
			case "@profile" -> PackedIceMiner.PROFILE_KEY;
			case "@coords" -> PackedIceMiner.COORDS_KEY;
			case "@corners" -> PackedIceMiner.CORNERS_KEY;
			case "@menu" -> PackedIceMiner.GUI_KEY;
			case "@toggle" -> PackedIceMiner.TOGGLE_KEY;
			case "@drop" -> PackedIceMiner.DROP_KEY;
			case "@select_order" -> PackedIceMiner.SELECT_KEY;
			case "@farm" -> PackedIceMiner.FARM_KEY;
			case "@spectate" -> PackedIceMiner.SPECTATE_KEY;
			case "@freecam" -> PackedIceMiner.FREECAM_KEY;
			case "@freelook" -> PackedIceMiner.FREELOOK_KEY;
			default -> PackedIceMiner.MODULE_KEYS.get(target.substring(1));
		};
	}

	private static String[] labels(String target) {
		return switch (target) {
			case "mode" -> MODES;
			case "walkStyle" -> STYLES;
			case "farmRedstone" -> REDSTONE;
			case "spectateView" -> VIEWS;
			case "menuBackground" -> BACKGROUNDS;
			case "buildMove" -> MOVES;
			case "dropWhich" -> ORDERS;
			case "outlineStyle" -> OUTLINES;
			case "outlineColors" -> OUTLINE_COLORS;
			case "jumpStyle" -> JUMPS;
			case "jumpTrigger" -> TRIGGERS;
			case "particleShape" -> SHAPES;
			case "swingStyle" -> SWINGS;
			case "espStyle" -> BOXES;
			case "targetStyle" -> TARGET_STYLES;
			case "targetPick" -> TARGET_PICKS;
			case "killStyle" -> KILL_STYLES;
			case "crosshairStyle" -> CROSSHAIRS;
			case "ambienceTime" -> TIMES;
			case "ambienceWeather" -> WEATHERS;
			case "menuTheme" -> IceUi.THEMES;
			default -> null;
		};
	}

	/** Every module's settings, for sharing through the clipboard. */
	public static String export() {
		JsonObject modules = new JsonObject();
		for (int i = 0; i < MODULES.length; i++) {
			modules.add(MODULES[i], settings(i));
		}
		JsonObject root = new JsonObject();
		root.addProperty("format", FORMAT);
		root.add("modules", modules);
		return COMPACT.toJson(root);
	}

	/** One module's settings, indexed like {@link #MODULES}. */
	public static String exportModule(int index) {
		JsonObject root = new JsonObject();
		root.addProperty("format", MODULE_FORMAT);
		root.addProperty("module", MODULES[index]);
		root.add("settings", settings(index));
		return COMPACT.toJson(root);
	}

	private static JsonObject settings(int index) {
		JsonObject settings = new JsonObject();
		for (String entry : layout(index)) {
			String[] parts = entry.split("=");
			settings.addProperty(parts[0], format(parts[1]));
		}
		return settings;
	}

	@SuppressWarnings("unchecked")
	private static String format(String target) {
		if (target.startsWith("@")) {
			KeyMapping mapping = key(target);
			return mapping.isUnbound() ? "none" : mapping.saveString().replace("key.keyboard.", "");
		}
		try {
			Object value = Config.class.getField(target).get(instance);
			String[] labels = labels(target);
			if (value instanceof List<?> list) {
				return String.join(",", (List<String>) list);
			}
			if (target.endsWith("Color")) {
				return String.format("#%06X", (int) value & 0xFFFFFF);
			}
			return labels != null ? labels[(int) value] : String.valueOf(value);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(target, e);
		}
	}

	private static void parse(Config config, String target, String text, Map<KeyMapping, InputConstants.Key> binds) {
		text = text.strip();
		if (target.startsWith("@")) {
			binds.put(key(target), text.equalsIgnoreCase("none") ? InputConstants.UNKNOWN
				: InputConstants.getKey(text.startsWith("key.") ? text : "key.keyboard." + text));
			return;
		}
		try {
			var field = Config.class.getField(target);
			Class<?> type = field.getType();
			String[] labels = labels(target);
			Object value;
			if (type == boolean.class) {
				if (!text.equalsIgnoreCase("true") && !text.equalsIgnoreCase("false")) {
					throw new JsonParseException(target + ": " + text);
				}
				value = text.equalsIgnoreCase("true");
			} else if (type == double.class) {
				value = Double.parseDouble(text);
			} else if (type == String.class) {
				value = text;
			} else if (type == List.class) {
				value = new ArrayList<>(Arrays.stream(text.split(",")).map(String::strip).filter(id -> !id.isEmpty()).toList());
			} else if (target.endsWith("Color")) {
				value = Integer.parseInt(text.replaceFirst("^#", ""), 16) & 0xFFFFFF;
			} else if (labels != null && indexOf(labels, text) >= 0) {
				value = indexOf(labels, text);
			} else {
				value = (int) Math.round(Double.parseDouble(text));
			}
			field.set(config, value);
		} catch (IllegalAccessException | NoSuchFieldException e) {
			throw new IllegalStateException(target, e);
		}
	}

	private static int indexOf(String[] labels, String text) {
		for (int i = 0; i < labels.length; i++) {
			if (labels[i].equalsIgnoreCase(text)) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * Applies a full or single-module config. Settings it leaves out keep their current value, and a paste
	 * with any unreadable value changes nothing. Returns how many settings were applied.
	 */
	public static int paste(String text) {
		JsonObject root = JsonParser.parseString(text.strip()).getAsJsonObject();
		String format = root.get("format").getAsString();
		Map<String, JsonObject> modules = new LinkedHashMap<>();
		if (format.equals(MODULE_FORMAT)) {
			modules.put(root.get("module").getAsString(), root.getAsJsonObject("settings"));
		} else if (format.equals(FORMAT)) {
			root.getAsJsonObject("modules").entrySet().forEach(entry -> modules.put(entry.getKey(), entry.getValue().getAsJsonObject()));
		} else {
			throw new JsonParseException("not an Ice Miner config: " + format);
		}
		Config next = GSON.fromJson(GSON.toJsonTree(instance), Config.class);
		Map<KeyMapping, InputConstants.Key> binds = new LinkedHashMap<>();
		int applied = 0;
		for (var module : modules.entrySet()) {
			int index = List.of(MODULES).indexOf(module.getKey());
			if (index < 0) {
				throw new JsonParseException("unknown module " + module.getKey());
			}
			for (String entry : layout(index)) {
				String[] parts = entry.split("=");
				if (module.getValue().has(parts[0])) {
					parse(next, parts[1], module.getValue().get(parts[0]).getAsString(), binds);
					applied++;
				}
			}
		}
		if (applied == 0) {
			throw new JsonParseException("no settings");
		}
		next.sanitize();
		instance = next;
		if (!binds.isEmpty()) {
			binds.forEach(KeyMapping::setKey);
			KeyMapping.resetMapping();
			Minecraft.getInstance().options.save();
		}
		save();
		return applied;
	}

	/** Keeps hand-edited or pasted values inside the ranges the menu allows. */
	private void sanitize() {
		sectionSize = Mth.clamp(sectionSize, 2, 32);
		routeRetries = Mth.clamp(routeRetries, 1, 8);
		retrySeconds = Mth.clamp(retrySeconds, 2, 60);
		hungerThreshold = Mth.clamp(hungerThreshold, 1, 19);
		mendAt = Mth.clamp(mendAt, 5, 500);
		stopHearts = range(stopHearts, 0.5, 9.5, 4);
		zoomFactor = range(zoomFactor, 1.5, 12, 4);
		brightness = range(brightness, 0, 1, 1);
		durabilityReserve = Mth.clamp(durabilityReserve, 5, 200);
		aimSpeed = Mth.clamp(aimSpeed, MIN_SPEED, MAX_SPEED);
		mode = Mth.clamp(mode, 0, 4);
		walkStyle = Mth.clamp(walkStyle, 0, 2);
		menuTheme = Mth.clamp(menuTheme, 0, IceUi.THEMES.length - 1);
		highlightRange = Mth.clamp(highlightRange, 4, 48);
		hudScale = range(hudScale, 0.7, 1.5, 1);
		hudSize = range(hudSize, HudEditor.MIN, HudEditor.MAX, 1);
		hudSurveySize = range(hudSurveySize, HudEditor.MIN, HudEditor.MAX, 1);
		hudStatsSize = range(hudStatsSize, HudEditor.MIN, HudEditor.MAX, 1);
		hudHistorySize = range(hudHistorySize, HudEditor.MIN, HudEditor.MAX, 1);
		hudDiagSize = range(hudDiagSize, HudEditor.MIN, HudEditor.MAX, 1);
		hudWalkSize = range(hudWalkSize, HudEditor.MIN, HudEditor.MAX, 1);
		hudToolSize = range(hudToolSize, HudEditor.MIN, HudEditor.MAX, 1);
		dropHudSize = range(dropHudSize, HudEditor.MIN, HudEditor.MAX, 1);
		flySpeed = range(flySpeed, 0.1, 50, 1);
		verticalSpeed = range(verticalSpeed, 0.2, 5, 1);
		flySensitivity = range(flySensitivity, 0.1, 2, 1);
		lookSensitivity = range(lookSensitivity, 0.1, 2, 1);
		arrowSpeed = range(arrowSpeed, 0, 10, 4);
		lookDistance = range(lookDistance, 1, 20, 4);
		turnSmooth = range(turnSmooth, 1, 10, 5);
		cameraSmooth = range(cameraSmooth, 1, 10, 5);
		opacity = range(opacity, 0.05, 1, 0.65);
		lineWidth = range(lineWidth, 1, 5, 2);
		menuVolume = range(menuVolume, 0, 1, 1);
		menuScale = range(menuScale, 0.5, 1.5, 1);
		outlineStyle = Mth.clamp(outlineStyle, 0, 2);
		outlineColors = Mth.clamp(outlineColors, 0, 3);
		jumpStyle = Mth.clamp(jumpStyle, 0, 1);
		jumpTrigger = Mth.clamp(jumpTrigger, 0, 2);
		particleShape = Mth.clamp(particleShape, 0, 3);
		particleCount = Mth.clamp(particleCount, 2, 40);
		swingTicks = Mth.clamp(swingTicks, 1, 20);
		swingStyle = Mth.clamp(swingStyle, 0, 4);
		tagSize = range(tagSize, 0.5, 2, 1);
		tagOpacity = range(tagOpacity, 0, 1, 0.7);
		espStyle = Mth.clamp(espStyle, 0, 1);
		espWidth = range(espWidth, 1, 5, 2);
		espFill = range(espFill, 0, 0.5, 0.1);
		storageRange = Mth.clamp(storageRange, 16, 256);
		storageFill = range(storageFill, 0, 0.6, 0.2);
		targetStyle = Mth.clamp(targetStyle, 0, 2);
		targetPick = Mth.clamp(targetPick, 0, 1);
		targetSpeed = range(targetSpeed, 0.2, 3, 1);
		killStyle = Mth.clamp(killStyle, 0, 3);
		killTime = range(killTime, 0.5, 2, 1);
		fireflyCount = Mth.clamp(fireflyCount, 5, 120);
		fireflyRadius = range(fireflyRadius, 4, 32, 12);
		wingSize = range(wingSize, 0.4, 1.6, 1);
		wingFill = range(wingFill, 0, 0.8, 0.3);
		fastDelay = Mth.clamp(fastDelay, 1, 4);
		dropWhich = Mth.clamp(dropWhich, 0, 1);
		dropOrder = Mth.clamp(dropOrder, 1, 45);
		dropPages = Mth.clamp(dropPages, 1, 1000);
		dropDelay = range(dropDelay, 0, 5, 0.1);
		crosshairStyle = Mth.clamp(crosshairStyle, 0, 2);
		ambienceTime = Mth.clamp(ambienceTime, 0, 4);
		ambienceWeather = Mth.clamp(ambienceWeather, 0, 3);
		customTime = Mth.clamp(customTime, 0, 24000);
		fogStart = Mth.clamp(fogStart, 0, 512);
		fogEnd = Mth.clamp(fogEnd, 0, 512);
		outlineOpacity = range(outlineOpacity, 0.1, 1, 1);
		outlineWidth = range(outlineWidth, 0.5, 5, 2);
		rangeWidth = range(rangeWidth, 0.5, 5, 2);
		outlineFill = range(outlineFill, 0, 0.8, 0.22);
		outlineCorner = range(outlineCorner, 0.1, 0.5, 0.25);
		jumpRadius = range(jumpRadius, 1, 14, 5);
		jumpTime = range(jumpTime, 0.3, 2, 0.9);
		jumpFill = range(jumpFill, 0, 1, 0.6);
		trailTime = range(trailTime, 0.4, 4, 1.8);
		trailHeight = range(trailHeight, 0.2, 2.5, 1.5);
		trailOpacity = range(trailOpacity, 0.1, 1, 0.6);
		particleRadius = range(particleRadius, 4, 32, 12);
		handSize = range(handSize, 0.2, 1.5, 0.7);
		handSlant = range(handSlant, -90, 90, 20);
		handTurn = range(handTurn, -90, 90, 0);
		handTilt = range(handTilt, -90, 90, 0);
		handX = range(handX, -1, 1, 0);
		handY = range(handY, -1, 1, 0);
		handZ = range(handZ, -1, 1, 0);
		spectateName = name(spectateName, "");
		privacyName = name(privacyName, "Player");
		privacySkin = name(privacySkin, "");
		buildSize = name(buildSize, "16 16 16");
		if (buildItem == null) buildItem = "minecraft:wooden_pickaxe";
		buildMove = Mth.clamp(buildMove, 0, 1);
		farmItemRange = range(farmItemRange, 0, 16, 0);
		farmSoundLimit = Mth.clamp(farmSoundLimit, 1, 20);
		farmRedstone = Mth.clamp(farmRedstone, 0, 3);
		spectateView = Mth.clamp(spectateView, 0, 2);
		spectateSmoothness = range(spectateSmoothness, 1, 10, 3);
		spectateDistance = range(spectateDistance, 1, 20, 4);
		menuBackground = Mth.clamp(menuBackground, 0, 2);
		menuBlur = range(menuBlur, 0, 20, 6);
		menuOpacity = range(menuOpacity, 0.1, 1, 0.6);
		menuGradientStrength = range(menuGradientStrength, 0, 1, 0.5);
		menuGradientSpeed = range(menuGradientSpeed, 0, 5, 1);
		crosshairSize = range(crosshairSize, 1, 10, 4);
		whitelist = clean(whitelist);
		included = clean(included);
		blacklist = clean(blacklist);
		highlights = clean(highlights);
	}

	private static String name(String value, String fallback) {
		if (value == null || value.isBlank()) return fallback;
		value = value.strip();
		return value.length() > 32 ? value.substring(0, 32) : value;
	}

	private static double range(double value, double min, double max, double fallback) {
		return Double.isFinite(value) ? Mth.clamp(value, min, max) : fallback;
	}

	private static List<String> clean(List<String> ids) {
		List<String> list = ids == null ? new ArrayList<>() : new ArrayList<>(ids);
		list.removeIf(Objects::isNull);
		return list;
	}
}
