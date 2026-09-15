package com.wwaypoints.render;

import com.wwaypoints.client.WaypointIconAlphaRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** Low-level GUI drawing operations shared by legacy and composed labels. */
final class WaypointLabelGraphics {
	private WaypointLabelGraphics() {
	}

	static void renderItemWithAlpha(GuiGraphics graphics, Minecraft minecraft, ItemStack item, int x, int y, int alpha) {
		if (graphics == null || item == null || item.isEmpty() || alpha <= 0) return;
        //? if <1.21.6 {
        /*LegacyItemAlphaRenderer.render(graphics, minecraft, item, x, y, alpha);
        *///?} else {
        WaypointIconAlphaRegistry.renderWithAlpha(alpha, () -> graphics.renderItem(item, x, y));
        //?}
	}

	static void drawString(
		GuiGraphics graphics, Font font, String text, int x, int y, int argb, int shadowArgb
	) {
		if (text == null || text.isEmpty()) return;
		if (visibleTextColor(shadowArgb)) graphics.drawString(font, text, x + 1, y + 1, shadowArgb, false);
		if (visibleTextColor(argb)) graphics.drawString(font, text, x, y, argb, false);
	}

    static boolean visibleTextColor(int argb) {
        // Old Font.adjustColor treats 0..3 alpha as unspecified and turns it opaque.
        // These values are already below vanilla's 0.1 text shader cutoff; 4..25 go through
        // unchanged and the shader discards them. Shadow is a separate explicit draw with native shadow=false.
        //? if <1.21.6 {
        /*return (argb >>> 24) > 3;
        *///?} else {
        return (argb >>> 24) > 0;
        //?}
    }

	static void blitNearest(
		GuiGraphics graphics, Minecraft minecraft, Identifier texture, int x, int y,
		int width, int height, int argb
	) {
		if (graphics == null || texture == null) return;
		com.wwaypoints.client.compat.GuiCompat.blit(graphics, texture, x, y, 0.0F, 0.0F,
			width, height, width, height, argb);
	}

	static void drawCenteredStringScaled(
		GuiGraphics graphics, Font font, String text, int centerX, int centerY,
		int argb, int shadowArgb, float scale
	) {
		if (text == null || text.isEmpty()) return;
		float safeScale = Mth.clamp(scale, 0.01F, 20.0F);
		boolean shadow = ((shadowArgb >>> 24) & 0xFF) != 0;
		TextInkBounds ink = TextInkMetrics.measureTextInkBounds(font, text, shadow);
		int x = Math.round(centerX - ink.width() * safeScale / 2.0F);
		int y = Math.round(centerY - ink.height() * safeScale / 2.0F);
		if (safeScale >= 0.999F && safeScale <= 1.001F) {
			drawString(graphics, font, text, x - ink.left, y - ink.top, argb, shadowArgb);
			return;
		}
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(x, y);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(safeScale, safeScale);
		drawString(graphics, font, text, -ink.left, -ink.top, argb, shadowArgb);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}
}
