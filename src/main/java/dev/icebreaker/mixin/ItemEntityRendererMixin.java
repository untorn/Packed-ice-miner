package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.icebreaker.Config;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemEntityRenderer.class)
abstract class ItemEntityRendererMixin {
	// An item without an age lies still, see EntityRendererMixin.
	@WrapOperation(
		method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V")
	)
	private void packedIceMiner$lie(PoseStack pose, float x, float y, float z, Operation<Void> original, ItemEntityRenderState state) {
		if (!Config.instance.itemPhysics) {
			original.call(pose, x, y, z);
			return;
		}
		boolean lying = state.ageInTicks == 0;
		var box = state.item.getModelBoundingBox();
		boolean flat = box.getZsize() <= 0.0625;
		// Flat items lie on their front, on top of each other in a stack. Blocks stand on the ground.
		double ground = flat ? box.maxZ + box.getZsize() * 0.75 * (state.count - 1) : -box.minY;
		original.call(pose, x, lying ? (float) ground + 0.005F : 0.2F, z);
		pose.mulPose(Axis.YP.rotation(state.bobOffset));
		pose.mulPose(Axis.XP.rotationDegrees((flat ? 90 : 0) + state.ageInTicks * 16));
		// The game's own spinning comes next, so this takes it back.
		pose.mulPose(Axis.YP.rotation(-ItemEntity.getSpin(state.ageInTicks, state.bobOffset)));
	}
}
