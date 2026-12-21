package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.icebreaker.Farm;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class EntityMixin {
	@WrapWithCondition(method = "doWaterSplashEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
	private boolean packedIceMiner$splash(Level level, ParticleOptions particle, double x, double y, double z, double dx, double dy, double dz) {
		return !level.isClientSide() || !Farm.hides((Entity) (Object) this);
	}
}
