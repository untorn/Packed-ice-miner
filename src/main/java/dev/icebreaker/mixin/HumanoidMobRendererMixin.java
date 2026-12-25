package dev.icebreaker.mixin;

import dev.icebreaker.Privacy;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidMobRenderer.class)
abstract class HumanoidMobRendererMixin {
	@Inject(method = "extractHumanoidRenderState", at = @At("TAIL"))
	private static void packedIceMiner$hideTrims(LivingEntity entity, HumanoidRenderState state, float partial, ItemModelResolver resolver, CallbackInfo ci) {
		state.headEquipment = Privacy.armor(state.headEquipment, entity);
		state.chestEquipment = Privacy.armor(state.chestEquipment, entity);
		state.legsEquipment = Privacy.armor(state.legsEquipment, entity);
		state.feetEquipment = Privacy.armor(state.feetEquipment, entity);
	}
}
