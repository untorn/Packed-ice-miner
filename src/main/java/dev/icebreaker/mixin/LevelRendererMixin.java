package dev.icebreaker.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import dev.icebreaker.Farm;
import dev.icebreaker.Freecam;
import dev.icebreaker.Spectate;
import dev.icebreaker.Visuals;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@Inject(method = "renderLevel", at = @At("HEAD"))
	private void packedIceMiner$view(GraphicsResourceAllocator pool, DeltaTracker time, boolean outline, Camera camera, Matrix4f view, Matrix4f projection, Matrix4f culling, GpuBufferSlice fog, Vector4f fogColor, boolean sky, CallbackInfo ci) {
		projection.mul(view, Visuals.WORLD);
	}

	// Farms change redstone, pistons and rails all the time; rebuilding chunks for hidden blocks is wasted, and for the rest it can wait.
	@Inject(method = "blockChanged", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$farmRedraw(BlockGetter level, BlockPos pos, BlockState before, BlockState after, int flags, CallbackInfo ci) {
		if (Farm.skipsRedraw(pos, before, after)) {
			ci.cancel();
		}
	}

	// Like spectators, a freecam inside a solid block turns off cave culling, which would otherwise hide the world.
	@ModifyVariable(method = "cullTerrain", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private boolean packedIceMiner$freecamCulling(boolean spectator) {
		return spectator || Freecam.active() || Spectate.viewing();
	}
}
