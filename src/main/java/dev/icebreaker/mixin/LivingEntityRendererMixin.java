package dev.icebreaker.mixin;

import dev.icebreaker.IceMiner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
		at = @At("TAIL")
	)
	private void packedIceMiner$showRealAim(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
		if (entity == Minecraft.getInstance().player && IceMiner.isAiming() && IceMiner.silent()) {
			state.bodyRot = IceMiner.bodyYaw(partial);
			state.yRot = Mth.wrapDegrees(IceMiner.yaw(partial) - state.bodyRot);
			state.xRot = IceMiner.pitch(partial);
		}
	}
}
