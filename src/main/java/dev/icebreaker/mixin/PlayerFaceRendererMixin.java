package dev.icebreaker.mixin;

import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerFaceExtractor.class)
abstract class PlayerFaceRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/entity/player/PlayerSkin;III)V", at = @At("HEAD"), cancellable = true)
	private static void packedIceMiner$face(GuiGraphicsExtractor g, PlayerSkin skin, int x, int y, int size, CallbackInfo ci) {
		if (MenuSkin.face(g, skin)) ci.cancel();
	}
}
