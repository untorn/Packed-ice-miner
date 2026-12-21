package dev.icebreaker.mixin;

import dev.icebreaker.Config;
import dev.icebreaker.Visuals;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LavaFogEnvironment.class)
abstract class LavaFogEnvironmentMixin {
	@Inject(method = "setupFog", at = @At("TAIL"))
	private void packedIceMiner$clear(FogData fog, Camera camera, ClientLevel level, float distance, DeltaTracker delta, CallbackInfo ci) {
		if (Visuals.hides(Config.instance.hideLavaFog)) {
			fog.environmentalStart = fog.environmentalEnd = fog.skyEnd = fog.cloudEnd = Float.MAX_VALUE;
		}
	}
}
