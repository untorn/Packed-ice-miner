package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingOverlay.class)
abstract class LoadingOverlayMixin {
	@Shadow
	private float currentProgress;

	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
	private int packedIceMiner$background(int original) {
		return MenuSkin.loadingBackground(original);
	}

	@Inject(method = "extractProgressBar", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$bar(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float alpha, CallbackInfo ci) {
		if (MenuSkin.loadingBar(g, x0, y0, x1, y1, currentProgress, alpha)) ci.cancel();
	}
}
