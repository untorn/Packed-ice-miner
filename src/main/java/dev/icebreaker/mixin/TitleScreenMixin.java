package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.icebreaker.Config;
import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Minecraft's own title screen, so other mods still find it and can add their buttons.
@Mixin(TitleScreen.class)
abstract class TitleScreenMixin {
	@WrapMethod(method = "render")
	private void packedIceMiner$look(GuiGraphics g, int mouseX, int mouseY, float delta, Operation<Void> original) {
		MenuSkin.home = Config.instance.homeScreen;
		original.call(g, mouseX, mouseY, delta);
		MenuSkin.home = false;
	}

	@WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/LogoRenderer;renderLogo(Lnet/minecraft/client/gui/GuiGraphics;IF)V"))
	private boolean packedIceMiner$logo(LogoRenderer logo, GuiGraphics g, int width, float alpha) {
		return !Config.instance.homeScreen;
	}

	@WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/SplashRenderer;render(Lnet/minecraft/client/gui/GuiGraphics;ILnet/minecraft/client/gui/Font;F)V"))
	private boolean packedIceMiner$splash(SplashRenderer splash, GuiGraphics g, int width, Font font, float alpha) {
		return !Config.instance.homeScreen;
	}
}
