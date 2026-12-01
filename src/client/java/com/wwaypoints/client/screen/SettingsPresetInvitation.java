package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatAbstractWidget;
import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.sharing.PresetInvitations;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A fixed, non-modal route from every ordinary settings page to incoming presets. */
final class SettingsPresetInvitation extends CompatAbstractWidget {
    private final SettingsScreen screen;

    private SettingsPresetInvitation(SettingsScreen screen, int y) {
        super(screen.panelLeft + 8, y, screen.panelWidth - 16, 32,
            Component.literal("Preset invitation. Open wWaypoints presets to review."));
        this.screen = screen;
    }

    static void add(SettingsScreen screen) {
        screen.presetInvitationCount = PresetInvitations.get().count();
        if (screen.presetInvitationCount == 0 || screen.popupLabelEditor
            || SettingsPageRouter.showingEmbeddedPresetLibrary(screen)) return;
        var invitation = new SettingsPresetInvitation(screen, screen.contentTop);
        screen.addSettingsWidget(invitation);
        screen.fixedWidgets.add(invitation);
        screen.contentTop += 38;
    }

    static void tick(SettingsScreen screen) {
        if (!screen.popupLabelEditor && screen.presetInvitationCount != PresetInvitations.get().count()) screen.init();
    }

    private void open() {
        screen.searchState.updateQuery("", 0);
        screen.page = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
        screen.forceComposerStylist = false;
        screen.contentScroll = 0;
        screen.init();
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event != null && event.button() == 0 && isMouseOver(event.x(), event.y())) { open(); return true; }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (UiKeyActivation.canActivate(this, event)) { open(); return true; }
        return super.keyPressed(event);
    }

    @Override public void renderWidget(GuiGraphics graphics, int mx, int my, float delta) {
        var items = PresetInvitations.get().snapshot();
        if (items.isEmpty()) return;
        var first = items.get(0);
        var font = screen.screenFont();
        graphics.fill(getX(), getY(), getX() + width, getY() + height, isHoveredOrFocused() ? 0xFF26394A : 0xFF1A2936);
        GuiCompat.renderOutline(graphics, getX(), getY(), width, height, 0xFF527FA1);
        String title = items.size() == 1 ? first.sender() + " sent you a preset" : items.size() + " preset invitations";
        graphics.drawString(font, font.plainSubstrByWidth(title, width - 16), getX() + 8, getY() + 5, UiTheme.text(), false);
        String detail = "Review in wWaypoints presets  ·  " + PresetInvitations.get().remainingSeconds(first.id()) + "s left";
        graphics.drawString(font, font.plainSubstrByWidth(detail, width - 16), getX() + 8, getY() + 18, 0xFFAACDE6, false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getMessage());
    }
}
