package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatAbstractWidget;
import com.wwaypoints.client.sharing.SharingAuthService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Connected accounts use a compact identity surface instead of an acquisition banner. */
final class SettingsSharingAccountHeader extends CompatAbstractWidget {
    private final SharingAuthService.Snapshot account;
    private final Font font;
    private final String username;
    private final String feedback;
    private final boolean narrow;

    private SettingsSharingAccountHeader(SettingsScreen screen, int y, SharingAuthService.Snapshot account) {
        super(screen.panelLeft() + 8, y, screen.panelWidth() - 16, 1, Component.literal("Sharing account"));
        this.account = account;
        font = screen.screenFont();
        username = account.minecraftUsername().isBlank() ? Minecraft.getInstance().getUser().getName() : account.minecraftUsername();
        narrow = getWidth() < 580;
        feedback = account.status() == SharingAuthService.Status.SIGNED_IN ? "" : account.message();
        int extra = feedback.isBlank() ? 0 : 8 + font.split(Component.literal(feedback), getWidth() - 24).size() * 12;
        CompatWidget.setHeight(this, (narrow ? 96 : 72) + extra);
        active = false;
    }

    static int add(SettingsScreen screen, int y, int gap, SharingAuthService.Snapshot account,
        Runnable manage, Runnable signOut) {
        var header = new SettingsSharingAccountHeader(screen, y, account);
        screen.addSettingsWidget(header);
        int actionY = y + (header.narrow ? 60 : 24);
        int actionW = header.narrow ? (header.getWidth() - 32) / 2 : 76;
        int actionX = header.narrow ? header.getX() + 12 : header.getX() + header.getWidth() - 12 - (actionW * 2 + 8);
        boolean preview = com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreviewActive();
        UiButton plan = new UiButton(actionX, actionY, actionW, 24, Component.literal(account.paid() ? "Manage plan" : "View plans"), manage);
        screen.addSettingsWidget(plan);
        UiButton exit = new UiButton(actionX + actionW + 8, actionY, actionW, 24,
            Component.literal("Sign out"), signOut, false, UiButton.Style.DANGER);
        exit.active = !preview && account.status() == SharingAuthService.Status.SIGNED_IN;
        screen.addSettingsWidget(exit);
        return SettingsContentRows.addHeader(screen, y + header.getHeight() + gap + 12, "Sharing preferences");
    }

    @Override public void renderWidget(GuiGraphics graphics, int mx, int my, float delta) {
        int x = getX(), y = getY();
        UiRenderUtil.fillRounded(graphics, x, y, x + getWidth(), y + getHeight(), 0xFF1A2228);
        UiRenderUtil.outlineRounded(graphics, x, y, x + getWidth(), y + getHeight(), 0xFF405661);
        SharePlayerFace.render(graphics, username, x + 12, y + 12, 32);
        int textW = getWidth() - 68 - (narrow ? 12 : 176);
        graphics.drawString(font, Component.literal(username).withStyle(ChatFormatting.BOLD), x + 56, y + 14, UiTheme.text(), false);
        String state = account.status() == SharingAuthService.Status.CHECKING || account.status() == SharingAuthService.Status.STARTING
            ? "Checking membership..." : account.paid() ? "Sharing active" : "Sharing plan inactive";
        int color = account.paid() ? 0xFF91DEC4 : 0xFFFFCF8C;
        graphics.drawString(font, state, x + 56, y + 30, color, false);
        String tier = account.membershipTier().isBlank() ? "Patreon connected" : account.membershipTier();
        graphics.drawString(font, font.plainSubstrByWidth(tier, Math.max(1, textW)), x + 56, y + 44, UiTheme.textMuted(), false);
        if (!feedback.isBlank()) {
            int fy = y + (narrow ? 100 : 76);
            for (var line : font.split(Component.literal(feedback), getWidth() - 24)) {
                graphics.drawString(font, line, x + 12, fy, account.status() == SharingAuthService.Status.ERROR ? 0xFFFFA0A0 : UiTheme.textMuted(), false);
                fy += 12;
            }
        }
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { }
}
