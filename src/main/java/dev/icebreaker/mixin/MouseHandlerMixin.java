package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.icebreaker.AutoWalk;
import dev.icebreaker.BuildOutline;
import dev.icebreaker.Config;
import dev.icebreaker.FreeLook;
import dev.icebreaker.Freecam;
import dev.icebreaker.IceMiner;
import dev.icebreaker.Spectate;
import dev.icebreaker.Support;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow private double accumulatedDX;
	@Shadow private double accumulatedDY;

	// Some clients cancel the vanilla turn call and rotate the player directly.
	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$cameraMouse(double elapsed, CallbackInfo ci) {
		boolean look = FreeLook.active() && Config.instance.lookCamera;
		boolean spectate = Spectate.viewing() && (Config.instance.spectateFree || !Config.instance.spectateControl);
		if (!Freecam.active() && !look && !spectate) return;
		ci.cancel();
		var options = minecraft.options;
		double sensitivity = options.sensitivity().get() * 0.6F + 0.2F;
		double scale = sensitivity * sensitivity * sensitivity * 8 / Support.zoom();
		double dx = (options.invertMouseX().get() ? -accumulatedDX : accumulatedDX) * scale;
		double dy = (options.invertMouseY().get() ? -accumulatedDY : accumulatedDY) * scale;
		if (look) FreeLook.turn(dx, dy);
		else if (spectate) Spectate.turn(dx, dy);
		else Freecam.turn(dx, dy);
	}

	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void packedIceMiner$mouse(LocalPlayer player, double dx, double dy, Operation<Void> original) {
		double scale = Support.zoom();
		original.call(player, dx / scale, dy / scale);
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$scroll(long window, double x, double y, CallbackInfo ci) {
		if (window == minecraft.getWindow().handle() && minecraft.gui.screen() == null && y != 0 && Double.isFinite(y)
			&& (BuildOutline.scroll(minecraft, y) || Freecam.scroll(y) || FreeLook.scroll(y) || Spectate.scroll(y))) {
			ci.cancel();
		}
	}

	// Runs once per frame, so the visible camera turns smoothly when silent aim is off.
	@Inject(method = "handleAccumulatedMovement", at = @At("TAIL"))
	private void packedIceMiner$turnCamera(CallbackInfo ci) {
		if (Freecam.active()) return;
		if (AutoWalk.steering()) {
			AutoWalk.camera(this.minecraft);
		} else if (this.minecraft.player != null && IceMiner.isAiming() && !IceMiner.silent() && !FreeLook.movesPlayer() && !IceMiner.isMoving(this.minecraft)) {
			float partial = this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			this.minecraft.player.setYRot(IceMiner.cameraYaw(partial));
			this.minecraft.player.setXRot(IceMiner.cameraPitch(partial));
		}
	}
}
