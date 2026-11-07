package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Fixed title-bar actions shared by the normal waypoint window and standalone editors. */
final class WaypointListWindowControls {
    private static final Identifier CLOSE_ICON = CompatId.of("wwaypoints", "textures/gui/icons/world_map_close.png");

    private WaypointListWindowControls() { }

    static void addCloseButton(WaypointListScreen screen) {
        screen.windowCloseButton = null;
        // The embedded map list has no independent title bar or screen lifecycle.
        if (screen instanceof WaypointMapListPanel) return;
        UiTextureButton close = new UiTextureButton(
            screen.windowLeft + screen.windowWidth - 24, screen.windowTop + 3, 18, 18,
            Component.literal("Close wWaypoints"), () -> CLOSE_ICON, 16, 0, screen::closeScreen
        ).withStrongChrome();
        screen.windowCloseButton = close;
        screen.addWaypointWidget(close);
    }

    static void renderTooltip(WaypointListScreen screen, GuiGraphics graphics,
        int logicalMouseX, int logicalMouseY, int screenMouseX, int screenMouseY) {
        UiTextureButton close = screen.windowCloseButton;
        if (close != null && close.visible && close.isMouseOver(logicalMouseX, logicalMouseY)) {
            // Vanilla positions deferred hover text in screen coordinates after the menu pose is restored.
            GuiCompat.tooltip(graphics, Component.literal("Close wWaypoints"), screenMouseX, screenMouseY);
        }
    }
}
