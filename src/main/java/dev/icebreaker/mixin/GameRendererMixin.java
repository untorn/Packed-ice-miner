package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.icebreaker.Config;
import dev.icebreaker.Spectate;
import dev.icebreaker.Support;
import dev.icebreaker.Visuals;
import net.minecraft.client.Camera;
import dev.icebreaker.Freecam;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float packedIceMiner$zoom(float original, Camera camera, float delta, boolean world) {
		return world ? (float) (original / Support.zoom()) : original;
	}

	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$hurtShake(CallbackInfo ci) {
		if (Visuals.hides(Config.instance.hideHurtShake)) {
			ci.cancel();
		}
	}

	@ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F"))
	private float packedIceMiner$nausea(float original) {
		return Visuals.hides(Config.instance.hideEffects) ? 0 : original;
	}

	@ModifyExpressionValue(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
	private boolean packedIceMiner$hands(boolean original) {
		return Freecam.active() ? Config.instance.showHands : original && !Spectate.viewing();
	}
}
