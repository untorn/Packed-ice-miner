package dev.icebreaker.mixin;

import dev.icebreaker.Privacy;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
	// Nearly all text passes through here on its way to the screen.
	@ModifyVariable(method = "getVisualOrder", at = @At("HEAD"), argsOnly = true)
	private FormattedText packedIceMiner$hideNames(FormattedText text) {
		return Privacy.hide(text);
	}
}
