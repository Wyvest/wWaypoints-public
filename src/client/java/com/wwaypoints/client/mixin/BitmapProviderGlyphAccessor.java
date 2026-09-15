package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.gui.font.providers.BitmapProvider$Glyph")
public interface BitmapProviderGlyphAccessor {
	@Accessor("scale")
	float wwaypoints$getScale();

	// Minecraft 26.2 moved the image into BitmapProvider.ImageDataHolder.
	// BitmapGlyphImage26 follows that holder for the same exact alpha scan.
	//? if <26.2 {
	@Accessor("image")
	NativeImage wwaypoints$getImage();
	//?}

	@Accessor("offsetX")
	int wwaypoints$getOffsetX();

	@Accessor("offsetY")
	int wwaypoints$getOffsetY();

	@Accessor("width")
	int wwaypoints$getWidth();

	@Accessor("height")
	int wwaypoints$getHeight();

	@Accessor("ascent")
	int wwaypoints$getAscent();
}
