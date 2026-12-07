package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

/** A rendered scrollbar and its matching pointer geometry, in menu-local coordinates. */
record UiScrollTrack(int x, int y, int width, int height, int viewport, int content, int minThumb) {
    static UiScrollTrack pixels(int x, int top, int bottom, int contentBottom, int minThumb) {
        int height = bottom - top;
        return new UiScrollTrack(x, top, 2, height, height, contentBottom - top, minThumb);
    }

    private UiListViewport.ScrollbarThumb thumb(double scroll) {
        return height <= 0 ? null : UiListViewport.scrollbarThumb(y, height, viewport, content, scroll, Math.min(minThumb, height));
    }

    double grab(double mouseX, double mouseY, double scroll) {
        if (mouseX < x - 3 || mouseX > x + width + 3 || mouseY < y || mouseY >= y + height) return -1;
        var thumb = thumb(scroll);
        if (thumb == null || thumb.height() == height) return -1;
        return mouseY >= thumb.y() && mouseY < thumb.y() + thumb.height()
            ? mouseY - thumb.y() : thumb.height() / 2.0;
    }

    double scrollAt(double mouseY, double grabOffset) {
        var thumb = thumb(0);
        return thumb == null ? 0 : UiListViewport.scrollForScrollbarThumb(
            mouseY - grabOffset, y, height, thumb.height(), content - viewport);
    }

    void render(GuiGraphics graphics, double scroll, int trackColor, int thumbColor) {
        var thumb = thumb(scroll);
        if (thumb == null) return;
        graphics.fill(x, y, x + width, y + height, trackColor);
        graphics.fill(x, thumb.y(), x + width, thumb.y() + thumb.height(), thumbColor);
    }
}
