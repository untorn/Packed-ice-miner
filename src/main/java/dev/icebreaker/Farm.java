package dev.icebreaker;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Farm Mode: hides what big farms produce by the hundred. The hidden things keep working. */
public final class Farm {
	private static final int DUST = 1, ALL = 2, MACHINES = 3;
	private static final int DELAY = 20;
	private static final long QUIET = 1000;
	private static final Set<SoundSource> KEPT = EnumSet.of(SoundSource.MASTER, SoundSource.MUSIC, SoundSource.RECORDS, SoundSource.UI, SoundSource.VOICE);
	private static final Map<Identifier, Repeat> SOUNDS = new HashMap<>();
	/** The redstone option the chunks were last built with; chunk builder threads read it. */
	private static volatile int hiddenRedstone;
	/** Chunk sections whose farm changes wait for the next redraw. */
	private static final LongOpenHashSet LATE = new LongOpenHashSet();
	private static int ticks;

	private static final class Repeat {
		long windowStart, last;
		int count;
		boolean muted;
	}

	private Farm() {
	}

	static void toggle() {
		Config config = Config.instance;
		config.farmMode = !config.farmMode;
		Config.save();
		Hud.notify("Farm Mode " + (config.farmMode ? "on" : "off"), config.farmMode ? Hud.ON : Hud.OFF);
	}

	static void tick(Minecraft mc) {
		int redstone = Config.instance.farmMode ? Config.instance.farmRedstone : 0;
		if (redstone != hiddenRedstone) {
			hiddenRedstone = redstone;
			if (mc.level != null) mc.levelExtractor.allChanged();
		}
		if (!Config.instance.farmMode) SOUNDS.clear();
		if (!LATE.isEmpty() && (++ticks >= DELAY || mc.level == null || !hides(Config.instance.farmDelay))) {
			ticks = 0;
			if (mc.level != null) LATE.forEach(section -> mc.levelExtractor.setSectionDirty(SectionPos.x(section), SectionPos.y(section), SectionPos.z(section)));
			LATE.clear();
		}
	}

	/**
	 * Whether a block change needs no new chunk mesh, because nothing visible changed, or only machinery a farm drives all the time,
	 * which Delay Farm Updates redraws once a second.
	 */
	public static boolean skipsRedraw(BlockPos pos, BlockState before, BlockState after) {
		if ((before.isAir() || hides(before)) && (after.isAir() || hides(after))) return true;
		if (!hides(Config.instance.farmDelay) || !machine(before.getBlock()) && !machine(after.getBlock())) return false;
		// The same sections vanilla marks: the block's and those of its neighbors.
		for (int x = -1; x <= 1; x += 2) for (int y = -1; y <= 1; y += 2) for (int z = -1; z <= 1; z += 2)
			LATE.add(SectionPos.asLong(SectionPos.blockToSectionCoord(pos.getX() + x), SectionPos.blockToSectionCoord(pos.getY() + y), SectionPos.blockToSectionCoord(pos.getZ() + z)));
		return true;
	}

	/** Whether pushed blocks are drawn while they move. */
	public static boolean hidesMoving() {
		return hiddenRedstone >= MACHINES;
	}

	private static boolean machine(Block block) {
		return block instanceof PistonBaseBlock || block instanceof PistonHeadBlock || block instanceof MovingPistonBlock || block instanceof ObserverBlock
			|| block instanceof BaseRailBlock || block instanceof NoteBlock || block instanceof RedstoneLampBlock || block instanceof DiodeBlock
			|| block == Blocks.REDSTONE_WIRE || block == Blocks.REDSTONE_TORCH || block == Blocks.REDSTONE_WALL_TORCH;
	}

	/** Whether Farm Mode is on together with one of its options. */
	public static boolean hides(boolean option) {
		return Config.instance.farmMode && option;
	}

	public static boolean hides(Entity entity) {
		Config config = Config.instance;
		if (!config.farmMode) return false;
		if (entity instanceof ItemEntity) {
			var player = Minecraft.getInstance().player;
			return config.farmItems && (player == null || entity.distanceToSqr(player) >= config.farmItemRange * config.farmItemRange);
		}
		return config.farmTnt && entity instanceof PrimedTnt || config.farmXp && entity instanceof ExperienceOrb
			|| config.farmFalling && entity instanceof FallingBlockEntity;
	}

	public static boolean hides(ParticleType<?> type) {
		Config config = Config.instance;
		if (!config.farmMode) return false;
		// Every lit TNT also smokes each tick.
		return config.farmExplosions && (type == ParticleTypes.EXPLOSION || type == ParticleTypes.EXPLOSION_EMITTER || type == ParticleTypes.SMOKE)
			|| config.farmNotes && type == ParticleTypes.NOTE || config.farmRedstone > 0 && type == ParticleTypes.DUST;
	}

	public static boolean hides(BlockBehaviour.BlockStateBase state) {
		int redstone = hiddenRedstone;
		if (redstone == 0) return false;
		Block block = state.getBlock();
		if (redstone >= MACHINES) return machine(block);
		return block == Blocks.REDSTONE_WIRE || redstone >= ALL
			&& (block instanceof DiodeBlock || block == Blocks.REDSTONE_TORCH || block == Blocks.REDSTONE_WALL_TORCH);
	}

	/** Mutes a sound that played too often within a second, until it has been silent for a second. */
	public static boolean mutes(SoundInstance sound, long now) {
		Identifier id = sound.getIdentifier();
		if (!hides(Config.instance.farmSounds) || KEPT.contains(sound.getSource()) && !id.getPath().startsWith("block.note_block")) return false;
		Repeat repeat = SOUNDS.computeIfAbsent(id, key -> new Repeat());
		if (now - repeat.last > QUIET) repeat.muted = false;
		if (now - repeat.last > QUIET || now - repeat.windowStart > QUIET) {
			repeat.windowStart = now;
			repeat.count = 0;
		}
		repeat.last = now;
		if (++repeat.count > Config.instance.farmSoundLimit) repeat.muted = true;
		return repeat.muted;
	}
}
