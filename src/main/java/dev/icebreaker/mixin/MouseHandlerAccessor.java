package dev.icebreaker.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	/** The button held down, in menus too, or null. */
	@Accessor("activeButton")
	MouseButtonInfo packedIceMiner$button();
}
