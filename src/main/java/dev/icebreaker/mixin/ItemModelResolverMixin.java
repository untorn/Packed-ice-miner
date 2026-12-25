package dev.icebreaker.mixin;

import dev.icebreaker.Privacy;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemModelResolver.class)
abstract class ItemModelResolverMixin {
	@ModifyVariable(method = "appendItemLayers", at = @At("HEAD"), argsOnly = true)
	private ItemStack packedIceMiner$hideTrims(ItemStack stack, ItemStackRenderState state, ItemStack original, ItemDisplayContext context, Level level, ItemOwner owner, int seed) {
		return Privacy.armor(stack, owner == null ? null : owner.asLivingEntity());
	}
}
