package dev.icebreaker.mixin;

import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractWidget.class)
abstract class AbstractWidgetMixin {
	// The labels of buttons, sliders and cycling buttons.
	@Inject(method = "extractScrollingStringOverContents", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$label(ActiveTextCollector text, Component message, int margin, CallbackInfo ci) {
		if (MenuSkin.label((AbstractWidget) (Object) this, message, margin)) ci.cancel();
	}
}
