package dev.icebreaker;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import net.minecraft.client.Minecraft;

/** With Auto Update on, downloads a newer release from GitHub and swaps the jar once the game has closed. */
final class Updater {
	private static final String ID = "packed-ice-miner";
	private static final String LATEST = "https://api.github.com/repos/untorn/Packed-ice-miner/releases/latest";
	private static final String DOWNLOADS = "https://github.com/untorn/Packed-ice-miner/releases/download/";
	private static final int MAX_SIZE = 32 << 20;

	/** A checked download waiting next to the current jar; Fabric ignores it until it ends in .jar. */
	record Update(String version, Path old, Path staged, Path target, byte[] swapper) {}

	private static volatile Update ready;
	private static volatile String status = "";
	private static volatile boolean running;
	private static boolean told, changed;
	static boolean first;

	private Updater() {
	}

	static void init() {
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			Update update = ready;
			if (update == null) return;
			try {
				if (Config.instance.autoUpdate) install(update);
				else Files.deleteIfExists(update.staged);
			} catch (IOException e) {
				LogUtils.getLogger().warn("Could not install {}", update.version, e);
			}
		}, "Ice Miner updater"));
		first = Config.instance.lastVersion.isEmpty();
		changed = changed();
		check();
	}

	/** Whether another version ran last time; remembers this one. */
	static boolean changed() {
		String last = Config.instance.lastVersion;
		if (last.equals(version())) return false;
		Config.instance.lastVersion = version();
		Config.save();
		return !last.isEmpty();
	}

	static void toggle() {
		Config.instance.autoUpdate = !Config.instance.autoUpdate;
		check();
	}

	static String version() {
		return FabricLoader.getInstance().getModContainer(ID).orElseThrow().getMetadata().getVersion().getFriendlyString();
	}

	static String status() {
		return "Version " + version() + ". " + (Config.instance.autoUpdate ? status : "Auto Update gets new versions from GitHub.");
	}

	static void tick(Minecraft mc) {
		if (mc.player == null || mc.gui.screen() != null) return;
		if (first) {
			first = false;
			Hud.notify("Press " + PackedIceMiner.GUI_KEY.getTranslatedKeyMessage().getString() + " for Ice Miner", Hud.ON);
		}
		if (changed) {
			changed = false;
			Hud.notify("Ice Miner is now " + version(), Hud.ON);
		}
		if (ready == null || told || !Config.instance.autoUpdate) return;
		told = true;
		Hud.notify(ready.version + " installs when you quit", Hud.ON);
	}

	private static void check() {
		if (!Config.instance.autoUpdate || running || ready != null) return;
		ModOrigin origin = FabricLoader.getInstance().getModContainer(ID).orElseThrow().getOrigin();
		if (origin.getKind() != ModOrigin.Kind.PATH || !Files.isRegularFile(origin.getPaths().getFirst())) {
			status = "Updates only work from a mods folder.";
			return;
		}
		running = true;
		status = "Checking for updates.";
		Thread.ofPlatform().daemon().name("Ice Miner update check").start(() -> {
			try {
				ready = download(LATEST, DOWNLOADS, origin.getPaths().getFirst(), version());
				status = ready == null ? "You have the latest version." : ready.version + " installs when you quit.";
			} catch (Exception e) {
				LogUtils.getLogger().warn("Update check failed", e);
				status = "Could not update. It tries again next start.";
			}
			running = false;
		});
	}

	/** Returns the newer release, checked and saved next to {@code jar}, or null when there is none. */
	static Update download(String latest, String downloads, Path jar, String current) throws Exception {
		try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build()) {
			JsonObject release = JsonParser.parseString(new String(get(http, latest, 1 << 20), StandardCharsets.UTF_8)).getAsJsonObject();
			String version = release.get("tag_name").getAsString().replaceFirst("^v", "");
			// Also keeps odd characters out of the file name.
			if (!version.matches("\\d+\\.\\d+\\.\\d+")) throw new IOException("Unexpected version " + version);
			if (Version.parse(version).compareTo(Version.parse(current)) <= 0) return null;
			String name = ID + "-" + version + "-mc26.2.jar";
			JsonObject asset = null;
			for (JsonElement entry : release.getAsJsonArray("assets")) {
				if (entry.getAsJsonObject().get("name").getAsString().equals(name)) asset = entry.getAsJsonObject();
			}
			if (asset == null) throw new IOException("Release " + version + " has no " + name);
			String url = asset.get("browser_download_url").getAsString();
			if (!url.startsWith(downloads)) throw new IOException("Unexpected download address " + url);
			byte[] file = get(http, url, MAX_SIZE);
			String digest = "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file));
			if (!digest.equals(asset.get("digest").getAsString())) throw new IOException("Download does not match its checksum");
			verify(file, version);
			byte[] swapper;
			try (InputStream in = Updater.class.getResourceAsStream("UpdateSwap.class")) {
				swapper = in.readAllBytes();
			}
			try (DirectoryStream<Path> stale = Files.newDirectoryStream(jar.getParent(), ID + "-*.jar.update")) {
				for (Path path : stale) Files.delete(path);
			}
			return new Update(version, jar, Files.write(jar.resolveSibling(name + ".update"), file), jar.resolveSibling(name), swapper);
		}
	}

	private static byte[] get(HttpClient http, String url, int limit) throws IOException, InterruptedException {
		HttpResponse<InputStream> response = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
			.header("User-Agent", ID).build(), HttpResponse.BodyHandlers.ofInputStream());
		try (InputStream body = response.body()) {
			if (response.statusCode() != 200) throw new IOException(url + " answered " + response.statusCode());
			byte[] data = body.readNBytes(limit + 1);
			if (data.length > limit) throw new IOException(url + " is too large");
			return data;
		}
	}

	/** Refuses a jar that is not this mod or that would keep the game from starting, such as one for another Minecraft version. */
	private static void verify(byte[] jar, String version) throws Exception {
		JsonObject mod = null;
		try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(jar))) {
			for (ZipEntry entry; mod == null && (entry = zip.getNextEntry()) != null; ) {
				if (entry.getName().equals("fabric.mod.json")) {
					mod = JsonParser.parseString(new String(zip.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
				}
			}
		}
		if (mod == null || !mod.get("id").getAsString().equals(ID) || !mod.get("version").getAsString().equals(version)) {
			throw new IOException("Download is not " + ID + " " + version);
		}
		for (Map.Entry<String, JsonElement> need : mod.getAsJsonObject("depends").entrySet()) {
			List<JsonElement> ranges = need.getValue().isJsonArray() ? need.getValue().getAsJsonArray().asList() : List.of(need.getValue());
			ModContainer have = FabricLoader.getInstance().getModContainer(need.getKey()).orElse(null);
			boolean fits = false;
			for (JsonElement range : ranges) {
				fits |= have != null && VersionPredicate.parse(range.getAsString()).test(have.getMetadata().getVersion());
			}
			if (!fits) throw new IOException(version + " needs " + need.getKey() + " " + need.getValue());
		}
	}

	/** Starts {@link UpdateSwap}, which waits for this game to close. */
	static Process install(Update update) throws IOException {
		Path root = Files.createTempDirectory(ID);
		Path type = root.resolve("dev/icebreaker/UpdateSwap.class");
		Files.createDirectories(type.getParent());
		Files.write(type, update.swapper);
		return new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Xmx32m", "-XX:+UseSerialGC",
			"-cp", root.toString(), "dev.icebreaker.UpdateSwap", Long.toString(ProcessHandle.current().pid()),
			update.old.toAbsolutePath().toString(), update.staged.toAbsolutePath().toString(), update.target.toAbsolutePath().toString(), root.toString())
			.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
	}
}
