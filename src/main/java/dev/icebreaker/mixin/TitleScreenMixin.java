package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.icebreaker.ClickGui;
import dev.icebreaker.Config;
import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Minecraft's own title screen, so other mods still find it and can add their buttons.
@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen {
	private TitleScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void packedIceMiner$button(CallbackInfo ci) {
		if (!Config.instance.homeScreen) return;
		addRenderableWidget(Button.builder(Component.literal("Ice Miner"), b -> minecraft.gui.setScreen(new ClickGui())).bounds(width - 76, 6, 70, 20).build());
	}

	@WrapMethod(method = "extractRenderState")
	private void packedIceMiner$font(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, Operation<Void> original) {
		MenuSkin.inList = true;
		original.call(g, mouseX, mouseY, delta);
		MenuSkin.inList = false;
	}

	@WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"))
	private boolean packedIceMiner$logo(LogoRenderer logo, GuiGraphicsExtractor g, int width, float alpha) {
		return !MenuSkin.logo(g, width, alpha);
	}

	@WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"))
	private boolean packedIceMiner$splash(SplashRenderer splash, GuiGraphicsExtractor g, int width, Font font, float alpha) {
		return !Config.instance.homeScreen;
	}
}
