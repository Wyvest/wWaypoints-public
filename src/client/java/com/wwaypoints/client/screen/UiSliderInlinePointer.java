package com.wwaypoints.client.screen;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;

/** An edit-dismissal press owns its whole gesture, including subsequent dragging. */
final class UiSliderInlinePointer {
    private boolean suppressDrag;

    boolean mouseClicked(AbstractWidget widget, MouseButtonEvent event, boolean editing, Runnable commit) {
        if (event == null) return false;
        suppressDrag = editing && event.button() == 0;
        if (!suppressDrag) return false;
        if (!UiSliderUtil.sliderInlineHotspot(widget, event.x(), event.y())) commit.run();
        return true;
    }

    boolean blocksDrag() {
        return suppressDrag;
    }
}
