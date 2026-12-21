package dev.icebreaker.mixin;

import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.layouts.LayoutElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSelectionList.class)
abstract class AbstractSelectionListMixin {
	@Inject(method = "renderListBackground", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$background(GuiGraphics g, CallbackInfo ci) {
		if (MenuSkin.active()) ci.cancel();
	}

	@Inject(method = "renderListItems", at = @At("HEAD"))
	private void packedIceMiner$rowsStart(CallbackInfo ci) {
		MenuSkin.inList = true;
	}

	@Inject(method = "renderListItems", at = @At("RETURN"))
	private void packedIceMiner$rowsEnd(CallbackInfo ci) {
		MenuSkin.inList = false;
	}

	@Inject(method = "renderListSeparators", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$separators(GuiGraphics g, CallbackInfo ci) {
		AbstractWidget list = (AbstractWidget) (Object) this;
		if (MenuSkin.separators(g, list.getX(), list.getY(), list.getBottom(), list.getWidth())) ci.cancel();
	}

	@Inject(method = "renderSelection", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$selection(GuiGraphics g, @Coerce LayoutElement entry, int color, CallbackInfo ci) {
		if (MenuSkin.selection(g, entry.getX(), entry.getY(), entry.getWidth(), entry.getHeight(), color == -1)) ci.cancel();
	}
}
