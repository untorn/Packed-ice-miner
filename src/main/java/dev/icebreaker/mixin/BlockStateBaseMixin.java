package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.icebreaker.Farm;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Both vanilla's and Sodium's chunk builders ask these two, so hidden redstone works with either. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateBaseMixin {
	@ModifyReturnValue(method = "getRenderShape", at = @At("RETURN"))
	private RenderShape packedIceMiner$hide(RenderShape original) {
		return Farm.hides((BlockBehaviour.BlockStateBase) (Object) this) ? RenderShape.INVISIBLE : original;
	}

	// Otherwise the block under a hidden repeater would miss its top face.
	@ModifyReturnValue(method = "getFaceOcclusionShape", at = @At("RETURN"))
	private VoxelShape packedIceMiner$uncover(VoxelShape original) {
		return Farm.hides((BlockBehaviour.BlockStateBase) (Object) this) ? Shapes.empty() : original;
	}
}
