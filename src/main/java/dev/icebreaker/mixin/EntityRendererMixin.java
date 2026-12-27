package dev.icebreaker.mixin;

import dev.icebreaker.Config;
import dev.icebreaker.Esp;
import dev.icebreaker.Visuals;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void packedIceMiner$fire(Entity entity, EntityRenderState state, float partial, CallbackInfo ci) {
		if (Visuals.hides(Config.instance.hideEntityFire)) {
			state.displayFireAnimation = false;
		}
		if (Esp.replaces(entity)) state.nameTag = state.scoreText = null;
		// Tells ItemEntityRendererMixin which items lie on the ground.
		if (Config.instance.itemPhysics && entity instanceof ItemEntity && (entity.onGround() || entity.isInWater())) state.ageInTicks = 0;
	}
}
