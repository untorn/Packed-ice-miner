package dev.icebreaker;

import static dev.icebreaker.MenuDraw.BOLD;
import static dev.icebreaker.MenuDraw.ICON;
import static dev.icebreaker.MenuDraw.MEDIUM;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.realmsclient.RealmsMainScreen;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelSummary;

/** Takes the place of Minecraft's title screen: the frozen lake, with recent worlds and servers in the style of the menu. */
public class HomeScreen extends Screen {
	private static final String[] TABS = {"Singleplayer", "Multiplayer"};
	private record Row(String icon, int color, Identifier image, String title, String detail, Runnable action) {}
	private record Region(float x, float y, float w, float h, Runnable action) {}
	private final List<Region> regions = new ArrayList<>();
	private final Map<String, Float> eases = new HashMap<>();
	private final Map<String, FaviconTexture> icons = new HashMap<>();
	private final Map<String, byte[]> uploaded = new HashMap<>();
	private final ServerStatusPinger pinger = new ServerStatusPinger();
	private CompletableFuture<List<LevelSummary>> loading;
	private List<LevelSummary> worlds = List.of();
	private ServerList servers;
	private int tab;
	private long frame, opened;
	private float unit, mx, my, dt, opacity;

	public HomeScreen() {
		super(Component.translatable("narrator.screen.title"));
	}

	@Override
	protected void init() {
		if (servers != null) return;
		opened = frame = System.nanoTime();
		servers = new ServerList(minecraft);
		servers.load();
		try {
			loading = minecraft.getLevelSource().loadLevelSummaries(minecraft.getLevelSource().findLevelCandidates())
				.exceptionally(error -> List.of());
		} catch (LevelStorageException e) {
			loading = CompletableFuture.completedFuture(List.of());
		}
	}

	@Override
	public void tick() {
		pinger.tick();
	}

	@Override
	public void removed() {
		pinger.removeAll();
		icons.values().forEach(FaviconTexture::close);
		icons.clear();
		uploaded.clear();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		long now = System.nanoTime();
		dt = Math.min(0.1F, (now - frame) * 1E-9F);
		frame = now;
		regions.clear();
		if (loading != null && loading.isDone()) {
			worlds = loading.join().stream().sorted().limit(3).toList();
			worlds.forEach(this::loadIcon);
			loading = null;
		}
		Scene.draw(g, mouseX, mouseY, (float) Config.instance.menuBlur, false);
		unit = Math.min(width / 1280F, height / 720F);
		mx = mouseX / unit;
		my = mouseY / unit;
		float w = width / unit, h = height / unit;
		float elapsed = (now - opened) * 1E-9F;
		float in = IceUi.reveal(elapsed, 0);
		g.pose().pushMatrix();
		g.pose().scale(unit, unit);
		opacity = in;
		drawTopBar(g, w);
		// As tall as the longer tab, so switching does not move anything.
		float panelH = 54 + ease("rows", Math.max(worldRows().size(), serverRows().size()), 10) * 48 + 8, panelY = h - 64 - 50 - panelH;
		g.pose().pushMatrix();
		g.pose().translate(0, 14 * (1 - in));
		drawGreeting(g, panelY);
		drawPanel(g, 64, panelY, 420, panelH, elapsed);
		drawButtons(g, panelY + panelH + 14);
		g.pose().popMatrix();
		opacity = in;
		text(g, MEDIUM, "Minecraft " + SharedConstants.getCurrentVersion().name(), w - 64, h - 56, 11.5F, IceUi.MUTED, 1);
		boolean credits = over(w - 64 - MEDIUM.width("Copyright Mojang AB. Do not distribute!", 11.5F), h - 40, 300, 16);
		text(g, MEDIUM, "Copyright Mojang AB. Do not distribute!", w - 64, h - 40, 11.5F, credits ? -1 : IceUi.MUTED, 1);
		click(w - 64 - MEDIUM.width("Copyright Mojang AB. Do not distribute!", 11.5F), h - 40, 300, 16, () -> open(new CreditsAndAttributionScreen(this)));
		g.pose().popMatrix();
	}

