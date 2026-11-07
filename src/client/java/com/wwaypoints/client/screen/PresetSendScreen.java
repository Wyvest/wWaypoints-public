package com.wwaypoints.client.screen;

import com.google.gson.JsonObject;
import com.wwaypoints.client.label.preset.*;
import com.wwaypoints.client.sharing.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import com.wwaypoints.client.Waypoint;
import java.util.UUID;

/** Exact-account sending, available independently of world presence. */
final class PresetSendScreen extends ScaledModalScreen {
    private final LabelPreset preset;
    private final PresetSharingService service = new PresetSharingService();
    private final String requestId = UUID.randomUUID().toString();
    private final JsonObject snapshot;
    private String target = "";
    private String frozenTarget;
    private String status = "Send an independent preset copy to an exact Minecraft account.";
    private boolean busy;
    private boolean sent;
    private EditBox recipient;
    private final Waypoint preview = new Waypoint("preset-share-preview", BlockPos.ZERO, "wWaypoint", 0xFFFFFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL);

    PresetSendScreen(Screen parent, LabelPreset preset) {
        super(parent, Component.literal("Share preset"), 480, 270, 250);
        this.preset = preset;
        JsonObject captured = null;
        try { captured = SharedPresetSnapshot.capture(preset); }
        catch (Exception error) { status = error.getMessage(); }
        snapshot = captured;
    }
    @Override protected void initModal() {
        recipient = new OffsetEditBox(font, panelX + padding, panelY + 138, panelWidth - padding * 2, 22,
            Component.literal("Exact Minecraft username"), 2).withUiChrome();
        recipient.setMaxLength(16);
        recipient.setValue(frozenTarget == null ? target : frozenTarget);
        recipient.setResponder(value -> target = value);
        recipient.setEditable(!busy && !sent && frozenTarget == null);
        addModalWidget(recipient);
        UiButton send = new UiButton(panelX + panelWidth - padding - 170, panelY + panelHeight - 30, 88, 20,
            Component.literal(busy ? "Sending…" : sent ? "Sent" : frozenTarget == null ? "Send preset" : "Retry send"), this::send, true, UiButton.Style.PRIMARY);
        send.active = !busy && !sent && snapshot != null;
        addModalWidget(send);
        addModalWidget(new UiButton(panelX + panelWidth - padding - 76, panelY + panelHeight - 30, 76, 20, Component.literal("Close"), this::closeToParent));
    }
    private void send() {
        if (!service.currentAccount()) { status = "Verify Minecraft in Sharing settings first."; return; }
        if (!target.matches("[A-Za-z0-9_]{3,16}")) { status = "Enter an exact Minecraft username."; return; }
        if (frozenTarget == null) frozenTarget = target;
        busy = true;
        status = "Sending…";
        init();
        service.send(requestId, frozenTarget, snapshot.get("name").getAsString(), snapshot).whenComplete((message, error) -> Minecraft.getInstance().execute(() -> {
            busy = false;
            sent = error == null;
            status = error == null ? message : PresetSharingService.errorMessage(error);
            init();
        }));
    }
    @Override protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.drawString(font, font.plainSubstrByWidth(preset.name, panelWidth - 24), panelX + padding, panelY + 34, UiTheme.TEXT, false);
        LabelPresetPreviewRenderer.render(graphics, preset.composition, preset.globals, preset, preview,
            panelX + padding, panelY + 50, panelWidth - padding * 2, 60, 120);
        graphics.drawString(font, "Exact Minecraft username", panelX + padding, panelY + 122, UiTheme.TEXT_MUTED, false);
        int y = panelY + 170;
        for (var line : font.split(Component.literal(status), panelWidth - padding * 2)) {
            graphics.drawString(font, line, panelX + padding, y, UiTheme.TEXT_MUTED, false);
            y += font.lineHeight + 2;
        }
    }
}
