package dev.icebreaker;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;

/** Hides names, skins and armor trims on this screen, for videos and screenshots. The server and other players see no change. */
public final class Privacy {
	/** The names to hide by their first two letters, longest first. Read by every thread that measures text, so it is replaced and never changed. */
	record Names(String own, String shown, Int2ObjectOpenHashMap<List<String>> index) {
		static Names of(String own, String shown, List<String> others) {
			String as = shown.isBlank() || contains(shown, own) ? "***" : shown.strip();
			List<String> all = new ArrayList<>(others);
			// A name inside the shown one would be replaced again each time a text passes through here.
			all.removeIf(name -> name.equalsIgnoreCase(own) || contains(as, name));
			all.add(own);
			all.removeIf(name -> name.length() < 2);
			all.sort((a, b) -> b.length() - a.length());
			Int2ObjectOpenHashMap<List<String>> index = new Int2ObjectOpenHashMap<>();
			for (String name : all) index.computeIfAbsent(key(name, 0), k -> new ArrayList<>()).add(name);
			return new Names(own, as, index);
		}

		private static boolean contains(String text, String name) {
			return text.toLowerCase().contains(name.toLowerCase());
		}

		private static int key(String text, int i) {
			return Character.toLowerCase(text.charAt(i)) << 16 | Character.toLowerCase(text.charAt(i + 1));
		}

		private static boolean letter(String text, int i) {
			return i >= 0 && i < text.length() && (Character.isLetterOrDigit(text.charAt(i)) || text.charAt(i) == '_');
		}

		/** The length of the name that starts here, or 0. Your own is found inside words too; other players can be called "the". */
		private int at(String text, int i) {
			List<String> names = i + 1 < text.length() ? index.get(key(text, i)) : null;
			if (names == null) return 0;
			for (String name : names) {
				if (!text.regionMatches(true, i, name, 0, name.length())) continue;
				boolean starts = !letter(text, i - 1) || i > 1 && text.charAt(i - 2) == '§';
				if (name.equals(own) || starts && !letter(text, i + name.length())) return name.length();
			}
			return 0;
		}

		private boolean in(String text) {
			for (int i = 0; i < text.length(); i++) {
				if (at(text, i) > 0) return true;
			}
			return false;
		}

		String hide(String text) {
			if (!in(text)) return text;
			StringBuilder out = new StringBuilder();
			for (int i = 0; i < text.length();) {
				int length = at(text, i);
				if (length == 0) out.append(text.charAt(i++));
				else {
					out.append(shown);
					i += length;
				}
			}
			return out.toString();
		}

		FormattedText hide(FormattedText text) {
			String plain = text.getString(Integer.MAX_VALUE);
			if (!in(plain)) return text;
			List<Style> styles = new ArrayList<>(plain.length());
			text.visitWithoutResult((style, part) -> {
				styles.addAll(Collections.nCopies(part.length(), style));
				return Optional.empty();
			}, Style.EMPTY);
			if (styles.size() != plain.length()) return Component.literal(hide(plain));
			MutableComponent out = Component.empty();
			StringBuilder run = new StringBuilder();
			for (int i = 0; i < plain.length();) {
				Style style = styles.get(i);
				int length = at(plain, i);
				if (length == 0) run.append(plain.charAt(i++));
				else {
					run.append(shown);
					i += length;
				}
				if (i == plain.length() || !style.equals(styles.get(i))) {
					out.append(Component.literal(run.toString()).setStyle(style));
					run.setLength(0);
				}
			}
			return out;
		}
	}

	private static volatile Names names;
	private static List<Object> settings;
	private static int ticks;
	private static String skinOf = "";
	private static PlayerSkin skin;
	private static int skinWait;

	private Privacy() {}

	public static String hide(String text) {
		Names now = names;
		return now == null ? text : now.hide(text);
	}

	public static FormattedText hide(FormattedText text) {
		Names now = names;
		return now == null ? text : now.hide(text);
	}

	static void tick(Minecraft mc) {
		Config c = Config.instance;
		String own = mc.getUser().getName();
		List<Object> now = List.of(c.privacy && c.hideNames, c.privacyEveryone, c.privacyName, own);
		boolean changed = !now.equals(settings);
		if (changed || ++ticks % 10 == 0) {
			List<String> others = !c.privacyEveryone || mc.getConnection() == null ? List.of()
				: mc.getConnection().getOnlinePlayers().stream().map(info -> info.getProfile().name()).toList();
			names = c.privacy && c.hideNames ? Names.of(own, c.privacyName, others) : null;
		}
		if (changed) {
			settings = now;
			// Chat keeps its lines as they were when they arrived.
			mc.gui.hud.getChat().rescaleChat();
		}
		if (c.privacy && c.hideSkins) loadSkin(mc, c.privacySkin);
	}

	/** Looks up a name a second after its last letter is typed, then once a minute while Mojang doesn't answer. */
	private static void loadSkin(Minecraft mc, String name) {
		if (!name.equals(skinOf)) {
			skinOf = name;
			skin = null;
			skinWait = 20;
		} else if (skin == null && !name.isBlank() && --skinWait == 0) {
			skinWait = 1200;
			CompletableFuture.supplyAsync(() -> mc.services().profileResolver().fetchByName(name.strip()))
				.thenCompose(profile -> profile.map(mc.getSkinManager()::get).orElseGet(() -> CompletableFuture.completedFuture(Optional.empty())))
				.thenAcceptAsync(found -> {
					if (name.equals(skinOf)) skin = found.orElse(null);
				}, mc);
		}
	}

	/** The skin to show for a player: the chosen one, and Steve until it is loaded, never the real one. */
	public static PlayerSkin skin(UUID player, PlayerSkin real) {
		Config c = Config.instance;
		if (!c.privacy || !c.hideSkins) return real;
		Minecraft mc = Minecraft.getInstance();
		boolean own = player.equals(mc.getUser().getProfileId()) || mc.player != null && player.equals(mc.player.getUUID());
		if (!own && !c.privacyEveryone) return real;
		return skin != null ? skin : DefaultPlayerSkin.getDefaultSkin();
	}

	/** Armor as shown on its wearer, or in a menu when there is none. */
	public static ItemStack armor(ItemStack stack, LivingEntity wearer) {
		Config c = Config.instance;
		if (!c.privacy || !c.hideTrims || !stack.has(DataComponents.TRIM)
			|| !c.privacyEveryone && wearer != null && wearer != Minecraft.getInstance().player) return stack;
		ItemStack plain = stack.copy();
		plain.remove(DataComponents.TRIM);
		return plain;
	}
}
