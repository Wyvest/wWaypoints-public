//? if <1.21.2 {
/*package com.wwaypoints.client.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

// Old GuiGraphics raw texture blits do not enable alpha blending themselves.
final class LegacyGuiTextureBlit {
    private LegacyGuiTextureBlit() {}

    static void draw(GuiGraphics graphics, Identifier texture, int x, int y, float u, float v,
        int width, int height, int sourceWidth, int sourceHeight, int textureWidth, int textureHeight, int argb) {
        graphics.flush();
        boolean blending = GL11.glIsEnabled(GL11.GL_BLEND);
        int sourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int destRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int destAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        float[] previous = RenderSystem.getShaderColor().clone();
        try {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(((argb >>> 16) & 255) / 255F, ((argb >>> 8) & 255) / 255F,
                (argb & 255) / 255F, ((argb >>> 24) & 255) / 255F);
            graphics.blit(texture, x, y, width, height, u, v, sourceWidth, sourceHeight, textureWidth, textureHeight);
        } finally {
            RenderSystem.setShaderColor(previous[0], previous[1], previous[2], previous[3]);
            RenderSystem.blendFuncSeparate(sourceRgb, destRgb, sourceAlpha, destAlpha);
            if (!blending) RenderSystem.disableBlend();
        }
    }
}
*///?}
