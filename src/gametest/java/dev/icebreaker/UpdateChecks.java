package dev.icebreaker;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import net.minecraft.client.Minecraft;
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

	private static void refused(String base, Path jar, String message) throws IOException {
		boolean refused = false;
		try {
			Updater.download(base + "latest", base + "files/", jar, "1.0.5");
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
	public static void fluid() {
		Fluid fluid = new Fluid(7);
		int[] before = null;
		for (int round = 0; round < 4; round++) {
			for (int i = 0; i < 150; i++) {
				if (i == 50) fluid.burst(0, 1, round * 6);
				if (i > 80) fluid.whirl(0.99F, 0.5F, 0.033F);
				fluid.stir(i % 2, 0, 1 - i % 2, 1, 0.033F, round * 6);
				fluid.step(0.033F, round * 6);
			}
			int[] now = new int[Fluid.LIGHT_W * Fluid.LIGHT_H];
			int lit = 0, full = 0;
			for (int i = 0; i < now.length; i++) {
				now[i] = fluid.pixel(i % Fluid.LIGHT_W, i / Fluid.LIGHT_W);
				if ((now[i] & 0xffffff) > 0x101010) lit++;
				if ((now[i] & 0xffffff) == 0xffffff) full++;
			}
			check(lit > now.length / 10 && full < now.length / 10, "the background is lit but not washed out: " + lit + ", " + full);
			check(!java.util.Arrays.equals(before, now), "the background keeps changing");
			before = now;
		}
		for (int i = 0; i < Fluid.DUST; i++) if (!(fluid.dustX[i] >= 0 && fluid.dustX[i] <= 1 && fluid.dustY[i] >= 0 && fluid.dustY[i] <= 1)) check(false, "the specks stay on screen");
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
			Updater.Update update = Updater.download(Updater.LATEST, Updater.DOWNLOADS, jar, "1.0.0");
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
			HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
			server.createContext("/", exchange -> {
				byte[] body = exchange.getRequestURI().getPath().equals("/latest")
					? ("{\"tag_name\":\"" + tag + "\",\"assets\":[{\"name\":\"packed-ice-miner-1.0.10-mc26.4.jar\",\"digest\":\"" + digest
						+ "\",\"browser_download_url\":\"" + address + "\"}]}").getBytes(StandardCharsets.UTF_8) : served;
				exchange.sendResponseHeaders(200, body.length);
				exchange.getResponseBody().write(body);
				exchange.close();
			});
			server.start();
			Path jar = Files.write(Files.createTempDirectory("update-check").resolve("my-ice-miner.jar"), jar("packed-ice-miner", "1.0.5", "*"));
			tag = "v1.0.10";
			address = base + "files/new.jar";
			serve(jar("packed-ice-miner", "1.0.10", "26.4.1"));
			check(Updater.download(base + "latest", base + "files/", jar, "1.0.10") == null, "the same version is not an update");
			check(Updater.download(base + "latest", base + "files/", jar, "1.0.11") == null, "an older release is not an update");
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
			Updater.Update update = Updater.download(base + "latest", base + "files/", jar, "1.0.5");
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
}
