package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.authlib.GameProfile;
import dev.icebreaker.Privacy;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerInfo.class)
abstract class PlayerInfoMixin {
	@Shadow
	@Final
	private GameProfile profile;

	// The player, their hand, the player list and other mods' maps all ask here.
	@ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
	private PlayerSkin packedIceMiner$hideSkin(PlayerSkin original) {
		return Privacy.skin(profile.id(), original);
	}
}
