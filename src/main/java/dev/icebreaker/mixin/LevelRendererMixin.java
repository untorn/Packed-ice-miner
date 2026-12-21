package dev.icebreaker.mixin;

import dev.icebreaker.Farm;
import dev.icebreaker.Freecam;
import dev.icebreaker.Spectate;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	// Powered dust changes its state all the time; rebuilding chunks for it is wasted while it is hidden.
	@Inject(method = "blockChanged", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$hiddenRedstone(BlockGetter level, BlockPos pos, BlockState before, BlockState after, int flags, CallbackInfo ci) {
		if (before.getBlock() == after.getBlock() && Farm.hides(after)) {
			ci.cancel();
		}
	}

	// Like spectators, a freecam inside a solid block turns off cave culling, which would otherwise hide the world.
	@ModifyVariable(method = "cullTerrain", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private boolean packedIceMiner$freecamCulling(boolean spectator) {
		return spectator || Freecam.active() || Spectate.viewing();
	}
}
