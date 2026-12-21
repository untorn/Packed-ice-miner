package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.icebreaker.Visuals;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.ClientLevelData.class)
abstract class ClientLevelDataMixin {
	@ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
	private long packedIceMiner$time(long original) {
		return Visuals.dayTime(original);
	}
}
