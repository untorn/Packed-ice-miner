package dev.icebreaker;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import com.mojang.blaze3d.platform.InputConstants;

public final class FarmChecks {
	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
		System.out.println("[FarmChecks] ok: " + message);
	}

	private static boolean hidden(net.minecraft.world.level.block.state.BlockState state) {
		return state.getRenderShape() == net.minecraft.world.level.block.RenderShape.INVISIBLE;
	}

	private static int particles(ClientGameTestContext context) {
		return context.computeOnClient(mc -> Integer.parseInt(mc.particleEngine.countParticles().replaceFirst(".* ", "")));
	}

	/** Explodes TNT in the air, breaks a block, and returns the most particles seen. */
	private static int blast(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("summon tnt 0.5 112 -6 {fuse:4,NoGravity:1b}");
		int most = 0;
		for (int i = 0; i < 12; i++) {
			context.waitTick();
			most = Math.max(most, particles(context));
		}
		context.runOnClient(mc -> mc.level.addDestroyBlockEffect(new BlockPos(0, 104, -3), Blocks.COBBLESTONE.defaultBlockState()));
		context.waitTick();
		return Math.max(most, particles(context));
	}

	public static void run(ClientGameTestContext context, TestServerContext server) {
		String original = context.computeOnClient(mc -> Config.export());
		String scene = "execute positioned 0.5 102 -3 run summon ";
		server.runCommand("setblock 0 102 -2 redstone_wire");
		server.runCommand("setblock 1 102 -2 repeater");
		server.runCommand(scene + "tnt ~-1 ~ ~ {fuse:400,NoGravity:1b,Tags:[\"farm\"]}");
		server.runCommand(scene + "item ~1 ~ ~ {NoGravity:1b,PickupDelay:32767,Item:{id:\"minecraft:cobblestone\",count:64},Tags:[\"farm\"]}");
		context.waitTicks(10);
		context.takeScreenshot("farm-off");
		check(blast(context, server) > 10, "explosions and broken blocks normally make particles");
		context.waitTicks(100);
		int before = particles(context);
		context.runOnClient(mc -> {
			PackedIceMiner.FARM_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.j"));
			net.minecraft.client.KeyMapping.resetMapping();
		});
		context.getInput().pressKey(InputConstants.KEY_J);
		context.waitTicks(3);
		check(context.computeOnClient(mc -> Config.instance.farmMode), "the key turns Farm Mode on");
		context.waitTicks(20);
		context.takeScreenshot("farm-on");
		int most = blast(context, server);
		check(most <= before, "Farm Mode stops those particles: " + most);
		context.runOnClient(mc -> {
			int hidden = 0, shown = 0;
			for (var entity : mc.level.entitiesForRendering()) {
				if (Farm.hides(entity)) hidden++;
				else shown++;
			}
			check(hidden == 2 && shown >= 1, "only TNT and dropped items are hidden");
			Config.instance.farmItemRange = 16;
			check(java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false).filter(Farm::hides).count() == 1,
				"items close to you can stay visible");
			var wire = mc.level.getBlockState(new BlockPos(0, 102, -2));
			var repeater = mc.level.getBlockState(new BlockPos(1, 102, -2));
			check(wire.is(Blocks.REDSTONE_WIRE) && repeater.is(Blocks.REPEATER) && hidden(wire) && hidden(repeater)
				&& !hidden(Blocks.REDSTONE_LAMP.defaultBlockState()), "redstone is hidden, lamps are not");
			var hiss = net.minecraft.client.resources.sounds.SimpleSoundInstance.forLocalAmbience(net.minecraft.sounds.SoundEvents.TNT_PRIMED, 1, 1);
			int muted = 0;
			for (int i = 0; i < 10; i++) if (Farm.mutes(hiss, 1000000 + i * 50)) muted++;
			check(muted == 5 && Farm.mutes(hiss, 1001300), "a sound is muted after five repeats");
			check(!Farm.mutes(hiss, 1002500), "it plays again after a quiet second");
			Config.instance.farmMode = false;
			Config.paste(original);
			Farm.tick(mc);
			check(!hidden(repeater), "redstone comes back");
			check(Config.export().equals(original), "Farm Mode settings restored");
		});
		context.runOnClient(mc -> mc.gui.setScreen(new ClickGui()));
		context.waitTicks(15);
		dev.icebreaker.test.IceMinerTest.openFarm(context);
		context.takeScreenshot("farm-menu");
		context.runOnClient(mc -> mc.gui.setScreen(null));
		server.runCommand("fill 0 102 -2 1 102 -2 air");
		server.runCommand("kill @e[tag=farm]");
		context.waitTicks(3);
	}
}
