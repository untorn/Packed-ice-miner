package dev.icebreaker.mixin;

import dev.icebreaker.Privacy;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MutableComponent.class)
abstract class MutableComponentMixin {
	// A text remembers how it looked the first time, which may have been with the name in it.
	@Inject(method = "getVisualOrderText", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$hideNames(CallbackInfoReturnable<FormattedCharSequence> cir) {
		FormattedText text = (FormattedText) this;
		if (Privacy.hide(text) != text) cir.setReturnValue(Language.getInstance().getVisualOrder(text));
	}
}
