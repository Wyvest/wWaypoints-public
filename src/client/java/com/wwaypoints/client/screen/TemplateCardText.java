package com.wwaypoints.client.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

final class TemplateCardText {
    private TemplateCardText() {}

    static int renameFieldTop(int titleY, int fieldHeight) {
        // Vanilla's bordered EditBox centers an eight-pixel text region.
        return titleY - (fieldHeight - 8) / 2;
    }

    static Component title(Font font, String name, int width) {
        String text = name != null ? name : "Template";
        Component full = Component.literal(text).withStyle(ChatFormatting.BOLD);
        if (font.width(full) <= width) return full;
        while (!text.isEmpty()) {
            Component shortTitle = Component.literal(text + "...").withStyle(ChatFormatting.BOLD);
            if (font.width(shortTitle) <= width) return shortTitle;
            text = text.substring(0, text.offsetByCodePoints(text.length(), -1));
        }
        return Component.empty();
    }
}
