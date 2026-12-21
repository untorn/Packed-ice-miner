package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.icebreaker.Config;
import dev.icebreaker.Visuals;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AtmosphericFogEnvironment.class)
abstract class AtmosphericFogEnvironmentMixin {
	@ModifyReturnValue(method = "getBaseColor", at = @At("RETURN"))
	private Vector3fc packedIceMiner$color(Vector3fc original) {
		return Visuals.fogColor(original);
	}

	@Inject(method = "setupFog", at = @At("TAIL"))
	private void packedIceMiner$distance(FogData fog, Camera camera, ClientLevel level, float distance, DeltaTracker delta, CallbackInfo ci) {
		Config config = Config.instance;
		if (config.ambience && config.customFog) {
			fog.environmentalStart = Math.min(config.fogStart, config.fogEnd);
			fog.environmentalEnd = Math.max(fog.environmentalStart + 1, config.fogEnd);
			fog.skyEnd = Math.min(fog.skyEnd, fog.environmentalEnd);
			fog.cloudEnd = Math.min(fog.cloudEnd, fog.environmentalEnd);
		}
	}
}
