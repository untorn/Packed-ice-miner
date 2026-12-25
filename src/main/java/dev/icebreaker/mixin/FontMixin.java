package dev.icebreaker.mixin;

import dev.icebreaker.Privacy;
import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Font.class)
abstract class FontMixin {
	// Plain text that other mods draw in the world.
	@ModifyVariable(method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;", at = @At("HEAD"), argsOnly = true)
	private String packedIceMiner$hideNames(String text) {
		return Privacy.hide(text);
	}
}
