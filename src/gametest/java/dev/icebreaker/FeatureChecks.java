package dev.icebreaker;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class FeatureChecks {
	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
		System.out.println("[FeatureChecks] ok: " + message);
	}

	private static void shape(String name, int sides, int lines, BlockPos... blocks) {
		LongOpenHashSet set = new LongOpenHashSet();
		for (BlockPos pos : blocks) set.add(pos.asLong());
		BlockShape shape = new BlockShape(set);
		check(shape.sides() == sides && shape.lines() == lines, "outline of " + name + ": " + shape.sides() + " sides, " + shape.lines() + " lines");
	}

	public static void run(ClientGameTestContext context, TestServerContext server) {
		BlockPos at = new BlockPos(-1, -1, -1);
		shape("one block", 6, 12, at);
		shape("a row", 6, 12, at, at.east(), at.east(2));
		shape("a corner", 10, 18, at, at.east(), at.south());
		shape("two apart", 12, 24, at, at.east(2));
		String original = context.computeOnClient(mc -> Config.export());
		server.runCommand("setblock 0 102 -2 packed_ice");
		server.runCommand("setblock 1 102 -2 ice");
		context.waitTicks(6);
		context.runOnClient(mc -> {
			Config c = Config.instance;
			c.iceLast = c.areaMiner = c.layerMining = c.smartCleanup = c.hudSplit = c.hudEta = c.hudDiagnostics = true;
			c.fullbright = true;
			c.mode = 2;
			check(Profiles.save("Test").startsWith("Saved"), "save profile");
			c.areaMiner = false;
			check(Profiles.rename("Area").startsWith("Saved"), "rename profile");
			Profiles.next(mc);
			check(Config.instance.areaMiner && Profiles.name().equals("Area"), "load profile");
			check(Hud.layout(854, 480).size() >= 5, "independent HUD panels");
			Freecam.setEnabled(mc, true);
		});
		context.waitTicks(5);
		context.runOnClient(mc -> {
			WorkArea.select(mc, true);
			check(WorkArea.first != null, "Freecam ray selection");
			String clipboard = mc.keyboardHandler.getClipboard();
			WorkArea.copyCoords(mc);
			check(mc.keyboardHandler.getClipboard().equals(WorkArea.first.toShortString().replace(",", "")), "block coordinates");
			mc.keyboardHandler.setClipboard(clipboard);
			Freecam.setEnabled(mc, false);
			WorkArea.first = new BlockPos(0,101,-2);
			WorkArea.second = new BlockPos(1,102,-2);
			WorkArea.box = BoundingBox.fromCorners(WorkArea.first, WorkArea.second);
			Config.instance.smoothZoom = false;
			PackedIceMiner.ZOOM_KEY.setDown(true);
			Support.tick(mc);
			check(Support.zoom() == 4, "zoom");
			PackedIceMiner.ZOOM_KEY.setDown(false);
			Support.tick(mc);
			check(Support.zoom() == 1, "zoom released");
			Config.instance.autoEat = true;
			Config.instance.autoMend = true;
		});
		server.runCommand("item replace entity @a hotbar.2 with cooked_beef 4");
		server.runCommand("item replace entity @a hotbar.4 with diamond_pickaxe[damage=1500,enchantments={mending:1}]");
		server.runCommand("item replace entity @a weapon.offhand with experience_bottle 8");
		server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(10));
		context.waitTicks(10);
		context.runOnClient(mc -> {
			mc.player.getInventory().setSelectedSlot(4);
			IceMiner.setEnabled(mc, true);
			WorkArea.update(mc);
			check(WorkArea.remaining() == 4 && WorkArea.priority(new BlockPos(30,101,30)) == 1, "area count and section priority");
			check(IceMiner.shouldMine(mc, WorkArea.first.above()) && !IceMiner.shouldMine(mc, WorkArea.first), "top layer");
			check(!IceMiner.shouldMine(mc, WorkArea.second) && !IceMiner.shouldMine(mc, WorkArea.first.west()), "ice last and boundary");
			Config.instance.bottomUp = true;
			WorkArea.update(mc);
			check(IceMiner.shouldMine(mc, WorkArea.first), "bottom layer");
			Config.instance.fluidGuard = true;
			check(WorkArea.guarded(mc, WorkArea.second), "regular ice guard");
			Config.instance.blacklist.add("minecraft:packed_ice");
		});
		context.waitTicks(42);
		context.takeScreenshot("diagnostics");
		check(context.computeOnClient(mc -> mc.player.getFoodData().getFoodLevel() > 10), "food consumed");
		context.waitTicks(60);
		check(context.computeOnClient(mc -> mc.player.getInventory().getItem(4).getDamageValue() < 1500), "pickaxe repaired");
		context.runOnClient(mc -> {
			IceMiner.setEnabled(mc, false);
			Config.instance.blacklist.clear();
			Config.instance.autoMend = Config.instance.autoEat = false;
			Config.instance.bottomUp = false;
			IceMiner.setEnabled(mc, true);
		});
		context.waitTicks(70);
		check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0,102,-2)).isAir()
			&& s.overworld().getBlockState(new BlockPos(0,101,-2)).isAir()
			&& s.overworld().getBlockState(new BlockPos(1,102,-2)).is(net.minecraft.world.level.block.Blocks.ICE)
			&& s.overworld().getBlockState(new BlockPos(-1,101,-2)).is(net.minecraft.world.level.block.Blocks.PACKED_ICE)),
			"mines inside both layers and keeps guarded and outside blocks");
		context.runOnClient(mc -> {
			IceMiner.setEnabled(mc, false);
			WorkArea.clear();
			Config.paste(original);
			IceMiner.resetStats();
		});
		server.runCommand("clear @a");
		server.runCommand("fill 0 102 -2 1 102 -2 air");
		server.runCommand("fill 0 101 -2 1 101 -2 packed_ice");
		server.runCommand("item replace entity @a hotbar.4 with diamond_pickaxe[enchantments={efficiency:5}]");
		context.waitTicks(6);
	}
}
