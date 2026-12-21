package dev.icebreaker.mixin;

import dev.icebreaker.MenuSkin;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractStringWidget.class)
abstract class AbstractStringWidgetMixin {
	@Shadow
	private Consumer<Style> componentClickHandler;

	// Screen titles and captions; text with clickable parts stays Minecraft's.
	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$title(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		AbstractWidget widget = (AbstractWidget) (Object) this;
		if (widget instanceof StringWidget && componentClickHandler == null && MenuSkin.title(g, widget, widget.getMessage())) ci.cancel();
	}
}
