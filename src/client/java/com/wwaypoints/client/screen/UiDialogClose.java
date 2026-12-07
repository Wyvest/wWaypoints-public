package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Shared title-bar close control for both widget-backed and inline modals. */
final class UiDialogClose {
    private static final int SIZE = 18;
    private static final int RIGHT = 6;

    private UiDialogClose() {}

    static UiTextureButton button(int right, int top, int headerHeight, Runnable close) {
        return new UiTextureButton(right - RIGHT - SIZE, top + (headerHeight - SIZE) / 2, SIZE, SIZE,
            Component.literal("Close dialog"), SettingsTopControlsFactory::closeIcon, 16, 0, close).withStrongChrome();
    }

    static boolean contains(int right, int top, int headerHeight, double mouseX, double mouseY) {
        return UiListViewport.contains(mouseX, mouseY, right - RIGHT - SIZE, top + (headerHeight - SIZE) / 2, SIZE, SIZE);
    }

    static void render(GuiGraphics graphics, int right, int top, int headerHeight, int mouseX, int mouseY) {
        int x = right - RIGHT - SIZE;
        int y = top + (headerHeight - SIZE) / 2;
        boolean hovered = contains(right, top, headerHeight, mouseX, mouseY);
        graphics.fill(x, y, x + SIZE, y + SIZE, hovered ? 0x8A404040 : 0x70303030);
        com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, SIZE, SIZE,
            hovered ? 0x70FFFFFF : 0x45FFFFFF);
        WaypointListRenderUtil.blitTintedScaledIcon(graphics, SettingsTopControlsFactory.closeIcon(),
            x + 1, y + 1, 16, 16, 16, hovered ? UiTheme.TEXT : 0xFF8A93A0);
    }
}
