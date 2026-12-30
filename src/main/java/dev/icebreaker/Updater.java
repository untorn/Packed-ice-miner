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
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/** Tells in the chat when GitHub has a newer release. With Auto Update on, downloads it and swaps the jar once the game has closed. */
final class Updater {
	private static final String ID = "packed-ice-miner";
	static final String LATEST = "https://api.github.com/repos/untorn/Packed-ice-miner/releases/latest";
	static final String DOWNLOADS = "https://github.com/untorn/Packed-ice-miner/releases/download/";
	private static final String PAGE = "https://github.com/untorn/Packed-ice-miner/releases/latest";
	private static final int MAX_SIZE = 32 << 20;
	/** GitHub answers 60 questions an hour from one address, which may have several games running. */
	private static final long PAUSE = Duration.ofMinutes(15).toMillis();

	/** A release that is newer than this version, with its jar for this Minecraft. */
	record Release(String version, JsonObject jar) {}

	/** A checked download waiting next to the current jar; Fabric ignores it until it ends in .jar. */
	record Update(String version, Path old, Path staged, Path target, byte[] swapper) {}

	static volatile Update ready;
	/** The newest release that was found; when it should be ready but isn't, it could not be downloaded. */
	static volatile String newest;
	private static volatile String status = "";
	private static volatile boolean running;
	private static boolean changed;
	private static String told;
	private static long next;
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
		newest = null;
		next = 0;
	}

	static String version() {
		return FabricLoader.getInstance().getModContainer(ID).orElseThrow().getMetadata().getVersion().getFriendlyString();
	}

	static String status() {
		return "Version " + version() + ". " + (Config.instance.autoUpdate ? status : "Auto Update gets new versions from GitHub.");
	}

	static void tick(Minecraft mc) {
		check();
		if (mc.player == null || mc.gui.screen() != null) return;
		if (first) {
			first = false;
			Hud.notify("Press " + PackedIceMiner.GUI_KEY.getTranslatedKeyMessage().getString() + " for Ice Miner", Hud.ON);
		}
		if (changed) {
			changed = false;
			Hud.notify("Ice Miner is now " + version(), Hud.ON);
		}
		String version = newest;
		// A moment after joining, or the server's own welcome would push it away.
		if (version == null || !Config.instance.updateMessages || mc.player.tickCount < 100) return;
		boolean installs = Config.instance.autoUpdate && ready != null && ready.version.equals(version);
		if ((version + installs).equals(told)) return;
		told = version + installs;
		mc.gui.hud.getChat().addClientSystemMessage(news(version, installs));
	}

	private static Component news(String version, boolean installs) {
		int accent = IceUi.accent() & 0xffffff;
		return Component.empty().append(Component.literal("Ice Miner").withStyle(style -> style.withColor(accent).withBold(true)))
			.append(" has a new version: " + version + ". ").append(installs ? Component.literal("It installs when you quit.")
				: Component.literal("Click here to get it.").withStyle(style -> style.withColor(accent).withUnderlined(true)
					.withClickEvent(new ClickEvent.OpenUrl(URI.create(PAGE))).withHoverEvent(new HoverEvent.ShowText(Component.literal(PAGE)))));
	}

	private static void check() {
		if (running || !Config.instance.autoUpdate && !Config.instance.updateMessages || System.currentTimeMillis() < next) return;
		next = System.currentTimeMillis() + PAUSE;
		ModOrigin origin = FabricLoader.getInstance().getModContainer(ID).orElseThrow().getOrigin();
		if (origin.getKind() != ModOrigin.Kind.PATH || !Files.isRegularFile(origin.getPaths().getFirst())) {
			status = "Updates only work from a mods folder.";
			return;
		}
		running = true;
		status = "Checking for updates.";
		Thread.ofPlatform().daemon().name("Ice Miner update check").start(() -> {
			look(LATEST, DOWNLOADS, origin.getPaths().getFirst());
			running = false;
		});
	}

	/** Looks for a newer release and, with Auto Update on, downloads it. */
	static void look(String latest, String downloads, Path jar) {
		boolean install = Config.instance.autoUpdate;
		try {
			Release release = newer(latest, install && ready != null ? ready.version : version());
			// One that could not be downloaded is tried again at the next start.
			if (release != null && !release.version.equals(newest)) try {
				if (install) ready = download(release, downloads, jar);
			} finally {
				// Auto Update may have been switched meanwhile; then the next look decides again.
				if (install == Config.instance.autoUpdate) newest = release.version;
			}
			status = ready != null ? ready.version + " installs when you quit." : newest != null ? "Could not install " + newest + "." : "You have the latest version.";
		} catch (Exception e) {
			LogUtils.getLogger().warn("Update check failed", e);
			status = "Could not update. It tries again later.";
		}
	}

	/** Returns the latest release if it is newer than {@code current}, or null. */
	static Release newer(String latest, String current) throws Exception {
		JsonObject release = JsonParser.parseString(new String(get(latest, 1 << 20), StandardCharsets.UTF_8)).getAsJsonObject();
		String version = release.get("tag_name").getAsString().replaceFirst("^v", "");
		// Also keeps odd characters out of the file name.
		if (!version.matches("\\d+\\.\\d+\\.\\d+")) throw new IOException("Unexpected version " + version);
		if (Version.parse(version).compareTo(Version.parse(current)) <= 0) return null;
		String name = ID + "-" + version + "-mc26.3.jar";
		for (JsonElement entry : release.getAsJsonArray("assets")) {
			if (entry.getAsJsonObject().get("name").getAsString().equals(name)) return new Release(version, entry.getAsJsonObject());
		}
		throw new IOException("Release " + version + " has no " + name);
	}

	/** Checks a release and saves it next to {@code jar}. */
	static Update download(Release release, String downloads, Path jar) throws Exception {
		String url = release.jar.get("browser_download_url").getAsString(), name = release.jar.get("name").getAsString();
		if (!url.startsWith(downloads)) throw new IOException("Unexpected download address " + url);
		byte[] file = get(url, MAX_SIZE);
		String digest = "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file));
		if (!digest.equals(release.jar.get("digest").getAsString())) throw new IOException("Download does not match its checksum");
		verify(file, release.version);
		byte[] swapper;
		try (InputStream in = Updater.class.getResourceAsStream("UpdateSwap.class")) {
			swapper = in.readAllBytes();
		}
		try (DirectoryStream<Path> stale = Files.newDirectoryStream(jar.getParent(), ID + "-*.jar.update")) {
			for (Path path : stale) Files.delete(path);
		}
		return new Update(release.version, jar, Files.write(jar.resolveSibling(name + ".update"), file), jar.resolveSibling(name), swapper);
	}

	private static byte[] get(String url, int limit) throws IOException, InterruptedException {
		try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build()) {
			HttpResponse<InputStream> response = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
				.header("User-Agent", ID).build(), HttpResponse.BodyHandlers.ofInputStream());
			try (InputStream body = response.body()) {
				if (response.statusCode() != 200) throw new IOException(url + " answered " + response.statusCode());
				byte[] data = body.readNBytes(limit + 1);
				if (data.length > limit) throw new IOException(url + " is too large");
				return data;
			}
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
