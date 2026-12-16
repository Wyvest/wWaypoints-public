package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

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
        screen.windowSettingsButton = null;
        // The embedded map list has no independent title bar or screen lifecycle.
        if (screen instanceof WaypointMapListPanel) return;
        UiTextureButton close = new UiTextureButton(
            screen.windowLeft + screen.windowWidth - 24, screen.windowTop + 3, 18, 18,
            Component.literal("Close wWaypoints"), () -> CLOSE_ICON, 16, 0, screen::closeScreen
        ).withStrongChrome();
        screen.windowCloseButton = close;
        screen.addWaypointWidget(close);
        if (screen.mapEditorOnly) return;
        UiTextureButton settings = new UiTextureButton(
            close.getX() - 24, close.getY(), 18, 18,
            Component.literal("Settings"), () -> SettingsNavigationModel.sidebarIconFor(SettingsScreen.Page.GENERAL),
            16, 0, () -> {
                WaypointListTickController.flushPendingEdits(screen);
                if (!OneConfigSettingsEntry.openNativeSettings(null)) screen.client().setScreen(new SettingsScreen(screen));
            }
        ).withStrongChrome();
        screen.windowSettingsButton = settings;
        screen.addWaypointWidget(settings);
    }

    static void renderBadge(WaypointListScreen screen, GuiGraphics graphics) {
        var settings = screen.windowSettingsButton;
        int count = com.wwaypoints.client.sharing.PresetInvitations.get().count();
        if (settings == null || !WidgetVisibility.get(settings) || count == 0) return;
        String label = Integer.toString(count);
        int w = Math.max(10, screen.screenFont().width(label) + 4);
        int x = settings.getX() - w + 3;
        int y = settings.getY() - 1;
        graphics.fill(x, y, x + w, y + 11, 0xFFC43D48);
        graphics.drawCenteredString(screen.screenFont(), label, x + w / 2, y + 1, 0xFFFFFFFF);
    }

    static void renderTooltip(WaypointListScreen screen, GuiGraphics graphics,
        int logicalMouseX, int logicalMouseY, int screenMouseX, int screenMouseY) {
        UiTextureButton close = screen.windowCloseButton;
        if (close != null && WidgetVisibility.get(close) && close.isMouseOver(logicalMouseX, logicalMouseY)) {
            // Vanilla positions deferred hover text in screen coordinates after the menu pose is restored.
            GuiCompat.tooltip(graphics, Component.literal("Close wWaypoints"), screenMouseX, screenMouseY);
        }
        UiTextureButton settings = screen.windowSettingsButton;
        if (settings != null && WidgetVisibility.get(settings) && settings.isMouseOver(logicalMouseX, logicalMouseY)) {
            GuiCompat.tooltip(graphics, Component.literal("Settings"), screenMouseX, screenMouseY);
        }
    }
}
