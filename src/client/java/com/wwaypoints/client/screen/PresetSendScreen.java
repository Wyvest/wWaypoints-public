package com.wwaypoints.client.screen;

import com.google.gson.JsonObject;
import com.wwaypoints.client.compat.GuiCompat;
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
    private String status = "";
    private boolean busy;
    private boolean sent;
    private boolean failed;
    private EditBox recipient;
    private UiButton sendButton;
    private long editedAt;
    private String skinName = "";
    private final Waypoint preview = new Waypoint("preset-share-preview", BlockPos.ZERO, "wWaypoint", 0xFFFFFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL);

    PresetSendScreen(Screen parent, LabelPreset preset) {
        super(parent, Component.literal("Send preset"), 420, 318, 318);
        this.preset = preset;
        padding = 16;
        JsonObject captured = null;
        try { captured = SharedPresetSnapshot.capture(preset); }
        catch (Exception error) { status = PresetSharingService.errorMessage(error); failed = true; }
        snapshot = captured;
    }

    @Override protected int modalPanelBackground() { return UiTheme.POPUP_PANEL_BG; }
    @Override protected int modalHeaderBackground() { return UiTheme.POPUP_HEADER_BG; }

    @Override protected int minimumLayoutWidth() { return 444; }
    @Override protected int minimumLayoutHeight() { return 342; }

    @Override protected void initModal() {
        UiTextureButton close = UiDialogClose.button(panelX + panelWidth, panelY, PANEL_HEADER_HEIGHT, this::closeToParent);
        close.active = !busy;
        addModalWidget(close);
        recipient = new OffsetEditBox(font, panelX + padding + 44, panelY + 160,
            panelWidth - padding * 2 - 44, 32, Component.literal("Minecraft username"), 0)
            .withUiChrome(10, 10).withCompactChrome();
        recipient.setMaxLength(16);
        recipient.setValue(frozenTarget == null ? target : frozenTarget);
        recipient.setSuggestion(target.isEmpty() ? "Minecraft username" : null);
        recipient.setResponder(value -> {
            target = value;
            recipient.setSuggestion(value.isEmpty() ? "Minecraft username" : null);
            editedAt = System.nanoTime();
            skinName = "";
            if (snapshot != null) { status = ""; failed = false; }
            updateSendButton();
        });
        recipient.setEditable(!busy && !sent && frozenTarget == null);
        addModalWidget(recipient);
        sendButton = addModalWidget(new UiButton(panelX + panelWidth - padding - 108, panelY + panelHeight - 36, 108, 22,
            Component.literal(busy ? "Sending…" : sent ? "Sent" : frozenTarget == null ? "Send preset" : "Retry send"),
            this::send, true, UiButton.Style.PRIMARY).withSharingGate());
        updateSendButton();
        UiButton cancel = addModalWidget(new UiButton(panelX + padding, panelY + panelHeight - 36, 76, 22,
            Component.literal(sent ? "Done" : "Cancel"), this::closeToParent));
        cancel.active = !busy;
        if (!busy && !sent && frozenTarget == null) setInitialFocus(recipient);
    }

    private boolean validTarget() { return target.matches("[A-Za-z0-9_]{3,16}"); }

    static String blockedStatus() { return SharingAvailability.detail() + " Your local preset is unchanged."; }

    private void updateSendButton() {
        if (sendButton != null) sendButton.active = !SharingAvailability.outdated() && !busy && !sent && snapshot != null && validTarget() && service.currentAccount();
    }

    private void send() {
        if (SharingAvailability.outdated()) return;
        if (busy || sent || snapshot == null || !validTarget()) return;
        if (!service.currentAccount()) { status = "Verify Minecraft in Sharing settings, then reopen this menu."; failed = true; return; }
        if (frozenTarget == null) frozenTarget = target;
        busy = true;
        failed = false;
        status = "Sending preset to " + frozenTarget + "…";
        init();
        service.send(requestId, frozenTarget, snapshot.get("name").getAsString(), snapshot).whenComplete((message, error) -> Minecraft.getInstance().execute(() -> {
            busy = false;
            sent = error == null;
            failed = error != null;
            status = error == null ? message : PresetSharingService.errorMessage(error);
            if (ScreenPopupHost.isActive(this)) init();
        }));
    }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (busy && event != null && event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) return true;
        return super.keyPressed(event);
    }

    @Override protected boolean submitOnEnter() { return recipient != null && recipient.isFocused(); }
    @Override protected void submitModal() { if (sendButton != null && sendButton.active) send(); }

    @Override protected void renderModalHeaderTitle(GuiGraphics graphics) {
        graphics.drawString(font, title, panelX + padding, panelY + 8, UiTheme.TEXT, false);
    }

    @Override protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        int x = panelX + padding;
        int w = panelWidth - padding * 2;
        graphics.fill(x, panelY + 38, x + w, panelY + 130, UiTheme.COMMAND_BG);
        GuiCompat.renderOutline(graphics, x, panelY + 38, w, 92, UiTheme.PANEL_BORDER);
        graphics.drawString(font, UiRenderUtil.ellipsize(font, preset.name, w - 24), x + 12, panelY + 48, UiTheme.TEXT, false);
        LabelPresetPreviewRenderer.renderDetail(graphics, preset.composition, preset.globals, preset, preview,
            x + 12, panelY + 66, w - 24, 54, 120);
        graphics.drawString(font, "Minecraft username", x, panelY + 144, UiTheme.TEXT, false);
        graphics.fill(x, panelY + 160, x + 32, panelY + 192, UiTheme.INPUT_BG);
        if (validTarget() && (SharePlayerFace.cached(target) || System.nanoTime() - editedAt >= 200_000_000L)) skinName = target;
        if (!skinName.isEmpty()) {
            SharePlayerFace.render(graphics, skinName, x, panelY + 160, 32);
        } else {
            graphics.drawCenteredString(font, "?", x + 16, panelY + 172, UiTheme.TEXT_SUBTLE);
        }
        String hint = target.isEmpty() ? "Their player skin appears here as you type."
            : !validTarget() ? "Use 3–16 letters, numbers or underscores."
            : "Skin preview only; check the exact username.";
        graphics.drawString(font, hint, x, panelY + 202, UiTheme.TEXT_SUBTLE, false);
        String message = SharingAvailability.outdated() ? blockedStatus() : status;
        if (message.isEmpty()) message = !service.currentAccount()
            ? "Verify Minecraft in Sharing settings, then reopen this menu."
            : "They receive an invitation to save their own copy. Your preset stays unchanged.";
        ImportUiChrome.paragraph(graphics, font, message, x, panelY + 226, w,
            SharingAvailability.outdated() || failed ? 0xFFE8AD9F : sent ? 0xFF9ED4B3 : UiTheme.TEXT_MUTED);
        graphics.hLine(x, x + w - 1, panelY + panelHeight - 48, UiTheme.PANEL_BORDER);
        updateSendButton();
    }
}
