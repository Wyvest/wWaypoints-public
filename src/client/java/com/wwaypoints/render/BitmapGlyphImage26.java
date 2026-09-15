//? if >=26.2 {
/*package com.wwaypoints.render;

import com.mojang.blaze3d.platform.NativeImage;
import java.lang.reflect.Field;

// 26.2 is unobfuscated: the bitmap image moved behind a package-private holder.
// Cache the two native fields without retaining glyphs or images across font reloads.
final class BitmapGlyphImage26 {
    private static volatile Field imageDataField;
    private static volatile Field imageField;

    private BitmapGlyphImage26() {}

    static NativeImage image(Object glyph) {
        try {
            Field holderField = imageDataField;
            if (holderField == null) {
                holderField = glyph.getClass().getDeclaredField("imageData");
                holderField.setAccessible(true);
                imageDataField = holderField;
            }
            Object holder = holderField.get(glyph);
            Field pixelsField = imageField;
            if (pixelsField == null) {
                pixelsField = holder.getClass().getDeclaredField("image");
                pixelsField.setAccessible(true);
                imageField = pixelsField;
            }
            return (NativeImage) pixelsField.get(holder);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to access the native bitmap glyph image", exception);
        }
    }
}
*///?}
