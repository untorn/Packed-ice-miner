package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.icebreaker.Config;
import dev.icebreaker.Visuals;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MobEffectFogEnvironment.class)
abstract class MobEffectFogEnvironmentMixin {
	@ModifyReturnValue(method = "isApplicable", at = @At("RETURN"))
	private boolean packedIceMiner$clear(boolean original) {
		return original && !Visuals.hides(Config.instance.hideEffects);
	}
}
