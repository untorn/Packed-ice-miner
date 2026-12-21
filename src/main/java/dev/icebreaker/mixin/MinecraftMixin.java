package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.icebreaker.Config;
import dev.icebreaker.HomeScreen;
import dev.icebreaker.IceMiner;
import dev.icebreaker.Spectate;
import dev.icebreaker.Support;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Shadow
	private boolean clientLevelTeardownInProgress;

	// Minecraft opens its title screen directly, or when it is asked for no screen without a world.
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen packedIceMiner$home(Screen screen) {
		boolean title = screen == null ? ((Minecraft) (Object) this).level == null && !clientLevelTeardownInProgress : screen.getClass() == TitleScreen.class;
		return title && Config.instance.homeScreen ? new HomeScreen() : screen;
	}

	@ModifyExpressionValue(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z", ordinal = 2))
	private boolean packedIceMiner$eat(boolean original) {
		return original || Support.eating();
	}

	@WrapMethod(method = "continueAttack")
	private void packedIceMiner$keepMining(boolean attacking, Operation<Void> original) {
		IceMiner.continueAttack((Minecraft) (Object) this, attacking && !Spectate.blocksInput(), original);
	}

	// While you watch someone else, a click would hit whatever your own player happens to face.
	@WrapMethod(method = "startAttack")
	private boolean packedIceMiner$attack(Operation<Boolean> original) {
		return !Spectate.blocksInput() && original.call();
	}

	@WrapMethod(method = "startUseItem")
	private void packedIceMiner$use(Operation<Void> original) {
		if (!Spectate.blocksInput()) {
			original.call();
		}
	}
}