	private void drawTopBar(GuiGraphicsExtractor g, float w) {
		IceUi.logo(g, 64, 34, 30, opacity);
		text(g, BOLD, "Packed Ice Miner", 102, 41, 15, -1, 0);
		text(g, MEDIUM, Updater.version(), 108 + BOLD.width("Packed Ice Miner", 15), 43, 12, IceUi.MUTED, 0);
		String clock = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
		float clockW = MEDIUM.width(clock, 12.5F) + 28;
		pill(g, w - 64 - clockW, 33, clockW, 32);
		text(g, MEDIUM, clock, w - 64 - clockW / 2, 42, 12.5F, -1, 0.5F);
		String name = minecraft.getUser().getName();
		float nameW = MEDIUM.width(name, 12.5F) + 52;
		float nameX = w - 64 - clockW - 10 - nameW;
		pill(g, nameX, 33, nameW, 32);
		ICON.draw(g, "\uea12", nameX + 14, 41, 15, fade(IceUi.accent()));
		text(g, MEDIUM, name, nameX + 36, 42, 12.5F, -1, 0);
	}

	private void drawGreeting(GuiGraphicsExtractor g, float panelY) {
		LocalDateTime now = LocalDateTime.now();
		int hour = now.getHour();
		String greeting = hour < 5 || hour >= 18 ? "Good evening" : hour < 12 ? "Good morning" : "Good afternoon";
		text(g, MEDIUM, now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)), 66, panelY - 92, 14, 0xffc9d3e6, 0);
		text(g, BOLD, greeting + ", " + minecraft.getUser().getName(), 64, panelY - 70, 38, -1, 0);
	}

	private void drawPanel(GuiGraphicsExtractor g, float x, float y, float w, float h, float elapsed) {
		int accent = IceUi.accent();
		float r = IceUi.windowRadius() * 0.8F;
		MenuDraw.shadow(g, x, y, w, h, r, 18, fade(0x40000000));
		MenuDraw.glass(g, x, y, w, h, r, IceUi.background() & 0xffffff | Math.round(255 * (float) Config.instance.menuOpacity * 0.75F) << 24, opacity);
		MenuDraw.shape(g, x, y, w, h, r, true, fade(0x26ffffff));
		float tabW = (w - 20) / 2, knob = ease("tab", tab, 14);
		MenuDraw.shape(g, x + 10, y + 10, w - 20, 34, 12, false, fade(0x30000000));
		MenuDraw.shape(g, x + 13 + knob * tabW, y + 13, tabW - 6, 28, 10, false, fade(accent));
		for (int i = 0; i < 2; i++) {
			int index = i;
			float on = 1 - Math.min(1, Math.abs(knob - i));
			int color = ARGB.srgbLerp(on, over(x + 10 + i * tabW, y + 10, tabW, 34) ? 0xffe6e6ee : IceUi.MUTED, onAccent(accent));
			text(g, BOLD, TABS[i], x + 10 + tabW * (i + 0.5F), y + 20, 12.5F, color, 0.5F);
			click(x + 10 + i * tabW, y + 10, tabW, 34, () -> tab = index);
		}
		List<Row> rows = tab == 0 ? worldRows() : serverRows();
		for (int i = 0; i < rows.size(); i++) {
			float in = IceUi.reveal(elapsed - 0.12F, i + 1);
			opacity = Math.min(opacity, 1) * in;
			drawRow(g, rows.get(i), x + 8, y + 54 + i * 48 + 8 * (1 - in), w - 16, i);
			opacity = IceUi.reveal(elapsed, 0);
		}
	}

	private void drawRow(GuiGraphicsExtractor g, Row row, float x, float y, float w, int index) {
		boolean hovered = row.action != null && over(x, y, w, 46);
		float hover = ease("row:" + tab + ":" + index, hovered ? 1 : 0, 16);
		MenuDraw.shape(g, x, y, w, 46, 12, false, fade(Math.round(26 * hover) << 24 | 0xffffff));
		if (row.image != null) {
			MenuDraw.shape(g, x + 7, y + 6, 34, 34, 9, false, fade(0x40000000));
			g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, row.image, Math.round(x + 7), Math.round(y + 6), 0, 0, 34, 34, 34, 34, fade(-1));
		} else {
			int top = fade(ARGB.srgbLerp(0.22F, row.color, -1)), bottom = fade(row.color);
			new MenuDraw.Batch(g).gradient(x + 7, y + 6, 34, 34, 10, top, top, bottom, bottom).draw(g);
			ICON.draw(g, row.icon, x + 24 - ICON.width(row.icon, 18) / 2, y + 14, 18, fade(-1));
		}
		text(g, BOLD, row.title, x + 52, y + 9, 13.5F, row.action == null ? IceUi.MUTED : -1, 0);
		text(g, MEDIUM, row.detail, x + 52, y + 27, 11.5F, IceUi.MUTED, 0);
		if (row.action != null) {
			ICON.draw(g, "\uea15", x + w - 30 + 4 * hover, y + 16, 14, fade(ARGB.srgbLerp(hover, 0x00ffffff | 0x66 << 24, IceUi.accent())));
			click(x, y, w, 46, row.action);
		}
	}

	private void drawButtons(GuiGraphicsExtractor g, float y) {
		String[][] buttons = {{"\uea14", "Options"}, {"\uea1f", "Ice Miner"}, {"\uea1e", "Quit"}};
		Runnable[] actions = {() -> open(new OptionsScreen(this, minecraft.options, false)), () -> open(new ClickGui()), minecraft::stop};
		float x = 64;
		for (int i = 0; i < buttons.length; i++) {
			float w = MEDIUM.width(buttons[i][1], 12.5F) + 52;
			float hover = ease("button:" + i, over(x, y, w, 36) ? 1 : 0, 16);
			pill(g, x, y, w, 36);
			MenuDraw.shape(g, x, y, w, 36, 18, false, fade(Math.round(30 * hover) << 24 | 0xffffff));
			ICON.draw(g, buttons[i][0], x + 15, y + 10, 16, fade(ARGB.srgbLerp(hover, 0xffd5d9e4, IceUi.accent())));
			text(g, MEDIUM, buttons[i][1], x + 38, y + 11, 12.5F, -1, 0);
			click(x, y, w, 36, actions[i]);
			x += w + 10;
		}
	}

	private List<Row> worldRows() {
		List<Row> rows = new ArrayList<>();
		rows.add(new Row("\uea13", 0x30B0C7, null, "Create New World", "Start somewhere new",
			() -> CreateWorldScreen.openFresh(minecraft, () -> minecraft.gui.setScreen(this))));
		for (LevelSummary world : worlds) {
			FaviconTexture icon = icons.get("world:" + world.getLevelId());
			String mode = world.isHardcore() ? "Hardcore" : world.getGameMode().getShortDisplayName().getString();
			// Locked, broken and linked worlds go through Minecraft's own list, which explains what is wrong with them.
			boolean simple = world.primaryActionActive() && !(world instanceof LevelSummary.SymlinkLevelSummary);
			rows.add(new Row("\uea16", 0x30C050, icon == null ? null : icon.textureLocation(), world.getLevelName(), ago(world.getLastPlayed()) + "  ·  " + mode,
				simple ? () -> minecraft.createWorldOpenFlows().openWorld(world.getLevelId(), () -> minecraft.gui.setScreen(this)) : () -> open(new SelectWorldScreen(this))));
		}
		if (loading != null) rows.add(new Row("\uea06", 0x7C7C84, null, "Loading worlds", "", null));
		rows.add(new Row("\uea06", 0x5E5CE6, null, "View All Worlds", "Play, edit and back up your worlds", () -> open(new SelectWorldScreen(this))));
		return rows;
	}

	private List<Row> serverRows() {
		List<Row> rows = new ArrayList<>();
		boolean allowed = minecraft.allowsMultiplayer();
		for (int i = 0; i < Math.min(3, servers.size()); i++) {
			ServerData server = servers.get(i);
			if (allowed) ping(server);
			FaviconTexture icon = serverIcon(server);
			rows.add(new Row("\uea01", 0xFF9500, icon == null ? null : icon.textureLocation(), server.name, allowed ? status(server) : "Multiplayer is disabled",
				allowed ? () -> ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(server.ip), server, false, null) : null));
		}
		rows.add(new Row("\uea1b", 0x0A84FF, null, "Minecraft Realms", "Your own always-on world", allowed ? () -> open(new RealmsMainScreen(this)) : null));
		rows.add(new Row("\uea06", 0x5E5CE6, null, "View All Servers", servers.size() > 3 ? servers.size() + " servers, LAN and direct connect" : "Add servers, LAN and direct connect",
			allowed ? () -> open(minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this)) : null));
		return rows;
	}

	private String status(ServerData server) {
		return switch (server.state()) {
			case INITIAL, PINGING -> "Pinging";
			case UNREACHABLE -> "Can't connect";
			case INCOMPATIBLE -> "Needs " + server.version.getString();
			case SUCCESSFUL -> server.status.getString() + " online  ·  " + server.ping + " ms";
		};
	}

	/** Asks the server for its players and icon, the way Minecraft's server list does. */
	private void ping(ServerData server) {
		if (server.state() != ServerData.State.INITIAL) return;
		server.setState(ServerData.State.PINGING);
		server.motd = Component.empty();
		server.status = Component.empty();
		Util.ioPool().execute(() -> {
			try {
				pinger.pingServer(server, () -> minecraft.execute(servers::save), () -> server.setState(
					server.protocol == SharedConstants.getCurrentVersion().protocolVersion() ? ServerData.State.SUCCESSFUL : ServerData.State.INCOMPATIBLE),
					EventLoopGroupHolder.remote(minecraft.options.useNativeTransport()));
			} catch (Exception e) {
				server.setState(ServerData.State.UNREACHABLE);
			}
		});
	}

	/** The server's icon, uploaded again when a ping brings a new one; a broken icon is dropped like in Minecraft's list. */
	private FaviconTexture serverIcon(ServerData server) {
		byte[] bytes = server.getIconBytes();
		String key = "server:" + server.ip;
		if (bytes == null) return null;
		if (bytes != uploaded.get(key)) {
			FaviconTexture icon = icons.computeIfAbsent(key, k -> FaviconTexture.forServer(minecraft.getTextureManager(), server.ip));
			try {
				icon.upload(NativeImage.read(bytes));
				uploaded.put(key, bytes);
			} catch (IOException | RuntimeException e) {
				server.setIconBytes(null);
				return null;
			}
		}
		return icons.get(key);
	}

	private void loadIcon(LevelSummary world) {
		Path path = world.getIcon();
		// Like Minecraft's list, icons that are links to other files are not read.
		if (path == null || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return;
		FaviconTexture icon = FaviconTexture.forWorld(minecraft.getTextureManager(), world.getLevelId());
		try (InputStream input = Files.newInputStream(path)) {
			icon.upload(NativeImage.read(input));
			icons.put("world:" + world.getLevelId(), icon);
		} catch (IOException | RuntimeException e) {
			icon.close();
		}
	}

	private static String ago(long time) {
		if (time <= 0) return "Never played";
		Duration since = Duration.ofMillis(Math.max(0, System.currentTimeMillis() - time));
		if (since.toMinutes() < 1) return "Just now";
		if (since.toHours() < 1) return since.toMinutes() + (since.toMinutes() == 1 ? " minute ago" : " minutes ago");
		if (since.toDays() < 1) return since.toHours() + (since.toHours() == 1 ? " hour ago" : " hours ago");
		return since.toDays() + (since.toDays() == 1 ? " day ago" : " days ago");
	}

	private void pill(GuiGraphicsExtractor g, float x, float y, float w, float h) {
		MenuDraw.shadow(g, x, y, w, h, h / 2, 10, fade(0x30000000));
		MenuDraw.glass(g, x, y, w, h, h / 2, IceUi.background() & 0xffffff | Math.round(255 * (float) Config.instance.menuOpacity * 0.75F) << 24, opacity);
		MenuDraw.shape(g, x, y, w, h, h / 2, true, fade(0x22ffffff));
	}

	private void text(GuiGraphicsExtractor g, MenuDraw.Face face, String value, float x, float y, float size, int color, float align) {
		face.draw(g, value, x - face.width(value, size) * align, y, size, fade(color));
	}

	private static int onAccent(int accent) {
		return (accent >> 16 & 255) * 0.3F + (accent >> 8 & 255) * 0.59F + (accent & 255) * 0.11F > 170 ? 0xff1c1c1e : -1;
	}

	private int fade(int color) {
		return IceUi.fade(color, opacity);
	}

	private float ease(String key, float target, float speed) {
		float v = eases.getOrDefault(key, target);
		v += (target - v) * (1 - (float) Math.exp(-dt * speed));
		if (Math.abs(target - v) < 0.0008F) v = target;
		eases.put(key, v);
		return v;
	}

	private boolean over(float x, float y, float w, float h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private void click(float x, float y, float w, float h, Runnable action) {
		regions.add(new Region(x, y, w, h, action));
	}

	private void open(Screen screen) {
		minecraft.gui.setScreen(screen);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != 0) return false;
		float x = (float) event.x() / unit, y = (float) event.y() / unit;
		for (Region region : regions.reversed()) {
			if (x >= region.x && x < region.x + region.w && y >= region.y && y < region.y + region.h) {
				AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
				region.action.run();
				return true;
			}
		}
		return false;
	}
}
