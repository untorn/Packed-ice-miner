package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.icebreaker.BuildOutline;
import dev.icebreaker.IceMiner;
import dev.icebreaker.Spectate;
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

	@ModifyExpressionValue(method = "startUseItem", at = @At(value = "CONSTANT", args = "intValue=4"))
	private int packedIceMiner$fastPlace(int delay) {
		return Support.placeDelay(((Minecraft) (Object) this).player, delay);
	}

	@WrapMethod(method = "continueAttack")
	private void packedIceMiner$keepMining(boolean attacking, Operation<Void> original) {
		Minecraft mc = (Minecraft) (Object) this;
		IceMiner.continueAttack(mc, attacking && !Spectate.blocksInput() && !BuildOutline.holding(mc), original);
	}

	// While you watch someone else, a click would hit whatever your own player happens to face.
	@WrapMethod(method = "startAttack")
	private boolean packedIceMiner$attack(Operation<Boolean> original) {
		return !Spectate.blocksInput() && !BuildOutline.click((Minecraft) (Object) this, false) && original.call();
	}

	@WrapMethod(method = "startUseItem")
	private void packedIceMiner$use(Operation<Void> original) {
		if (!Spectate.blocksInput() && !BuildOutline.click((Minecraft) (Object) this, true)) {
			original.call();
		}
	}
}
