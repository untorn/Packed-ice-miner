package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.icebreaker.MenuSkin;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Draws and measures text in the same font, so the cursor, selection and clicks line up. */
@Mixin(EditBox.class)
abstract class EditBoxMixin {
	@Shadow
	private boolean bordered;
	@Shadow
	@Final
	private List<EditBox.TextFormatter> formatters;

	@Unique
	private boolean packedIceMiner$typed() {
		return MenuSkin.typed((EditBox) (Object) this, bordered, !formatters.isEmpty());
	}

	@WrapMethod(method = "extractWidgetRenderState")
	private void packedIceMiner$text(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, Operation<Void> original) {
		boolean before = MenuSkin.inList;
		MenuSkin.inList = packedIceMiner$typed();
		original.call(g, mouseX, mouseY, delta);
		MenuSkin.inList = before;
	}

	@WrapOperation(method = {"extractWidgetRenderState", "updateTextPosition", "getScreenX"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Ljava/lang/String;)I"))
	private int packedIceMiner$width(Font font, String text, Operation<Integer> original) {
		return packedIceMiner$typed() ? MenuSkin.textWidth(text) : original.call(font, text);
	}

	@WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/util/FormattedCharSequence;)I"))
	private int packedIceMiner$width(Font font, FormattedCharSequence text, Operation<Integer> original) {
		if (!packedIceMiner$typed()) return original.call(font, text);
		StringBuilder plain = new StringBuilder();
		text.accept((index, style, codepoint) -> {
			plain.appendCodePoint(codepoint);
			return true;
		});
		return MenuSkin.textWidth(plain.toString());
	}

	@WrapOperation(method = {"extractWidgetRenderState", "updateTextPosition", "scrollTo", "findClickedPositionInText"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;plainSubstrByWidth(Ljava/lang/String;I)Ljava/lang/String;"))
	private String packedIceMiner$fit(Font font, String text, int width, Operation<String> original) {
		return packedIceMiner$typed() ? MenuSkin.fit(text, width, false) : original.call(font, text, width);
	}

	@WrapOperation(method = "scrollTo", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;plainSubstrByWidth(Ljava/lang/String;IZ)Ljava/lang/String;"))
	private String packedIceMiner$fit(Font font, String text, int width, boolean end, Operation<String> original) {
		return packedIceMiner$typed() ? MenuSkin.fit(text, width, end) : original.call(font, text, width, end);
	}
}
