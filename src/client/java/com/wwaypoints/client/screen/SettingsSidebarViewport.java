package com.wwaypoints.client.screen;

/** Independent navigation scrolling keeps every destination reachable at large menu sizes. */
final class SettingsSidebarViewport {
    private int offset;
    private int maxScroll;
    private int top;
    private int bottom;
    private String selection = "";

    void layout(SettingsScreen screen) {
        top = screen.panelTop + SettingsTopControlsFactory.HEADER_HEIGHT + 2;
        bottom = screen.panelBottom - 8;
        int end = screen.sidebarRows.isEmpty() ? top : screen.sidebarRows.get(screen.sidebarRows.size() - 1).y + 26;
        maxScroll = Math.max(0, end - bottom);
        offset = Math.max(0, Math.min(offset, maxScroll));
        SettingsExtensions.Entry extension = SettingsExtensions.active(screen);
        String nextSelection = extension != null ? extension.id().toString() : screen.page + ":" + screen.importSubTab;
        if (!nextSelection.equals(selection) && !screen.isSearchActive()) {
            for (SettingsSidebarRow row : screen.sidebarRows) {
                if (extension != null ? row.extension != null && row.extension.id().equals(extension.id())
                    : row.page == SettingsNavigationModel.sidebarOf(screen.page)
                        && (row.page != SettingsScreen.Page.IMPORT || row.subTab == screen.importSubTab)) {
                    if (row.y - offset < top + 18) offset = Math.max(0, row.y - top - 18);
                    if (row.y + row.h - offset > bottom) offset = Math.min(maxScroll, row.y + row.h - bottom);
                    break;
                }
            }
            selection = nextSelection;
        }
        for (SettingsSidebarRow row : screen.sidebarRows) row.y -= offset;
    }

    boolean contains(SettingsScreen screen, double x, double y) {
        return x >= screen.sidebarLeft && x < screen.sidebarRight && y >= top && y < bottom;
    }

    void scroll(SettingsScreen screen, double delta) {
        int next = Math.max(0, Math.min(maxScroll, offset - (int)Math.round(delta * 24)));
        int shift = offset - next;
        offset = next;
        for (SettingsSidebarRow row : screen.sidebarRows) row.y += shift;
        screen.sidebarIndicator.reset();
    }

    boolean rowVisible(SettingsSidebarRow row) {
        return row.y >= top && row.y + row.h <= bottom;
    }

    boolean headingVisible(SettingsSidebarRow row) {
        return row.y - 14 >= top && row.y - 6 <= bottom;
    }

    void begin(SettingsScreen screen, net.minecraft.client.gui.GuiGraphics graphics) {
        graphics.enableScissor(screen.scFloor(screen.sidebarLeft), screen.scFloor(top),
            screen.scCeil(screen.sidebarRight), screen.scCeil(bottom));
    }

    void end(SettingsScreen screen, net.minecraft.client.gui.GuiGraphics graphics) {
        graphics.disableScissor();
        if (maxScroll <= 0) return;
        int height = bottom - top;
        int thumb = Math.max(20, height * height / (height + maxScroll));
        int y = top + (height - thumb) * offset / maxScroll;
        graphics.fill(screen.sidebarRight - 2, y, screen.sidebarRight, y + thumb, 0xFF626773);
    }
}
