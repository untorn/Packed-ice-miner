package dev.icebreaker;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

final class Profiles {
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("packed-ice-profiles");
	private static final int COUNT = 6;
	private static int slot;
	private static final String[] names = new String[COUNT];

	static {
		for (int i = 0; i < COUNT; i++) {
			if (Files.exists(path(i))) {
				try {
					names[i] = read(i).get("name").getAsString();
				} catch (IOException | RuntimeException e) {
					names[i] = "Unreadable";
				}
			}
		}
	}

	private static Path path(int index) {
		return DIR.resolve("profile-" + (index + 1) + ".json");
	}

	private static JsonObject read(int index) throws IOException {
		return JsonParser.parseString(Files.readString(path(index))).getAsJsonObject();
	}

	static String label() {
		return (slot + 1) + " / " + COUNT + "  " + (names[slot] == null ? "Empty" : names[slot]);
	}

	static void cycle() {
		slot = (slot + 1) % COUNT;
	}

	static boolean occupied() {
		return names[slot] != null;
	}

	static String name() {
		return occupied() ? names[slot] : "Preset " + (slot + 1);
	}

	static String save(String name) {
		return write(name, JsonParser.parseString(Config.export()).getAsJsonObject());
	}

	static String rename(String name) {
		if (!occupied()) return "Save the profile first";
		try {
			return write(name, read(slot));
		} catch (IOException | RuntimeException e) {
			return "Profile rename failed";
		}
	}

	private static String write(String name, JsonObject root) {
		if (name.isBlank() || name.length() > 20 || name.chars().anyMatch(Character::isISOControl)) {
			return "Copy a name (1-20 chars) first";
		}
		try {
			Files.createDirectories(DIR);
			root.addProperty("name", name);
			Path temp = Files.createTempFile(DIR, "slot", ".tmp");
			Files.writeString(temp, root.toString());
			Files.move(temp, path(slot), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			names[slot] = name;
			return "Saved " + name;
		} catch (IOException e) {
			return "Profile save failed";
		}
	}

	static String load(Minecraft mc) {
		if (!occupied()) return "Empty profile";
		try {
			JsonObject root = read(slot);
			root.getAsJsonObject("modules").getAsJsonObject("ice_miner").remove("profile_key");
			if (IceMiner.isEnabled()) IceMiner.setEnabled(mc, false);
			Config.paste(root.toString());
			return "Loaded " + names[slot];
		} catch (IOException | RuntimeException e) {
			return "Profile load failed";
		}
	}

	static void next(Minecraft mc) {
		for (int i = 0; i < COUNT; i++) {
			cycle();
			if (occupied()) {
				String result = load(mc);
				Hud.notify(result, result.startsWith("Loaded") ? Hud.ON : Hud.WARN);
				return;
			}
		}
		Hud.notify("No saved profiles", Hud.WARN);
	}
}
