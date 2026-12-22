package dev.icebreaker.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.icebreaker.MenuSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.layouts.LayoutElement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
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

	@Inject(method = "renderSelection", at = @At("HEAD"), cancellable = true)
	private void packedIceMiner$selection(GuiGraphics g, @Coerce LayoutElement entry, int color, CallbackInfo ci) {
		if (MenuSkin.selection(g, entry.getX(), entry.getY(), entry.getWidth(), entry.getHeight(), color == -1)) ci.cancel();
	}

	@Shadow
	@Final
	@Mutable
	protected int defaultEntryHeight;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void packedIceMiner$rowHeight(CallbackInfo ci) {
		int height = MenuSkin.rowHeight(this);
		if (height > 0) defaultEntryHeight = height;
	}

	// The row's own drawing is moved together with the mouse it sees, so its tooltips stay under its signs.
	@WrapOperation(method = "renderItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/AbstractSelectionList$Entry;renderContent(Lnet/minecraft/client/gui/GuiGraphics;IIZF)V"))
	private void packedIceMiner$row(@Coerce LayoutElement entry, GuiGraphics g, int mouseX, int mouseY, boolean over, float delta, Operation<Void> original) {
		if (!MenuSkin.startRow(g, entry, over)) {
			original.call(entry, g, mouseX, mouseY, over, delta);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(MenuSkin.ROW_X, MenuSkin.ROW_Y);
		original.call(entry, g, mouseX - MenuSkin.ROW_X, mouseY - MenuSkin.ROW_Y, over, delta);
		g.pose().popMatrix();
		MenuSkin.endRow();
	}
}
