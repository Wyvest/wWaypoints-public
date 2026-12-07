package com.wwaypoints.client.screen;

import net.minecraft.client.input.MouseButtonEvent;

final class SettingsScrollbarInput {
    private enum Area { SIDEBAR, TEMPLATES, PROPERTIES, CONTENT }

    private Area area;
    private double grabOffset;

    boolean click(SettingsScreen screen, MouseButtonEvent event) {
        if (event.button() != 0) return false;
        clear();
        if (!screen.popupLabelEditor && begin(screen, event, Area.SIDEBAR)) return true;
        if (SettingsTemplatesPage.visiblePage(screen)) return begin(screen, event, Area.TEMPLATES);
        if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
            return !SettingsPageRouter.showingEmbeddedPresetLibrary(screen) && begin(screen, event, Area.PROPERTIES);
        }
        return !screen.popupLabelEditor && begin(screen, event, Area.CONTENT);
    }

    private boolean begin(SettingsScreen screen, MouseButtonEvent event, Area candidate) {
        double scroll = switch (candidate) {
            case SIDEBAR -> screen.sidebarViewport.offset();
            case TEMPLATES -> screen.templatesScrollRow;
            case PROPERTIES -> screen.composerPropsScroll;
            case CONTENT -> screen.contentScroll;
        };
        double grab = track(screen, candidate).grab(event.x(), event.y(), scroll);
        if (grab < 0) return false;
        area = candidate;
        grabOffset = grab;
        drag(screen, event);
        return true;
    }

    boolean drag(SettingsScreen screen, MouseButtonEvent event) {
        if (area == null || event.button() != 0) return false;
        double scroll = track(screen, area).scrollAt(event.y(), grabOffset);
        switch (area) {
            case SIDEBAR -> screen.sidebarViewport.scrollTo(screen, (int)Math.round(scroll));
            case TEMPLATES -> SettingsTemplatesPage.scrollTo(screen, (int)Math.round(scroll));
            case CONTENT -> SettingsContentRows.scrollTo(screen, (int)Math.round(scroll));
            case PROPERTIES -> {
                screen.composerPropsScroll = scroll;
                screen.updateComposerPropsScrollPositions();
            }
        }
        return true;
    }

    boolean release(MouseButtonEvent event) {
        if (area == null || event.button() != 0) return false;
        clear();
        return true;
    }

    void clear() { area = null; }

    static UiScrollTrack contentTrack(SettingsScreen screen) {
        return UiScrollTrack.pixels(screen.panelRight - 1, screen.contentTop, screen.contentBottom,
            screen.contentBottom + screen.contentMaxScroll, 18);
    }

    private static UiScrollTrack track(SettingsScreen screen, Area area) {
        return switch (area) {
            case SIDEBAR -> screen.sidebarViewport.scrollTrack(screen);
            case CONTENT -> contentTrack(screen);
            case TEMPLATES -> SettingsTemplatesPage.scrollTrack(screen);
            case PROPERTIES -> UiScrollTrack.pixels(screen.composerPropsPanelX + screen.composerPropsPanelW + 2,
                screen.composerPropsScrollTop, screen.composerPropsScrollBottom, screen.composerPropsScrollContentBottom, 18);
        };
    }
}
