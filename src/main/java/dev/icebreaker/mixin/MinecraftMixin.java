package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.icebreaker.IceMiner;
import dev.icebreaker.Support;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@ModifyExpressionValue(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z", ordinal = 2))
	private boolean packedIceMiner$eat(boolean original) {
		return original || Support.eating();
	}

	@WrapMethod(method = "continueAttack")
	private void packedIceMiner$keepMining(boolean attacking, Operation<Void> original) {
		IceMiner.continueAttack((Minecraft) (Object) this, attacking, original);
	}
}
