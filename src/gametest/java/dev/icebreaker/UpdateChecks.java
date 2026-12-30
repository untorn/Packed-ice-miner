package dev.icebreaker;

import com.mojang.blaze3d.platform.InputConstants;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;

public final class UpdateChecks {
	private static byte[] served;
	private static String digest, tag, address;

	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
		System.out.println("[UpdateChecks] ok: " + message);
	}

	private static byte[] jar(String id, String version, String minecraft) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(out)) {
			zip.putNextEntry(new ZipEntry("fabric.mod.json"));
			zip.write(("{\"id\":\"" + id + "\",\"version\":\"" + version + "\",\"depends\":{\"minecraft\":\"" + minecraft
				+ "\",\"java\":\">=21\",\"fabric-api\":\"*\"}}").getBytes(StandardCharsets.UTF_8));
		}
		return out.toByteArray();
	}

	private static void serve(byte[] jar) throws Exception {
		served = jar;
		digest = "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jar));
	}

	private static Updater.Update update(String latest, String downloads, Path jar, String current) throws Exception {
		Updater.Release release = Updater.newer(latest, current);
		return release == null ? null : Updater.download(release, downloads, jar);
	}

	/** Answers like GitHub, with one release that has the given jar. */
	private static HttpServer github() throws IOException {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			byte[] body = exchange.getRequestURI().getPath().equals("/latest")
				? ("{\"tag_name\":\"" + tag + "\",\"assets\":[{\"name\":\"packed-ice-miner-" + tag.replaceFirst(".*?(?=\\d+\\.\\d+\\.\\d+$)", "") + "-mc26.4.jar\",\"digest\":\"" + digest
					+ "\",\"browser_download_url\":\"" + address + "\"}]}").getBytes(StandardCharsets.UTF_8) : served;
			exchange.sendResponseHeaders(200, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
		return server;
	}

	private static void refused(String base, Path jar, String message) throws IOException {
		boolean refused = false;
		try {
			update(base + "latest", base + "files/", jar, "1.0.5");
		} catch (Exception e) {
			refused = true;
		}
		try (var files = Files.list(jar.getParent())) {
			check(refused && files.count() == 1, message);
		}
	}

	/** A button label like a server's: an item icon, then its name. */
	private static Component icon(String item) {
		return Component.object(new AtlasSprite(Identifier.withDefaultNamespace("items"), Identifier.withDefaultNamespace("item/" + item))).append(" " + item);
	}

	/** The background stays alive, bounded and different from one moment to the next, whatever the mouse does. */
	public static void waves() {
		Waves waves = new Waves(7);
		waves.push(0.5F, 0.5F, 5, 0.75F, 1);
		int still = waves.pixel(Waves.W / 4, Waves.H / 2);
		for (int i = 0; i < 60; i++) waves.step();
		check(waves.pixel(Waves.W / 4, Waves.H / 2) != still, "a click's wave travels over the ice");
		for (int i = 0; i < 2000; i++) {
			waves.push(i % 2, 1 - i % 2, 9, 0.75F, 1);
			waves.step();
		}
		for (int i = 0; i < Waves.W * Waves.H; i++) if (waves.pixel(i % Waves.W, i / Waves.W) >>> 24 != 0xff) check(false, "the waves stay in range");
		check(Waves.color(1, 1) != Waves.color(19, 1) && Waves.color(0, 1) == Waves.color(24, 1), "the light follows the time of day");
	}

	public static void labels() {
		check(MenuSkin.plain(icon("bell").getVisualOrderText(), MenuDraw.MEDIUM) == null, "a label with an icon is left to Minecraft");
		check(MenuSkin.plain(Component.literal("Chat").withStyle(s -> s.withFont(new FontDescription.Resource(Identifier.withDefaultNamespace("alt")))).getVisualOrderText(), MenuDraw.MEDIUM) == null,
			"a label in a server's own font is left to Minecraft");
		check(MenuSkin.plain(Component.literal("Chat").append(" on").getVisualOrderText(), MenuDraw.MEDIUM).text().equals("Chat on"), "a plain label uses the menu font");
	}

	/** Fetches the real latest release as version 1.0.0 would and swaps it in for a stand-in jar. Only with -Dlive_update=true, since it goes online. */
	public static void live() {
		try {
			Path jar = Files.write(Files.createTempDirectory("ice-miner-live").resolve("packed-ice-miner-1.0.0.jar"), new byte[] {0});
			Updater.Update update = update(Updater.LATEST, Updater.DOWNLOADS, jar, "1.0.0");
			check(update != null, "the latest release " + (update == null ? "" : update.version()) + " has a jar for this Minecraft that passes its checks");
			UpdateSwap.swap(jar, update.staged(), update.target());
			check(!Files.exists(jar) && Files.size(update.target()) > 100000, "it replaces the old jar as " + update.target().getFileName());
		} catch (Exception e) {
			throw new AssertionError("the real update failed", e);
		}
	}

	public static void run() {
		check(!new Config().autoUpdate, "Auto Update is off by default");
		String original = Config.export();
		Config.paste(original.replaceFirst("\"menu\"\\s*:\\s*\\{", "$0\"autoUpdate\":\"true\",\"auto_update\":\"true\","));
		check(!Config.instance.autoUpdate, "a pasted config cannot turn on Auto Update");
		Config.instance.autoUpdate = true;
		Config.paste(original);
		check(Config.instance.autoUpdate, "pasting a config keeps Auto Update as it was");
		Config.instance.autoUpdate = false;
		Config.instance.lastVersion = "";
		check(!Updater.changed() && !Updater.changed(), "a first start is not an update");
		Updater.first = true;
		Updater.tick(Minecraft.getInstance());
		check(!Updater.first && Hud.latest().text().equals("Press Right Shift for Ice Miner"), "a first start shows the menu key");
		Config.instance.lastVersion = "1.0.1";
		check(Updater.changed() && !Updater.changed(), "a new version is announced once");
		try {
			Path config = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("packed-ice-miner.json");
			Path broken = config.resolveSibling("packed-ice-miner.json.broken");
			Files.writeString(config, "{\"mode\": 2, \"whit");
			Config before = Config.instance;
			Config.load();
			check(Config.instance == before && Files.readString(broken).equals("{\"mode\": 2, \"whit"), "a broken settings file is kept");
			Files.delete(broken);
			Config.save();
			Config.load();
			check(Config.export().equals(original), "settings survive saving and loading");
			try (var files = Files.list(config.getParent())) {
				check(files.noneMatch(f -> f.toString().endsWith(".tmp")), "saving leaves no temporary files");
			}
			HttpServer server = github();
			String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
			Path jar = Files.write(Files.createTempDirectory("update-check").resolve("my-ice-miner.jar"), jar("packed-ice-miner", "1.0.5", "*"));
			tag = "v1.0.10";
			address = base + "files/new.jar";
			serve(jar("packed-ice-miner", "1.0.10", "26.4.1"));
			check(update(base + "latest", base + "files/", jar, "1.0.10") == null, "the same version is not an update");
			check(update(base + "latest", base + "files/", jar, "1.0.11") == null, "an older release is not an update");
			address = base + "elsewhere/new.jar";
			refused(base, jar, "a download from another address is refused");
			address = base + "files/new.jar";
			digest = "sha256:00";
			refused(base, jar, "a wrong checksum is refused");
			tag = "v../../1.0.10";
			refused(base, jar, "an odd version is refused");
			tag = "v1.0.10";
			serve(jar("packed-ice-miner", "1.0.10", "1.99"));
			refused(base, jar, "a release for another Minecraft version is refused");
			serve(jar("other-mod", "1.0.10", "26.4.1"));
			refused(base, jar, "another mod is refused");

			serve(jar("packed-ice-miner", "1.0.10", "26.4.1"));
			Updater.Update update = update(base + "latest", base + "files/", jar, "1.0.5");
			server.stop(0);
			check(update != null && Files.exists(jar) && Files.exists(update.staged()) && !Files.exists(update.target()), "a newer release waits next to the current jar");
			ZipFile lock = new ZipFile(jar.toFile());
			Thread.ofPlatform().start(() -> {
				try {
					Thread.sleep(1200);
					lock.close();
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
			UpdateSwap.swap(jar, update.staged(), update.target());
			try (var files = Files.list(jar.getParent())) {
				check(files.toList().equals(java.util.List.of(update.target())) && java.util.Arrays.equals(Files.readAllBytes(update.target()), served),
					"the swap waits for the lock and leaves only the new jar");
			}
			Files.delete(update.target());
			Files.delete(jar.getParent());
		} catch (Exception e) {
			throw new AssertionError(e);
		}
	}

	/** What the chat says last, without the time and names other mods may add. */
	private static String said(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			var lines = new java.util.ArrayList<String>();
			try {
				for (var field : mc.gui.hud.getChat().getClass().getDeclaredFields()) {
					if (!List.class.isAssignableFrom(field.getType())) continue;
					field.setAccessible(true);
					for (Object line : (List<?>) field.get(mc.gui.hud.getChat())) if (line instanceof GuiMessage message) lines.add(message.content().getString());
				}
			} catch (IllegalAccessException e) {
				throw new AssertionError(e);
			}
			return String.join("|", lines.stream().filter(line -> line.startsWith("Ice Miner")).toList());
		});
	}

	/** A release that comes out while playing; runs alone with -Dupdates=true and asks a server of its own. */
	public static void chat(ClientGameTestContext context) {
		Config.instance = new Config();
		check(Config.instance.updateMessages, "messages about updates are on by default");
		context.getInput().resizeWindow(1920, 1080);
		context.runOnClient(mc -> {
			mc.options.renderDistance().set(3);
			mc.options.guiScale().set(2);
			mc.resizeGui();
			Config.instance.menuTheme = 10;
			Config.instance.menuScale = 1.2;
		});
		try (var world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender(false, 1200);
			context.waitTicks(110);
			check(said(context).isEmpty(), "nothing is said without a new release");
			HttpServer server = github();
			String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
			Path jar = Files.write(Files.createTempDirectory("update-chat").resolve("packed-ice-miner-1.0.5.jar"), new byte[] {0});
			tag = "v9.0.1";
			address = base + "files/new.jar";
			serve(jar("packed-ice-miner", "9.0.1", "*"));

			Updater.look(base + "latest", base + "files/", jar);
			context.waitTicks(5);
			String link = "Ice Miner has a new version: 9.0.1. Click here to get it.";
			check(said(context).equals(link), "without Auto Update the chat has a link: " + said(context));
			try (var files = Files.list(jar.getParent())) {
				check(files.count() == 1, "and nothing is downloaded");
			}
			Updater.look(base + "latest", base + "files/", jar);
			context.waitTicks(5);
			check(said(context).equals(link), "the same release is only announced once");
			context.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
			double[] at = context.computeOnClient(mc -> new double[] {4 + mc.font.width("Ice Miner has a new version: 9.0.1. Click"), mc.getWindow().getGuiScaledHeight() - 40 - 5});
			context.getInput().setCursorPos(at[0] * 2, at[1] * 2);
			context.waitTicks(5);
			context.takeScreenshot("update-link");
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(5);
			check(context.computeOnClient(mc -> mc.gui.screen() instanceof ConfirmLinkScreen), "a click on it asks to open the page");
			context.takeScreenshot("update-page");
			context.runOnClient(mc -> mc.gui.setScreen(null));

			context.runOnClient(mc -> Updater.toggle());
			tag = "v9.0.2";
			digest = "sha256:00";
			Updater.look(base + "latest", base + "files/", jar);
			context.waitTicks(5);
			check(said(context).startsWith("Ice Miner has a new version: 9.0.2. Click here"), "a download that fails leaves the link: " + said(context));
			tag = "v9.0.3";
			serve(jar("packed-ice-miner", "9.0.3", "*"));
			Updater.look(base + "latest", base + "files/", jar);
			context.waitTicks(5);
			check(said(context).startsWith("Ice Miner has a new version: 9.0.3. It installs when you quit.|"), "with Auto Update it says when it installs: " + said(context));
			check(Files.exists(jar.resolveSibling("packed-ice-miner-9.0.3-mc26.4.jar.update")), "and waits next to the current jar");
			context.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
			context.waitTicks(5);
			context.takeScreenshot("update-installs");
			context.runOnClient(mc -> mc.gui.setScreen(null));

			tag = "v9.0.4";
			serve(jar("packed-ice-miner", "9.0.4", "*"));
			Config.instance.updateMessages = false;
			Updater.look(base + "latest", base + "files/", jar);
			context.waitTicks(5);
			check(!said(context).contains("9.0.4") && Updater.ready.version().equals("9.0.4"), "a later release replaces the waiting one, and without messages the chat stays quiet");
			server.stop(0);
			// The game must not swap the stand-in jar when this test closes it.
			Updater.ready = null;
			context.runOnClient(mc -> mc.gui.setScreen(new ClickGui()));
			context.waitTicks(10);
			context.runOnClient(mc -> {
				try {
					var category = ClickGui.class.getDeclaredMethod("category", int.class);
					category.setAccessible(true);
					category.invoke(mc.gui.screen(), 6);
				} catch (ReflectiveOperationException e) {
					throw new AssertionError(e);
				}
			});
			context.waitTicks(30);
			context.takeScreenshot("update-settings");
			context.runOnClient(mc -> mc.gui.setScreen(null));
		} catch (Exception e) {
			throw new AssertionError("the announcement failed", e);
		}
	}
}
