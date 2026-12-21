package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.icebreaker.Config;
import dev.icebreaker.Visuals;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
	@ModifyExpressionValue(method = "extractPlayerState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F"))
	private float packedIceMiner$nausea(float original) {
		return Visuals.hides(Config.instance.hideEffects) ? 0 : original;
	}
}
