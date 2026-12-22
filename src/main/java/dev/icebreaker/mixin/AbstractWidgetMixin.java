package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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

	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/AbstractWidget;extractWidgetRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	private void packedIceMiner$button(AbstractWidget widget, GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, Operation<Void> original) {
		if (!MenuSkin.button(g, widget)) original.call(widget, g, mouseX, mouseY, delta);
	}
}
