package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.components.AbstractWidget;

/** Owns the last card's reveal geometry without rebuilding settings or their search index each frame. */
final class SettingsToggleSneakDisclosure {
    private static final String KEY = "toggle-sneak:advanced";
    private final Map<String, ComposerDisclosureState> animation = new HashMap<>();
    private boolean expanded;
    private List<AbstractWidget> widgets = List.of();
    private int closedBottom;
    private int fullBottom;

    boolean expanded() { return expanded; }

    float progress() {
        return SettingsComposerDisclosureModel.progress(animation, KEY, expanded);
    }

    void toggle() {
        expanded = !expanded;
        SettingsComposerDisclosureModel.startAnimation(animation, KEY, expanded);
    }

    void reveal() {
        expanded = true;
        animation.clear();
    }

    void clearLayout() {
        widgets = List.of();
    }

    void capture(SettingsScreen screen, int closedBottom, int firstWidget) {
        this.closedBottom = closedBottom;
        this.fullBottom = screen.rowTexts.stream().mapToInt(row -> row.y + row.boxHeight).max().orElse(closedBottom);
        widgets = screen.children().subList(firstWidget, screen.children().size()).stream()
            .filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).toList();
    }

    boolean ownsLayout(SettingsScreen screen) {
        return screen.page == SettingsScreen.Page.HOPLITE_EXTRAS && !screen.isSearchActive() && !widgets.isEmpty();
    }

    static int revealBottom(int closedBottom, int fullBottom, float progress) {
        return closedBottom + Math.round(Math.max(0, fullBottom - closedBottom) * net.minecraft.util.Mth.clamp(progress, 0.0F, 1.0F));
    }

    int clipBottom(SettingsScreen screen) {
        return revealBottom(closedBottom, fullBottom, progress()) - screen.contentScroll;
    }

    void update(SettingsScreen screen) {
        if (!ownsLayout(screen)) return;
        SettingsComposerDisclosureModel.updateAnimations(true, animation);
        int bottom = revealBottom(closedBottom, fullBottom, progress());
        int cardBottom = bottom + Math.round(8 * progress()) + 1;
        for (int i = 0; i < screen.contentCards.size(); i++) {
            ContentCard card = screen.contentCards.get(i);
            if ("Toggle Sneak".equals(card.title()) && card.bottom() != cardBottom) {
                screen.contentCards.set(i, new ContentCard(card.top(), cardBottom, card.title()));
            }
        }
        screen.contentMaxScroll = Math.max(0, cardBottom - screen.contentBottom);
        screen.contentScroll = UiListViewport.clampPixelScroll(screen.contentScroll, screen.contentMaxScroll);
        SettingsContentRows.applyContentScroll(screen);
        for (AbstractWidget widget : widgets) {
            // Reveal whole controls together so clipped switches cannot accept input or display tooltips.
            WidgetVisibility.set(widget, WidgetVisibility.get(widget) && widget.getY() + widget.getHeight() <= bottom - screen.contentScroll);
            widget.active &= WidgetVisibility.get(widget);
            if (!widget.active && widget.isFocused()) screen.setFocused(null);
        }
    }
}
