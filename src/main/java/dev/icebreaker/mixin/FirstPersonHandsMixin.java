package dev.icebreaker.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.icebreaker.Config;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsMixin {
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
	private void packedIceMiner$handView(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack,
		float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		Config config = Config.instance;
		if (!config.handView || hand == InteractionHand.OFF_HAND && !config.offHandToo) {
			return;
		}
		boolean right = (player.avatarRenderState.mainArm == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
		float side = right ? 1 : -1;
		float size = (float) config.handSize;
		pose.translate((float) config.handX * side, (float) config.handY, (float) config.handZ);
		// Turns around the point where vanilla places the item.
		pose.translate(0.56F * side, -0.52F, -0.72F);
		pose.rotateDegrees(Axis.ZP, (float) config.handSlant * side);
		pose.rotateDegrees(Axis.YP, (float) config.handTurn * side);
		pose.rotateDegrees(Axis.XP, (float) config.handTilt);
		pose.scale(size, size, size);
		pose.translate(-0.56F * side, 0.52F, 0.72F);
	}
}
