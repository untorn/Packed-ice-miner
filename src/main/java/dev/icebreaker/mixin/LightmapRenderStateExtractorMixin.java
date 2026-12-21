package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.icebreaker.Config;
import dev.icebreaker.Visuals;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
	@Inject(method = "extract", at = @At("TAIL"))
	private void packedIceMiner$brightness(LightmapRenderState state, float partial, CallbackInfo ci) {
		if (Config.instance.fullbright) {
			state.ambientColor = new Vector3f(state.ambientColor).max(new Vector3f((float) Config.instance.brightness));
		}
	}

	@ModifyExpressionValue(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F"))
	private float packedIceMiner$darkness(float original) {
		return Visuals.hides(Config.instance.hideEffects) ? 0 : original;
	}
}
