//? if >=26.4 {
/*package com.wwaypoints.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiGraphicsExtractor.class)
public interface GuiMouseAccessor {
	@Accessor("mouseX") int wwaypoints$mouseX();
	@Accessor("mouseY") int wwaypoints$mouseY();
	@Mutable @Accessor("mouseX") void wwaypoints$setMouseX(int x);
	@Mutable @Accessor("mouseY") void wwaypoints$setMouseY(int y);
}
*///?}
