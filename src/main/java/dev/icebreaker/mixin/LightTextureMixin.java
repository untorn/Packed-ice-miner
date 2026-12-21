package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.icebreaker.Config;
import dev.icebreaker.Visuals;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightTexture.class)
abstract class LightTextureMixin {
	@ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/dimension/DimensionType;ambientLight()F"))
	private float packedIceMiner$brightness(float original) {
		return Config.instance.fullbright ? Math.max(original, (float) Config.instance.brightness) : original;
	}

	@ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F"))
	private float packedIceMiner$darkness(float original) {
		return Visuals.hides(Config.instance.hideEffects) ? 0 : original;
	}
}
