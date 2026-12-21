package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.icebreaker.AutoWalk;
import dev.icebreaker.Freecam;
import dev.icebreaker.IceMiner;
import dev.icebreaker.Spectate;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin {
	@ModifyExpressionValue(method = "tick", at = @At(value = "NEW", target = "net/minecraft/world/entity/player/Input"))
	private Input packedIceMiner$bodyInput(Input input) {
		return Freecam.active() ? Freecam.bodyInput() : IceMiner.moveInput(AutoWalk.input(Spectate.blocksInput() ? Input.EMPTY : input));
	}
}
