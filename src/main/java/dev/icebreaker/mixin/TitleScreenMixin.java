package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.icebreaker.Config;
import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Minecraft's own title screen, so other mods still find it and can add their buttons.
@Mixin(TitleScreen.class)
abstract class TitleScreenMixin {
	@WrapMethod(method = "extractRenderState")
	private void packedIceMiner$look(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, Operation<Void> original) {
		MenuSkin.home = Config.instance.homeScreen;
		original.call(g, mouseX, mouseY, delta);
		MenuSkin.home = false;
	}

	@WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"))
	private boolean packedIceMiner$logo(LogoRenderer logo, GuiGraphicsExtractor g, int width, float alpha) {
		return !Config.instance.homeScreen;
	}

	@WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"))
	private boolean packedIceMiner$splash(SplashRenderer splash, GuiGraphicsExtractor g, int width, Font font, float alpha) {
		return !Config.instance.homeScreen;
	}
}
