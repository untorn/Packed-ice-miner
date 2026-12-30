package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.icebreaker.Config;
import dev.icebreaker.IceMiner;
import dev.icebreaker.OrderDrop;
import dev.icebreaker.Visuals;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
	@ModifyExpressionValue(method = {"tick", "sendPosition"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getYRot()F"))
	private float packedIceMiner$sentYaw(float original) {
		return IceMiner.useSilentAim() ? IceMiner.sentYaw() : original;
	}

	@ModifyExpressionValue(method = {"tick", "sendPosition"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getXRot()F"))
	private float packedIceMiner$sentPitch(float original) {
		return IceMiner.useSilentAim() ? IceMiner.sentPitch() : original;
	}

	@Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$totem(CallbackInfo ci) {
		if (Visuals.hides(Config.instance.hideTotem)) {
			ci.cancel();
		}
	}

	@ModifyExpressionValue(method = {"isHorizontalCollisionMinor", "updateAutoJump"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getYRot()F"))
	private float packedIceMiner$moveYaw(float original) {
		return IceMiner.moveYaw(this, original);
	}

	@Inject(method = "closeContainer", at = @At("HEAD"))
	private void packedIceMiner$menuClosed(CallbackInfo info) {
		OrderDrop.menuClosed();
	}

	/** A menu the server closes is not the window for choosing an order. */
	@Inject(method = "clientSideCloseContainer", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$keepOrders(CallbackInfo info) {
		if (OrderDrop.choosing()) info.cancel();
	}
}
