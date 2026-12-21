package dev.icebreaker.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.icebreaker.Config;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
	@Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
	private void packedIceMiner$handView(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack,
		float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		Config config = Config.instance;
		if (!config.handView || hand == InteractionHand.OFF_HAND && !config.offHandToo) {
			return;
		}
		boolean right = (player.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
		float side = right ? 1 : -1;
		float size = (float) config.handSize;
		pose.translate((float) config.handX * side, (float) config.handY, (float) config.handZ);
		// Turns around the point where vanilla places the item.
		pose.translate(0.56F * side, -0.52F, -0.72F);
		pose.mulPose(Axis.ZP.rotationDegrees((float) config.handSlant * side));
		pose.mulPose(Axis.YP.rotationDegrees((float) config.handTurn * side));
		pose.mulPose(Axis.XP.rotationDegrees((float) config.handTilt));
		pose.scale(size, size, size);
		pose.translate(-0.56F * side, 0.52F, 0.72F);
	}
}
