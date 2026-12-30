package dev.icebreaker.mixin;

import dev.icebreaker.OrderDrop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MenuScreens.class)
abstract class MenuScreensMixin {
	@Inject(method = "create", at = @At("HEAD"), cancellable = true)
	private static void packedIceMiner$menuOpened(MenuType<?> type, Minecraft minecraft, int id, Component title, CallbackInfo info) {
		if (OrderDrop.reopened(minecraft, id, title)) info.cancel();
	}
}
