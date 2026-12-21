package dev.icebreaker.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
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
}
