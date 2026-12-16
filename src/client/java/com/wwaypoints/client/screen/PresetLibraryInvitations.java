package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.label.preset.SharedPresetSnapshot;
import com.wwaypoints.client.sharing.PresetInvitations;
import com.wwaypoints.client.sharing.PresetSharingService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.List;

/** Inline, temporary deliveries belong alongside the presets they create. */
final class PresetLibraryInvitations {
    private final PresetLibraryScreen screen;
    private List<PresetSharingService.Request> items = List.of();
    private long revision = -1;
    private int index;
    private final java.util.Set<String> validIds = new java.util.HashSet<>();
    private final java.util.List<UiButton> actions = new java.util.ArrayList<>();

    PresetLibraryInvitations(PresetLibraryScreen screen) { this.screen = screen; }

    void refresh() {
        items = PresetInvitations.get().snapshot();
        validIds.clear();
        actions.clear();
        for (var item : items) if (valid(item)) validIds.add(item.id());
        revision = PresetInvitations.get().revision();
        index = Math.min(index, Math.max(0, items.size() - 1));
    }

    int height() { return items.isEmpty() ? 0 : 88; }

    void tick() {
        if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) {
            boolean hadItems = !items.isEmpty();
            for (var action : actions) { action.active = false; WidgetVisibility.set(action, false); }
            items = List.of();
            validIds.clear();
            if (hadItems && screen != null && !screen.hasOpenModal()
                && screen.editingPresetId == null && screen.draggingPresetId == null) screen.init();
            return;
        }
        if (!items.isEmpty() && PresetInvitations.get().remainingSeconds(items.get(index).id()) == 0) {
            // Avoid resetting another editor's draft just to remove an expired invitation.
            for (var action : actions) { action.active = false; WidgetVisibility.set(action, false); }
        }
        if (revision != PresetInvitations.get().revision() && !screen.hasOpenModal()
            && screen.editingPresetId == null && screen.draggingPresetId == null) screen.init();
    }

    void init() {
        if (items.isEmpty()) return;
        var item = items.get(index);
        boolean busy = PresetInvitations.get().isResponding(item.id());
        int x = screen.panelX + PresetLibraryScreen.PAD;
        int y = screen.myPresetRowsTop() - height();
        int width = screen.panelW - PresetLibraryScreen.PAD * 2;
        screen.addLibraryWidget(new RenderCallbackWidget(x, y, width, height(),
            (graphics, mouseX, mouseY, delta) -> render(graphics, item, x, y, width)));
        int right = x + width - 8;
        UiButton accept = new UiButton(right - 80, y + 53, 80, 22, Component.literal("Add preset"),
            () -> respond(item, true), true, UiButton.Style.PRIMARY).withSharingGate();
        accept.active = !busy && validIds.contains(item.id());
        actions.add(accept);
        screen.addLibraryWidget(accept);
        UiButton decline = new UiButton(right - 150, y + 53, 64, 22, Component.literal("Decline"), () -> respond(item, false)).withSharingGate();
        decline.active = !busy;
        actions.add(decline);
        screen.addLibraryWidget(decline);
        if (items.size() > 1) {
            UiButton next = new UiButton(x + 8, y + 53, 64, 22, Component.literal("Next"), () -> {
                index = (index + 1) % items.size();
                screen.init();
            });
            next.active = !busy;
            actions.add(next);
            screen.addLibraryWidget(next);
        }
    }

    private void render(GuiGraphics graphics, PresetSharingService.Request item, int x, int y, int width) {
        if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
        if (PresetInvitations.get().remainingSeconds(item.id()) == 0) return;
        graphics.fill(x, y, x + width, y + 81, 0xFF192B35);
        com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, 81, 0xFF426F85);
        var font = screen.uiFont();
        String count = items.size() > 1 ? " (" + (index + 1) + "/" + items.size() + ")" : "";
        String title = "Preset invitation" + count + " · " + PresetInvitations.get().remainingSeconds(item.id()) + "s left";
        graphics.drawString(font, UiRenderUtil.ellipsize(font, title, width - 16), x + 8, y + 7, 0xFF8ED6F0, false);
        graphics.drawString(font, UiRenderUtil.ellipsize(font, item.sender() + " sent “" + item.name() + "”", width - 16),
            x + 8, y + 22, UiTheme.TEXT, false);
        String hint = PresetInvitations.get().isResponding(item.id()) ? "Saving your response…" : validIds.contains(item.id())
            ? "Adds a copy. Your current setup stays." : "Unsupported preset. You can decline it.";
        graphics.drawString(font, UiRenderUtil.ellipsize(font, hint, width - 16), x + 8, y + 37, UiTheme.TEXT_MUTED, false);
    }

    private static boolean valid(PresetSharingService.Request item) {
        try { SharedPresetSnapshot.preview(item.payload()); return true; }
        catch (RuntimeException invalid) { return false; }
    }

    private void respond(PresetSharingService.Request item, boolean accept) {
        if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
        if (PresetInvitations.get().isResponding(item.id())) return;
        var response = PresetInvitations.get().respond(item, accept);
        screen.init();
        response.whenComplete((message, error) -> Minecraft.getInstance().execute(() -> {
            screen.setStatus(error == null ? message : PresetSharingService.errorMessage(error),
                error == null ? UiTheme.TEXT : 0xFFFF9292);
            if (error == null) WaypointsClient.syncPresetCreateKeybindings();
            screen.init();
        }));
    }
}
