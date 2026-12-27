package dev.icebreaker;

import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.schematic.container.LitematicaBlockStateContainer;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.litematica.schematic.placement.SubRegionPlacement;
import fi.dy.masa.litematica.schematic.placement.SubRegionPlacement.RequiredEnabled;
import fi.dy.masa.litematica.util.SchematicUtils;
import fi.dy.masa.litematica.world.ChunkSchematicState;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import fi.dy.masa.litematica.world.WorldSchematic;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Only touch this class when Litematica is installed. */
final class LitematicaCompat {
	private static List<Region> regions = List.of();
	private static WorldSchematic world;
	private static boolean incomplete;
	private static String name = "No schematic";

	private LitematicaCompat() {
	}

	static boolean refresh() {
		List<Region> next = new ArrayList<>();
		int count = 0;
		String first = "No schematic";
		boolean missing = false;
		for (SchematicPlacement placement : DataManager.getSchematicPlacementManager().getAllSchematicsPlacements()) {
			if (!placement.isEnabled()) {
				continue;
			}
			var boxes = placement.getSubRegionBoxes(RequiredEnabled.PLACEMENT_ENABLED);
			if (boxes.size() != placement.getEnabledRelativeSubRegionPlacements().size()) {
				missing = true;
			}
			if (!boxes.isEmpty() && ++count == 1) {
				first = placement.getName();
			}
			for (var entry : boxes.entrySet()) {
				String id = entry.getKey();
				SubRegionPlacement part = placement.getRelativeSubRegionPlacement(id);
				var container = placement.getSchematic().getSubRegionContainer(id);
				if (part == null || container == null) {
					missing = true;
					continue;
				}
				next.add(new Region(placement, part, container, id, entry.getValue().toVanilla(),
					placement.getMirror(), placement.getRotation(), part.getMirror(), part.getRotation()));
			}
		}
		name = count > 1 ? first + " +" + (count - 1) : first;
		WorldSchematic current = SchematicWorldHandler.getSchematicWorld();
		boolean changed = world != current || incomplete != missing || !regions.equals(next);
		if (changed) {
			regions = next;
			world = current;
			incomplete = missing;
		}
		return changed;
	}

	static String name() {
		return name;
	}

	/** Moves the selected schematic so its lowest corner is there. */
	static String moveTo(BlockPos corner) {
		var manager = DataManager.getSchematicPlacementManager();
		SchematicPlacement placement = manager.getSelectedSchematicPlacement();
		if (placement == null && manager.getAllSchematicsPlacements().size() == 1) placement = manager.getAllSchematicsPlacements().getFirst();
		if (placement == null) return manager.getAllSchematicsPlacements().isEmpty() ? "No schematic loaded" : "Select a schematic in Litematica";
		if (placement.isLocked()) return "Unlock it in Litematica first";
		var parts = BoundingBox.encapsulatingBoxes(placement.getSubRegionBoxes(RequiredEnabled.PLACEMENT_ENABLED).values().stream().map(box -> box.toVanilla()).toList());
		if (parts.isEmpty()) return "Schematic is turned off";
		BoundingBox old = parts.get();
		BlockPos origin = placement.getOrigin().offset(corner.getX() - old.minX(), corner.getY() - old.minY(), corner.getZ() - old.minZ());
		placement.setOrigin(origin, message -> { });
		return placement.getOrigin().equals(origin) ? "Moved " + placement.getName() : "Unlock its X, Y and Z in Litematica first";
	}

	static List<BoundingBox> boxes() {
		return regions.stream().map(Region::bounds).toList();
	}

	static boolean loaded(int x, int z) {
		return !incomplete && world != null && world == SchematicWorldHandler.getSchematicWorld()
			&& world.getChunkSource().getChunkState(x, z).atLeast(ChunkSchematicState.FILLED);
	}

	static String expectedAt(BlockPos pos) {
		if (!loaded(pos.getX() >> 4, pos.getZ() >> 4)) return "unloaded";
		return BuiltInRegistries.BLOCK.getKey(world.getBlockState(pos).getBlock()).toString();
	}

	static boolean allows(BlockPos pos, boolean requirePlacement, BlockState actual, boolean allowIncluded) {
		if (incomplete) {
			return false;
		}
		boolean inside = false;
		boolean included = false;
		for (Region region : regions) {
			if (!region.bounds.isInside(pos)) {
				continue;
			}
			if (!inside) {
				if (!loaded(pos.getX() >> 4, pos.getZ() >> 4)) {
					return false;
				}
				BlockState expected = world.getBlockState(pos);
				if (!expected.isAir()) {
					if (!allowIncluded || Config.instance.included.isEmpty() || !expected.is(actual.getBlock()) || !Config.instance.included.contains(BuiltInRegistries.BLOCK.getKey(actual.getBlock()).toString())) {
						return false;
					}
					included = true;
				}
			}
			if (!region.matches(pos, included, actual)) {
				return false;
			}
			inside = true;
		}
		return inside || !requirePlacement;
	}

	private record Region(SchematicPlacement placement, SubRegionPlacement part, LitematicaBlockStateContainer container,
		String id, BoundingBox bounds, Mirror mirror, Rotation rotation, Mirror partMirror, Rotation partRotation) {
		boolean matches(BlockPos pos, boolean included, BlockState actual) {
			BlockPos local = SchematicUtils.getSchematicContainerPositionFromWorldPosition(pos, placement.getSchematic(),
				id, placement, part, container);
			if (local == null) {
				return false;
			}
			BlockState expected = container.get(local.getX(), local.getY(), local.getZ());
			return included ? expected.is(actual.getBlock()) : expected.isAir();
		}
	}
}
