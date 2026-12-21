package dev.icebreaker.mixin;

import dev.icebreaker.Freecam;
import dev.icebreaker.Spectate;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	// Like spectators, a freecam inside a solid block turns off cave culling, which would otherwise hide the world.
	@ModifyVariable(method = "cullTerrain", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private boolean packedIceMiner$freecamCulling(boolean spectator) {
		return spectator || Freecam.active() || Spectate.viewing();
	}
}
