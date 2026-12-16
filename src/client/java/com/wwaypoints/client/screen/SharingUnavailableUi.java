package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.sharing.SharingAvailability;
import java.net.URI;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Persistent presentation of a retired release, independent of optional notifications. */
final class SharingUnavailableUi {
    private static final int BODY_INSET = 16;
    static final String LOCAL_FEATURES = "Your local waypoints and settings are still available.";
    private static final URI UPDATE_URI = URI.create("https://modrinth.com/mod/wwaypoints/versions");

    private SharingUnavailableUi() { }

    /** A blocked view has no roster/editor to fit; retaining its normal minimum needlessly shrinks the text. */
    static int minimumHeight(int supportedHeight) { return SharingAvailability.blocked() ? 280 : supportedHeight; }

    static void openUpdate() { Util.getPlatform().openUri(UPDATE_URI); }

    static int settings(SettingsScreen screen, int y, int buttonHeight, int gap) {
        y = SettingsContentRows.addHeader(screen, y, SharingAvailability.title());
        UiButton update = SharingAvailability.updateAvailable()
            ? new UiButton(0, 0, 10, buttonHeight, Component.literal("Get update"), SharingUnavailableUi::openUpdate) : null;
        y = SettingsContentRows.addSettingRow(screen, y, buttonHeight, gap,
            "Sharing is unavailable", SharingAvailability.detail() + " " + LOCAL_FEATURES, update);
        return SettingsContentRows.addHeader(screen, y + 12, "Sharing preferences");
    }

    static boolean buildIfBlocked(ScaledModalScreen screen, String action, String context) {
        screen.watchSharingAvailability = true;
        if (!SharingAvailability.outdated()) return false;
        screen.sharingUnavailable = true;
        screen.sharingUnavailableContext = context;
        UiDropdown.closeAnyMenu();
        screen.setFocused(null);
        int bodyBottom = bodyBottom(screen.panelWidth - (screen.padding + BODY_INSET) * 2, context);
        screen.panelHeight = Math.min(screen.height - 24, bodyBottom + (SharingAvailability.updateAvailable() ? 86 : 46));
        screen.panelY = (screen.height - screen.panelHeight) / 2;
        int footer = screen.panelY + screen.panelHeight - screen.padding - 24;
        int x = screen.panelX + screen.padding + BODY_INSET;
        int width = screen.panelWidth - (screen.padding + BODY_INSET) * 2;
        screen.addModalWidget(UiDialogClose.button(screen.panelX + screen.panelWidth, screen.panelY,
            ScaledModalScreen.PANEL_HEADER_HEIGHT, screen::closeToParent));
        screen.addModalWidget(new UiButton(x, footer, 70, 24, Component.literal("Close"), screen::closeToParent));
        if (action != null) {
            UiButton blocked = new UiButton(x + width - 116, footer, 116, 24,
                Component.literal(action), () -> {}).withSharingGate();
            blocked.active = false;
            screen.addModalWidget(blocked);
        }
        if (SharingAvailability.updateAvailable()) screen.addModalWidget(new UiButton(x, screen.panelY + bodyBottom + 16, 116, 24,
            Component.literal("Get update"), SharingUnavailableUi::openUpdate));
        return true;
    }

    private static int bodyBottom(int width, String context) {
        var font = Minecraft.getInstance().font;
        return 44 + 22 + font.split(Component.literal(SharingAvailability.detail()), width).size() * (font.lineHeight + 3)
            + (context == null || context.isBlank() ? 0 : 10 + font.split(Component.literal(context), width).size() * (font.lineHeight + 3))
            + 10 + font.split(Component.literal(LOCAL_FEATURES), width).size() * (font.lineHeight + 3);
    }

    static boolean renderIfBlocked(ScaledModalScreen screen, GuiGraphics graphics) {
        if (!SharingAvailability.outdated()) return false;
        var font = Minecraft.getInstance().font;
        int x = screen.panelX + screen.padding + BODY_INSET;
        int y = screen.panelY + 44;
        int width = screen.panelWidth - (screen.padding + BODY_INSET) * 2;
        graphics.drawString(font, SharingAvailability.title(), x, y, UiTheme.TEXT, false);
        y += 22;
        for (var line : font.split(Component.literal(SharingAvailability.detail()), width)) {
            graphics.drawString(font, line, x, y, UiTheme.TEXT_MUTED, false);
            y += font.lineHeight + 3;
        }
        if (screen.sharingUnavailableContext != null && !screen.sharingUnavailableContext.isBlank()) {
            y += 10;
            for (var line : font.split(Component.literal(screen.sharingUnavailableContext), width)) {
                graphics.drawString(font, line, x, y, UiTheme.TEXT_MUTED, false);
                y += font.lineHeight + 3;
            }
        }
        y += 10;
        for (var line : font.split(Component.literal(LOCAL_FEATURES), width)) {
            graphics.drawString(font, line, x, y, UiTheme.TEXT_SUBTLE, false);
            y += font.lineHeight + 3;
        }
        return true;
    }

    /** Hit-test logical widgets, then queue the vanilla tooltip after restoring the pose. */
    static boolean renderButtonHint(Iterable<?> children, GuiGraphics graphics, int hoverX, int hoverY, int screenX, int screenY) {
        if (!SharingAvailability.outdated()) return false;
        for (Object child : children) {
            if (child instanceof net.minecraft.client.gui.components.AbstractWidget button && sharingBlocked(button)
                && contains(button, hoverX, hoverY)) {
                GuiCompat.tooltip(graphics, Minecraft.getInstance().font, List.of(Component.literal(SharingAvailability.hint())), screenX, screenY);
                return true;
            }
        }
        return false;
    }

    static boolean sharingBlocked(net.minecraft.client.gui.components.AbstractWidget widget) {
        return widget instanceof UiButton button && button.sharingBlocked()
            || widget instanceof PresetActionButton preset && preset.sharingBlocked();
    }

    /** Vanilla hover testing excludes inactive widgets; retired actions still explain why they are disabled. */
    static boolean contains(net.minecraft.client.gui.components.AbstractWidget widget, double x, double y) {
        return WidgetVisibility.get(widget) && x >= widget.getX() && x < widget.getX() + widget.getWidth()
            && y >= widget.getY() && y < widget.getY() + widget.getHeight();
    }
}
