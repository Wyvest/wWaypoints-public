package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.font.GlyphProvider;
import net.minecraft.client.gui.font.FontSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(FontSet.class)
public interface FontSetAccessor {
	//? if >=1.20.5
	@Accessor("activeProviders")
	//? if <1.20.5
	//@Accessor("providers")
	List<GlyphProvider> wwaypoints$getActiveProviders();
}
