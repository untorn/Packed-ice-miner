package dev.icebreaker.mixin;

import dev.icebreaker.Config;
import dev.icebreaker.Farm;
import dev.icebreaker.IceMiner;
import dev.icebreaker.Survey;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
	@Inject(method = "sendBlockUpdated", at = @At("HEAD"))
	private void packedIceMiner$changed(BlockPos pos, BlockState old, BlockState state, int flags, CallbackInfo ci) {
		Survey.changed(pos, state);
	}

	// The red afterimage replaces the block particles, which would cover it.
	@Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$skipParticles(CallbackInfo ci) {
		if (IceMiner.isBreaking() || Farm.hides(Config.instance.farmBlocks)) {
			ci.cancel();
		}
	}

	@Inject(method = "addBreakingBlockEffects", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$farmBreaking(CallbackInfo ci) {
		if (Farm.hides(Config.instance.farmBlocks)) {
			ci.cancel();
		}
	}

	@Inject(method = "trackExplosionEffects", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$farmExplosion(CallbackInfo ci) {
		if (Farm.hides(Config.instance.farmExplosions)) {
			ci.cancel();
		}
	}

	// Powered dust changes its state all the time; rebuilding chunks for it is wasted while it is hidden.
	@Inject(method = "sendBlockUpdated", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$hiddenRedstone(BlockPos pos, BlockState before, BlockState after, int flags, CallbackInfo ci) {
		if (Farm.skipsRedraw(pos, before, after)) {
			ci.cancel();
		}
	}
}
