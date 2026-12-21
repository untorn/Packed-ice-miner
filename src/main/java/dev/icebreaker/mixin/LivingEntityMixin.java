package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.icebreaker.Config;
import dev.icebreaker.IceMiner;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@ModifyReturnValue(method = "getModifiedSwingDuration", at = @At("RETURN"))
	private int packedIceMiner$swing(int original) {
		return Config.instance.handView && (Object) this == Minecraft.getInstance().player
			? Math.max(1, original * Config.instance.swingTicks / 6) : original;
	}

	@ModifyExpressionValue(method = "jumpFromGround", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getYRot()F"))
	private float packedIceMiner$moveYaw(float original) {
		return IceMiner.moveYaw(this, original);
	}
}
