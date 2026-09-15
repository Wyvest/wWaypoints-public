//? if >=26.2 {
/*package com.wwaypoints.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

final class BitmapGlyphImage26CompatibilityTest {
    @Test
    void nativeUnobfuscatedGlyphStillExposesItsOriginalPixelImage() throws Exception {
        Class<?> glyph = Class.forName("net.minecraft.client.gui.font.providers.BitmapProvider$Glyph", false, getClass().getClassLoader());
        var holder = glyph.getDeclaredField("imageData");
        assertTrue(holder.trySetAccessible());
        var image = holder.getType().getDeclaredField("image");
        assertEquals(com.mojang.blaze3d.platform.NativeImage.class, image.getType());
        assertTrue(image.trySetAccessible());
    }
}
*///?}
