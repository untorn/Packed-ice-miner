package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.icebreaker.Config;
import net.minecraft.util.ARGB;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnvironmentAttributeProbe.class)
abstract class EnvironmentAttributeProbeMixin {
	@ModifyReturnValue(method = "getValue", at = @At("RETURN"))
	private Object packedIceMiner$sky(Object original, EnvironmentAttribute<?> attribute, float partial) {
		Config config = Config.instance;
		return config.ambience && config.customSky && attribute == EnvironmentAttributes.SKY_COLOR ? (Object) ARGB.vector3fFromRGB24(config.skyColor) : original;
	}
}
