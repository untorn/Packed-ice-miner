package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.icebreaker.Visuals;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientClockManager.ClientClockInstance.class)
abstract class ClientClockMixin {
	@ModifyReturnValue(method = "totalTicks", at = @At("RETURN"))
	private long packedIceMiner$time(long original) {
		return Visuals.dayTime(original);
	}
}
