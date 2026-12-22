package dev.icebreaker.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
abstract class GuiGraphicsMixin {
	// Every widget sprite of Minecraft's buttons, sliders, fields, tabs and scroll bars is drawn through here.
	@Inject(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$sprite(RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color, CallbackInfo ci) {
		if (MenuSkin.sprite((GuiGraphicsExtractor) (Object) this, sprite, x, y, w, h, color)) ci.cancel();
	}

	@Inject(method = "blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$separator(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int w, int h, int textureW, int textureH, CallbackInfo ci) {
		if (MenuSkin.separator((GuiGraphicsExtractor) (Object) this, texture, x, y, w)) ci.cancel();
	}

	// All of Minecraft's plain text ends up here.
	@Inject(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$text(Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow, CallbackInfo ci) {
		if (MenuSkin.listText((GuiGraphicsExtractor) (Object) this, text, x, y, color)) ci.cancel();
	}

	@Inject(method = "centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$centered(Font font, Component text, int x, int y, int color, CallbackInfo ci) {
		if (MenuSkin.centered((GuiGraphicsExtractor) (Object) this, text, x, y, color)) ci.cancel();
	}

	@Inject(method = "fill(IIIII)V", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$fill(int x0, int y0, int x1, int y1, int color, CallbackInfo ci) {
		if (MenuSkin.fill((GuiGraphicsExtractor) (Object) this, x0, y0, x1, y1, color)) ci.cancel();
	}
}
