package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.icebreaker.Visuals;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
abstract class LevelMixin {
	// The singleplayer server shares this class and must keep its real weather.
	@ModifyReturnValue(method = "getRainLevel", at = @At("RETURN"))
	private float packedIceMiner$rain(float original) {
		return ((Level) (Object) this).isClientSide() ? Visuals.weather(original, false) : original;
	}

	@ModifyReturnValue(method = "getThunderLevel", at = @At("RETURN"))
	private float packedIceMiner$thunder(float original) {
		return ((Level) (Object) this).isClientSide() ? Visuals.weather(original, true) : original;
	}
}
