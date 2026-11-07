package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.preset.*;
import com.wwaypoints.client.sharing.*;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import java.util.List;

/** Explicit account inbox; demand reads and pushed invalidations, never a polling timer. */
final class PresetRequestsScreen extends ScaledModalScreen {
    private final PresetSharingService service = new PresetSharingService();
    private final PresetPreviewImages previewImages = new PresetPreviewImages();
    private List<PresetSharingService.Request> requests = List.of();
    private final java.util.Map<String, LabelPreset> previews = new java.util.HashMap<>();
    private long shownRevision = -1;
    private boolean started;
    private boolean busy;
    private boolean refreshFailed;
    private int page;
    private String status = "Loading preset requests…";
    private final Waypoint preview = new Waypoint("preset-request-preview", BlockPos.ZERO, "wWaypoint", 0xFFFFFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL);

    PresetRequestsScreen(Screen parent) { super(parent, Component.literal("Preset requests"), 520, 354, 310); }
    @Override protected void initModal() {
        if (!started) { started = true; refresh(); }
        int rows = visibleRows();
        page = Math.max(0, Math.min(page, Math.max(0, (requests.size() - 1) / rows)));
        int end = Math.min(requests.size(), (page + 1) * rows);
        for (int index = page * rows; index < end; index++) {
            var request = requests.get(index);
            int y = panelY + 62 + (index - page * rows) * 70;
            UiButton decline = new UiButton(panelX + panelWidth - 136, y + 24, 60, 22, Component.literal("Decline"), () -> respond(request, false));
            UiButton accept = new UiButton(panelX + panelWidth - 70, y + 24, 58, 22, Component.literal("Accept"), () -> respond(request, true), true, UiButton.Style.PRIMARY);
            decline.active = !busy;
            accept.active = !busy && previews.containsKey(request.id());
            addModalWidget(decline);
            addModalWidget(accept);
        }
        int bottom = panelY + panelHeight - 30;
        UiButton previous = new UiButton(panelX + padding, bottom, 54, 20, Component.literal("Back"), () -> { page--; init(); });
        previous.active = page > 0 && !busy;
        addModalWidget(previous);
        UiButton next = new UiButton(panelX + padding + 60, bottom, 54, 20, Component.literal("Next"), () -> { page++; init(); });
        next.active = end < requests.size() && !busy;
        addModalWidget(next);
        UiButton refresh = new UiButton(panelX + panelWidth - 166, bottom, 78, 20, Component.literal("Refresh"), this::refresh);
        refresh.active = !busy;
        addModalWidget(refresh);
        addModalWidget(new UiButton(panelX + panelWidth - 82, bottom, 70, 20, Component.literal("Close"), this::closeToParent));
    }
    private int visibleRows() { return Math.max(1, (panelHeight - 108) / 70); }
    private void refresh() {
        if (busy) return;
        busy = true;
        refreshFailed = false;
        shownRevision = PresetSharingService.revision();
        service.inbox().whenComplete((items, error) -> Minecraft.getInstance().execute(() -> {
            busy = false;
            refreshFailed = error != null;
            if (error == null) {
                requests = items;
                previews.clear();
                previewImages.close();
                for (var item : items) {
                    try {
                        LabelPreset preset = SharedPresetSnapshot.preview(item.payload());
                        if (ScreenPopupHost.isActive(this)) previewImages.attach(preset, item.payload());
                        previews.put(item.id(), preset);
                    }
                    catch (Exception invalid) { /* Malformed requests remain safely declineable. */ }
                }
            }
            status = error == null ? items.isEmpty() ? "No pending preset requests." : "Accept adds a safe copy. Your existing presets and settings are kept."
                : PresetSharingService.errorMessage(error);
            init();
        }));
    }
    @Override public void removed() {
        previewImages.close();
        super.removed();
    }
    @Override public void tick() {
        super.tick();
        if (!busy && !refreshFailed && shownRevision != PresetSharingService.revision()) { refresh(); init(); }
    }
    private void respond(PresetSharingService.Request request, boolean accept) {
        if (busy) return;
        busy = true;
        status = accept ? "Saving preset…" : "Declining…";
        init();
        service.respond(request, accept).whenComplete((message, error) -> Minecraft.getInstance().execute(() -> {
            busy = false;
            status = error == null ? message : PresetSharingService.errorMessage(error);
            if (error == null) {
                requests = requests.stream().filter(item -> !item.id().equals(request.id())).toList();
                shownRevision = PresetSharingService.revision();
                com.wwaypoints.WaypointsClient.syncPresetCreateKeybindings();
            }
            init();
        }));
    }
    @Override protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        int textY = panelY + 31;
        for (var line : font.split(Component.literal(status), panelWidth - padding * 2)) {
            graphics.drawString(font, line, panelX + padding, textY, UiTheme.TEXT_MUTED, false);
            textY += font.lineHeight + 1;
        }
        int rows = visibleRows();
        int end = Math.min(requests.size(), (page + 1) * rows);
        for (int index = page * rows; index < end; index++) {
            var item = requests.get(index);
            int y = panelY + 62 + (index - page * rows) * 70;
            graphics.fill(panelX + padding, y, panelX + panelWidth - padding, y + 64, 0x88171B22);
            graphics.drawString(font, font.plainSubstrByWidth(item.sender() + " sent “" + item.name() + "”", panelWidth - padding * 2 - 8), panelX + padding + 5, y + 5, UiTheme.TEXT, false);
            try {
                LabelPreset preset = previews.get(item.id());
                if (preset == null) {
                    graphics.drawString(font, "Invalid or unsupported preset. Decline to remove.", panelX + padding + 5, y + 28, UiTheme.TEXT_MUTED, false);
                    continue;
                }
                LabelPresetPreviewRenderer.render(graphics, preset.composition, preset.globals, preset, preview,
                    panelX + padding + 4, y + 19, panelWidth - padding * 2 - 145, 41, 120);
            } catch (RuntimeException ignored) { }
        }
    }
}
