package dev.icebreaker.mixin;

import dev.icebreaker.Config;
import dev.icebreaker.Visuals;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class HudMixin {
	@Inject(method = "extractConfusionOverlay", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$nausea(CallbackInfo ci) {
		if (Visuals.hides(Config.instance.hideEffects)) {
			ci.cancel();
		}
	}
}
