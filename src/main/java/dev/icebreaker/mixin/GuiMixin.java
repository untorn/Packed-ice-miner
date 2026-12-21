package dev.icebreaker.mixin;

import dev.icebreaker.Config;
import dev.icebreaker.HomeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
abstract class GuiMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	private boolean clientLevelTeardownInProgress;

	// Minecraft opens its title screen directly, or when it is asked for no screen without a world.
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen packedIceMiner$home(Screen screen) {
		boolean title = screen == null ? minecraft.level == null && !clientLevelTeardownInProgress : screen.getClass() == TitleScreen.class;
		return title && Config.instance.homeScreen ? new HomeScreen() : screen;
	}
}
