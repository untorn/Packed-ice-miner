package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.icebreaker.Config;
import dev.icebreaker.FreeLook;
import dev.icebreaker.Freecam;
import dev.icebreaker.Spectate;
import dev.icebreaker.Support;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow private boolean detached;
	@Shadow private Entity entity;
	@Shadow protected abstract void setPosition(Vec3 position);
	@Shadow protected abstract void setRotation(float yaw, float pitch);
	@Shadow protected abstract void move(float forward, float up, float left);
	@Shadow private float getMaxZoom(float distance) { throw new AssertionError(); }

	@ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
	private float packedIceMiner$yaw(float original) {
		return FreeLook.rotatesView() ? FreeLook.yaw() : original;
	}

	@ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	private float packedIceMiner$pitch(float original) {
		return FreeLook.rotatesView() ? FreeLook.pitch() : original;
	}

	@WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
	private float packedIceMiner$distance(Camera camera, float distance, Operation<Float> original) {
		if (FreeLook.active()) {
			distance *= (float) Config.instance.lookDistance / 4;
			if (Config.instance.throughWalls) {
				return distance;
			}
		}
		return original.call(camera, distance);
	}

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void packedIceMiner$detach(float partial, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (Freecam.active() && entity == mc.player) {
			detached = Config.instance.showBody;
			setPosition(Freecam.update(mc));
			setRotation(Freecam.yaw(), Freecam.pitch());
		} else if (Spectate.viewing() && entity == mc.player) {
			detached = true;
			setPosition(Spectate.update(partial));
			setRotation(Spectate.yaw(), Spectate.pitch());
			if (!Spectate.firstPerson()) {
				float distance = (float) Config.instance.spectateDistance;
				move(-(Config.instance.spectateWalls ? distance : getMaxZoom(distance)), 0, 0);
			}
		}
	}

	// Like spectators, a freecam inside a solid block turns off cave culling, which would otherwise hide the world.
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z"))
	private boolean packedIceMiner$freecamCulling(boolean spectator) {
		return spectator || Freecam.active() || Spectate.viewing();
	}

	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float packedIceMiner$zoom(float original) {
		return (float) (original / Support.zoom());
	}
}
