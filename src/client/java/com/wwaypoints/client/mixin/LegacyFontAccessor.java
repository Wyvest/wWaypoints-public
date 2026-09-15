package com.wwaypoints.client.mixin;

//? if <1.20.5 {
/*import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Font.class)
public interface LegacyFontAccessor {
	@Invoker("getFontSet")
	FontSet wwaypoints$getFontSet(Identifier id);
}
*///?}
