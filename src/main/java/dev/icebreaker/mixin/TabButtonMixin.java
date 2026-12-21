package dev.icebreaker.mixin;

import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MenuTabBar.MenuTabButton.class)
abstract class TabButtonMixin {
	@Inject(method = "extractLabel", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$label(ActiveTextCollector text, CallbackInfo ci) {
		AbstractWidget tab = (AbstractWidget) (Object) this;
		if (MenuSkin.label(tab, tab.getMessage(), 1)) ci.cancel();
	}

	// The picked tab is already filled with the theme color.
	@Inject(method = "extractMenuBackground", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$background(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, CallbackInfo ci) {
		if (MenuSkin.active()) ci.cancel();
	}

	@Inject(method = "extractFocusUnderline", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$underline(GuiGraphicsExtractor g, Font font, int color, CallbackInfo ci) {
		if (MenuSkin.active()) ci.cancel();
	}
}
