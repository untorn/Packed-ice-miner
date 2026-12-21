package dev.icebreaker.mixin;

import dev.icebreaker.Config;
import dev.icebreaker.Farm;
import net.minecraft.client.renderer.blockentity.PistonHeadRenderer;
import net.minecraft.client.renderer.blockentity.state.PistonHeadRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PistonHeadRenderer.class)
abstract class PistonHeadRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/PistonHeadRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$hide(PistonMovingBlockEntity piston, PistonHeadRenderState state, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay, CallbackInfo ci) {
		if (Farm.hidesMoving()) {
			state.block = state.base = null;
			ci.cancel();
		}
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/PistonHeadRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("TAIL"))
	private void packedIceMiner$snap(PistonMovingBlockEntity piston, PistonHeadRenderState state, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay, CallbackInfo ci) {
		if (Farm.hides(Config.instance.farmPistons)) {
			state.xOffset = state.yOffset = state.zOffset = 0;
		}
	}
}
