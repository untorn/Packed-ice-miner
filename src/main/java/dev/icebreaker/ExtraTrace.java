package dev.icebreaker;

import com.mojang.logging.LogUtils;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

final class ExtraTrace {
	private static ExtraTrace active;
	private final ClientLevel level;
	private final BlockPos origin;
	private final long start = Util.getMillis();
	private final BufferedWriter out;
	private final Set<BlockPos> drawn = new HashSet<>();
	private final Map<BlockPos, String> watched = new HashMap<>();
	private int samples;
	private long next;

	private ExtraTrace(Minecraft mc) throws IOException {
		level = mc.level;
		origin = mc.player.blockPosition();
		Path logs = Files.createDirectories(mc.gameDirectory.toPath().resolve("logs"));
		out = Files.newBufferedWriter(logs.resolve("ice-extras-" + System.currentTimeMillis() + ".log"), StandardOpenOption.CREATE_NEW);
	}

	static String label() {
		return active == null ? "Start" : "Stop";
	}

	static void toggle() {
		if (active != null) {
			stop();
			return;
		}
		try {
			active = new ExtraTrace(Minecraft.getInstance());
			Hud.notify("Extras trace started (5 min)", Hud.ON);
		} catch (IOException e) {
			error(e);
		}
	}

	private static void error(IOException e) {
		LogUtils.getLogger().warn("Could not write extras trace", e);
		Hud.notify("Extras trace write failed", Hud.WARN);
	}

	private static void stop() {
		ExtraTrace trace = active;
		active = null;
		try {
			trace.out.close();
			Hud.notify("Extras trace saved in logs", Hud.OFF);
		} catch (IOException e) {
			error(e);
		}
	}

	static void tick(Minecraft mc) {
		if (active != null && (active.level != mc.level || mc.player == null || Util.getMillis() - active.start >= 300000)) stop();
	}

	static ExtraTrace begin() {
		if (active == null || Util.getMillis() < active.next) return null;
		active.next = Util.getMillis() + 250;
		active.drawn.clear();
		return active;
	}

	void mark(BlockPos pos) {
		drawn.add(pos);
	}

	private String relative(BlockPos pos) {
		return pos.subtract(origin).toShortString();
	}

	void finish(Minecraft mc) {
		Vec3 eye = mc.player.getEyePosition();
		Vec3 camera = mc.gameRenderer.getMainCamera().position();
		long elapsed = Util.getMillis() - start;
		boolean snapshot = samples++ % 8 == 0;
		var c = Config.instance;
		try {
			out.write("ms=" + elapsed + " player=" + relative(mc.player.blockPosition()) + " camera=" + relative(BlockPos.containing(camera))
				+ " freecam=" + Freecam.active() + " mode=" + c.mode + " render=" + c.renderExtras + " area=" + c.areaMiner
				+ " pending=" + Survey.pending() + " targets=" + Survey.extras().size() + " drawn=" + drawn.size() + "\n");
			if (snapshot) {
				Map<BlockPos, Integer> columns = new HashMap<>();
				for (BlockPos pos : drawn) columns.merge(pos.atY(0), 1, Integer::sum);
				columns.entrySet().stream().filter(e -> e.getValue() >= 3)
					.sorted(Map.Entry.<BlockPos, Integer>comparingByValue().reversed()).limit(10).forEach(e -> {
						BlockPos col = e.getKey();
						for (BlockPos pos : drawn) {
							if (pos.getX() == col.getX() && pos.getZ() == col.getZ() && watched.size() < 160) watched.putIfAbsent(pos, "");
						}
					});
				if (watched.size() < 256) drawn.stream().sorted(Comparator.comparingDouble(p -> p.distToCenterSqr(camera)))
					.limit(Math.min(48, 256 - watched.size())).forEach(p -> watched.putIfAbsent(p, ""));
			}
			for (var entry : watched.entrySet()) {
				BlockPos pos = entry.getKey();
				boolean loaded = level.hasChunkAt(pos);
				var block = loaded ? level.getBlockState(pos).getBlock() : null;
				String state = "actual=" + (loaded ? BuiltInRegistries.BLOCK.getKey(block) : "unloaded")
					+ " expected=" + (FabricLoader.getInstance().isModLoaded("litematica") ? LitematicaCompat.expectedAt(pos) : "no-mod")
					+ " filter=" + (loaded && IceMiner.matchesFilters(block)) + " scanned=" + Survey.extras().contains(pos)
					+ " shown=" + drawn.contains(pos);
				if (!snapshot && state.equals(entry.getValue())) continue;
				out.write((state.equals(entry.getValue()) ? "  sample " : "  change ") + relative(pos)
					+ " playerDist=" + Math.round(Math.sqrt(pos.distToCenterSqr(eye)))
					+ " cameraDist=" + Math.round(Math.sqrt(pos.distToCenterSqr(camera))) + " " + state + "\n");
				entry.setValue(state);
			}
			out.flush();
		} catch (IOException e) {
			stop();
			error(e);
		}
	}
}
