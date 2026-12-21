package dev.icebreaker.mixin;

import dev.icebreaker.Config;
import dev.icebreaker.Visuals;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
abstract class ScreenEffectRendererMixin {
	@Inject(method = "renderFire", at = @At("HEAD"), cancellable = true)
	private static void packedIceMiner$fire(CallbackInfo ci) {
		if (Visuals.hides(Config.instance.hideFire)) {
			ci.cancel();
		}
	}

	@Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$totem(CallbackInfo ci) {
		if (Visuals.hides(Config.instance.hideTotem)) {
			ci.cancel();
		}
	}
}
