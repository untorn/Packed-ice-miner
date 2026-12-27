package dev.icebreaker;

import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class Survey {
	private static final boolean LITEMATICA = FabricLoader.getInstance().isModLoaded("litematica");
	private static final Sweep EXTRAS = new Sweep();
	private static final Sweep HIGHLIGHTS = new Sweep();
	private static final Set<Block> selected = new HashSet<>();
	private static List<String> ids = List.of();
	private static int range;
	private static ClientLevel level;
	private static BoundingBox area;
	private static boolean selecting;
	private static List<BoundingBox> boxes = List.of();
	private static List<Object> rules = List.of();

	private Survey() {
	}

	public static Set<BlockPos> extras() {
		return EXTRAS.found;
	}

	/** The extras of the chosen mode and lists; where a farm will stand that is a handful out of hundreds of thousands. */
	public static Set<BlockPos> matching() {
		return EXTRAS.matching;
	}

	public static Set<BlockPos> highlights() {
		return HIGHLIGHTS.found;
	}

	public static boolean ready() {
		return EXTRAS.complete;
	}

	public static boolean pending() {
		return !boxes.isEmpty() && (!ready() || EXTRAS.incomplete || EXTRAS.unloaded);
	}

	public static String name() {
		return Config.instance.areaMiner ? "Selected area" : LITEMATICA ? LitematicaCompat.name() : "No schematic";
	}

	/** Moves the schematic there and says what happened. */
	static String moveSchematic(BlockPos corner) {
		return LITEMATICA ? LitematicaCompat.moveTo(corner) : "Needs Litematica";
	}

	static void refresh(Minecraft mc) {
		ExtraTrace.tick(mc);
		boolean changed = level != mc.level;
		if (changed) {
			if (level != null) WorkArea.clear();
			level = mc.level;
			HIGHLIGHTS.reset();
		}
		if (level != null && LITEMATICA && LitematicaCompat.refresh()) {
			changed = true;
		}
		BoundingBox selectedArea = Config.instance.areaMiner ? WorkArea.box : null;
		if (area != selectedArea || selecting != Config.instance.areaMiner) {
			selecting = Config.instance.areaMiner;
			area = selectedArea;
			changed = true;
		}
		if (changed) {
			BreakVisuals.clearSurvey();
			EXTRAS.reset();
			boxes = area != null ? List.of(area) : !Config.instance.areaMiner && level != null && LITEMATICA ? LitematicaCompat.boxes() : List.of();
		}
	}

	static boolean protectedAt(BlockPos pos, BlockState state) {
		return LITEMATICA && !LitematicaCompat.allows(pos, false, state, true);
	}

	static boolean extraAt(Minecraft mc, BlockPos pos) {
		return extraAt(mc, pos, true);
	}

	static boolean extraAt(Minecraft mc, BlockPos pos, boolean allowIncluded) {
		if (mc.level == null || mc.level != level || !level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return false;
		BlockState state = level.getBlockState(pos);
		return solidCandidate(state) && allowed(pos, state, allowIncluded);
	}

	private static boolean allowed(BlockPos pos, BlockState state, boolean allowIncluded) {
		if (Config.instance.areaMiner) {
			return area != null && area == WorkArea.box && area.isInside(pos)
				&& (!LITEMATICA || LitematicaCompat.allows(pos, false, state, allowIncluded));
		}
		return LITEMATICA && LitematicaCompat.allows(pos, true, state, allowIncluded);
	}

	private static boolean solidCandidate(BlockState state) {
		return !state.isAir() && !(state.getBlock() instanceof LiquidBlock);
	}

	static void forget(BlockPos pos) {
		BreakVisuals.forget(pos);
		EXTRAS.remove(pos);
		HIGHLIGHTS.remove(pos);
	}

	/** One block changed in the world; the lists follow it, so nothing else needs another look. */
	public static void changed(BlockPos pos, BlockState state) {
		if (!boxes.isEmpty()) EXTRAS.put(pos, extraAt(Minecraft.getInstance(), pos), IceMiner.matchesFilters(state.getBlock()));
		BlockPos center = HIGHLIGHTS.center;
		if (center != null) HIGHLIGHTS.put(pos, selected.contains(state.getBlock()) && center.distSqr(pos) <= range * range, false);
	}

	/** A chunk came or went, so the lists that reach into it need another look. */
	static void changed(ChunkPos chunk) {
		for (BoundingBox box : boxes) {
			if (box.intersects(chunk.getMinBlockX(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), chunk.getMaxBlockZ())) EXTRAS.stale = true;
		}
		HIGHLIGHTS.stale = true;
	}

	static void tick(Minecraft mc) {
		refresh(mc);
		if (mc.player == null || level == null) {
			return;
		}
		Config config = Config.instance;
		List<Object> now = List.of(config.mode, config.useWhitelist, config.whitelist, config.blacklist, config.included);
		// Every minute everything gets another look, in case something changed without a word.
		if (!rules.equals(now) || mc.player.tickCount % 1200 == 0) {
			rules = List.of(config.mode, config.useWhitelist, List.copyOf(config.whitelist), List.copyOf(config.blacklist), List.copyOf(config.included));
			EXTRAS.stale = HIGHLIGHTS.stale = true;
		}
		if (!boxes.isEmpty() && (config.areaMiner || config.layerMining || config.smartCleanup || config.iceLast || config.hudDiagnostics || config.hudEta || config.hudSchematic || config.renderExtras || config.autoWalk || config.mode == 2 || config.mode == 3)) {
			EXTRAS.advance(boxes);
		}
		if (mc.player.tickCount % 5 == 0 || !ready()) WorkArea.update(mc);
		if (!config.renderHighlights || config.highlights.isEmpty()) {
			HIGHLIGHTS.reset();
			return;
		}
		if (!ids.equals(config.highlights) || range != config.highlightRange) {
			ids = List.copyOf(config.highlights);
			range = config.highlightRange;
			selected.clear();
			for (String id : ids) {
				Identifier key = Identifier.tryParse(id);
				if (key != null) {
					BuiltInRegistries.BLOCK.getOptional(key).ifPresent(selected::add);
				}
			}
			HIGHLIGHTS.reset();
		}
		if (HIGHLIGHTS.center == null || HIGHLIGHTS.center.distSqr(mc.player.blockPosition()) > range * range) {
			HIGHLIGHTS.reset();
		}
		if (HIGHLIGHTS.regions == null) {
			HIGHLIGHTS.center = mc.player.blockPosition();
		}
		BlockPos center = HIGHLIGHTS.center;
		HIGHLIGHTS.advance(List.of(BoundingBox.fromCorners(center.offset(-range, -range, -range), center.offset(range, range, range))));
	}

	private static final class Sweep {
		private Set<BlockPos> found = new HashSet<>();
		private Set<BlockPos> next = new HashSet<>();
		private Set<BlockPos> matching = new HashSet<>();
		private Set<BlockPos> nextMatching = new HashSet<>();
		private Iterator<BoundingBox> regions;
		private Iterator<ChunkPos> chunks = Collections.emptyIterator();
		private BoundingBox bounds;
		private ChunkPos chunk;
		private int y;
		private BlockPos center;
		private boolean complete;
		private boolean unloaded;
		private boolean incomplete;
		/** Something changed since the last look at everything began; without that there is nothing to do. */
		private boolean stale = true;

		void reset() {
			found.clear();
			next.clear();
			matching.clear();
			nextMatching.clear();
			regions = null;
			chunks = Collections.emptyIterator();
			chunk = null;
			center = null;
			complete = false;
			unloaded = false;
			incomplete = false;
			stale = true;
		}

		void remove(BlockPos pos) {
			found.remove(pos);
			next.remove(pos);
			matching.remove(pos);
			nextMatching.remove(pos);
		}

		void put(BlockPos pos, boolean listed, boolean matches) {
			remove(pos);
			if (!listed) return;
			BlockPos at = pos.immutable();
			found.add(at);
			next.add(at);
			if (matches) {
				matching.add(at);
				nextMatching.add(at);
			}
		}

		void advance(List<BoundingBox> areas) {
			if (regions == null) {
				if (!stale) return;
				stale = false;
				regions = areas.iterator();
			}
			long deadline = System.nanoTime() + 1_500_000;
			while (System.nanoTime() < deadline) {
				if (chunk == null) {
					if (!chunks.hasNext()) {
						if (!regions.hasNext()) {
							var old = found;
							found = next;
							next = old;
							next.clear();
							old = matching;
							matching = nextMatching;
							nextMatching = old;
							nextMatching.clear();
							regions = null;
							complete = true;
							incomplete = unloaded;
							unloaded = false;
							return;
						}
						bounds = regions.next();
						chunks = bounds.intersectingChunks().iterator();
					}
					chunk = chunks.next();
					// Parts outside the build height can never hold blocks, so they are skipped rather than counted as unloaded.
					y = Math.max(bounds.minY(), level.getMinY());
				}
				var loaded = level.getChunkSource().getChunkNow(chunk.x(), chunk.z());
				if (loaded == null || center == null && area == null && !LitematicaCompat.loaded(chunk.x(), chunk.z())) {
					// The game tells when a chunk arrives, but Litematica doesn't tell when it has filled one.
					if (loaded != null) stale = true;
					unloaded = true;
					chunk = null;
					continue;
				}
				int maxY = Math.min(bounds.maxY(), level.getMaxY());
				if (y <= maxY) {
					var section = loaded.getSection(level.getSectionIndex(y));
					int end = Math.min(y | 15, maxY);
					if (!section.hasOnlyAir() && (center == null || section.maybeHas(state -> selected.contains(state.getBlock())))) {
						// One layer at a time, as a whole section can take longer than there is time for.
						end = y;
						for (BlockPos pos : BlockPos.betweenClosed(Math.max(bounds.minX(), chunk.getMinBlockX()), y,
							Math.max(bounds.minZ(), chunk.getMinBlockZ()), Math.min(bounds.maxX(), chunk.getMaxBlockX()), end,
							Math.min(bounds.maxZ(), chunk.getMaxBlockZ()))) {
							BlockState state = section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
							if (center == null ? solidCandidate(state) && allowed(pos, state, true)
								: selected.contains(state.getBlock()) && center.distSqr(pos) <= range * range) {
								BlockPos at = pos.immutable();
								next.add(at);
								if (center == null && IceMiner.matchesFilters(state.getBlock())) nextMatching.add(at);
							}
						}
					}
					y = end + 1;
				}
				if (y > maxY) {
					chunk = null;
				}
			}
		}
	}
}
