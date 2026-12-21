package dev.icebreaker.mixin;

import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class ScreenMixin {
	@Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$scene(GuiGraphicsExtractor g, float delta, CallbackInfo ci) {
		if (MenuSkin.panorama(g, (Screen) (Object) this)) ci.cancel();
	}

	@Inject(method = "extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$background(GuiGraphicsExtractor g, int x, int y, int w, int h, CallbackInfo ci) {
		if (MenuSkin.background(g, x, y, w, h)) ci.cancel();
	}
}
