package dev.icebreaker.mixin;

import dev.icebreaker.Config;
import dev.icebreaker.Farm;
import dev.icebreaker.IceMiner;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
	// The red afterimage replaces the block particles, which would cover it.
	@Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$skipParticles(CallbackInfo ci) {
		if (IceMiner.isBreaking() || Farm.hides(Config.instance.farmBlocks)) {
			ci.cancel();
		}
	}

	@Inject(method = "addBreakingBlockEffect", at = @At("HEAD"), cancellable = true)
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
}
