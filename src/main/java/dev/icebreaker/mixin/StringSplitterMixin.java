package dev.icebreaker.mixin;

import dev.icebreaker.Privacy;
import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(StringSplitter.class)
abstract class StringSplitterMixin {
	// Measures and wraps the text that is shown, not the hidden one.
	@ModifyVariable(method = {"stringWidth(Lnet/minecraft/network/chat/FormattedText;)F",
		"splitLines(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/network/chat/Style;Ljava/util/function/BiConsumer;)V"}, at = @At("HEAD"), argsOnly = true)
	private FormattedText packedIceMiner$hideNames(FormattedText text) {
		return Privacy.hide(text);
	}
}
