package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.icebreaker.Esp;
import dev.icebreaker.Farm;
import dev.icebreaker.Spectate;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
	@ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
	private boolean packedIceMiner$hidden(boolean original, Entity entity) {
		return original && !Spectate.hides(entity) && !Farm.hides(entity) && !(entity instanceof Display.TextDisplay && Esp.replaces(entity));
	}
}
