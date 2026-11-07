package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import com.wwaypoints.client.compat.GuiCompat;

/** Shared native-size icon and text centering for command-style controls. */
final class UiActionContent {
    private UiActionContent() {}
    static void render(GuiGraphics g, int x, int y, int w, int h, Component message,
                       Identifier icon, boolean iconOnly, int color, int iconTint) {
        var font = Minecraft.getInstance().font;
        String label = iconOnly || message == null ? "" : message.getString();
        int iconWidth = icon == null ? 0 : 16;
        int gap = iconWidth > 0 && !label.isEmpty() ? 6 : 0;
        int maxText = Math.max(0, w - 12 - iconWidth - gap);
        if (font.width(label) > maxText) {
            label = maxText > font.width("...")
                ? font.plainSubstrByWidth(label, maxText - font.width("...")) + "..." : "";
        }
        gap = iconWidth > 0 && !label.isEmpty() ? 6 : 0;
        int left = x + (w - iconWidth - gap - font.width(label)) / 2;
        if (icon != null) GuiCompat.blit(g, icon, left, y + (h - 16) / 2, 0, 0, 16, 16, 16, 16, iconTint);
        if (!label.isEmpty()) g.drawString(font, Component.literal(label), left + iconWidth + gap,
            y + (h - font.lineHeight) / 2, color, false);
    }
}
