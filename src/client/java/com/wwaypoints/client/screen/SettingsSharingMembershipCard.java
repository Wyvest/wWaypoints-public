package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatAbstractWidget;
import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.sharing.SharingAuthService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** One truthful sharing offer, with acquisition separate from existing-member connection. */
final class SettingsSharingMembershipCard extends CompatAbstractWidget {
    private static final int ACCENT = 0xFFFFB39B;
    private static final int MUTED = 0xFFC0B7B5;
    private static final int PAD = 16;
    private static final int GAP = 12;
    private static final int CONNECTION_HEIGHT = 24;
    private static final int AVATAR_SIZE = 16;
    private static final int ACCOUNT_ROW_OFFSET = PAD + 16;
    private static final String[] TITLES = {"Send waypoints", "Shared folders"};
    private static final String[] DESCRIPTIONS = {
        "Send waypoints directly to friends.",
        "Share live on Hoplite or SMPs.\nSynced while you're offline."
    };
    private final SettingsSharingPage.SnapshotObserver flow;
    private final Font font;
    private final SharingAuthService.Snapshot account;
    private final boolean stacked;
    private final int innerW;
    private final int railW;
    private final int headlineW;
    private final int railY;
    private final int benefitsY;
    private final int purchaseY;
    private final int featureW;
    private final int featureH;
    private final int bodyY;
    private final int railH;
    private final int memberY;

    private SettingsSharingMembershipCard(SettingsScreen screen, int y, SharingAuthService.Snapshot account) {
        super(screen.panelLeft() + 8, y, screen.panelWidth() - 16, 1, Component.literal("wWaypoint Sharing membership"));
        font = screen.screenFont();
        this.account = account;
        innerW = getWidth() - PAD * 2;
        stacked = innerW < 480;
        railW = stacked ? innerW : 194;
        headlineW = stacked ? innerW : innerW - railW - PAD;
        flow = screen.sharingAccount;
        railY = PAD;
        benefitsY = 64;
        featureW = (headlineW - GAP) / 2;
        int titleH = Math.max(textHeight(TITLES[0], featureW - 46, true), textHeight(TITLES[1], featureW - 46, true));
        bodyY = 12 + Math.max(16, titleH) + 8;
        featureH = Math.max(72, bodyY + Math.max(textHeight(DESCRIPTIONS[0], featureW - 24, false),
            textHeight(DESCRIPTIONS[1], featureW - 24, false)) + 12);
        int featuresBottom = benefitsY + featureH;
        railH = featuresBottom - railY;
        purchaseY = stacked ? featuresBottom + GAP : railY + 68;
        memberY = (stacked ? purchaseY + 28 + 8 + textHeight("Join, then sign in below.", innerW, false)
            : railY + railH) + PAD;
        CompatWidget.setHeight(this, memberY + PAD + Math.max(36,
            16 + accountRowHeight()) + PAD);
        active = false;
    }

    static int add(SettingsScreen screen, int y, int buttonH, int gap, SharingAuthService.Snapshot state,
        Runnable connect) {
        var card = new SettingsSharingMembershipCard(screen, y, state);
        screen.addSettingsWidget(card);
        boolean linked = state != null && state.patreonConnected();
        String action = SettingsSharingPage.membershipPending(state)
            ? state.status() == SharingAuthService.Status.WAITING ? "Restart sign-in" : "Opening browser..."
            : linked ? "Refresh membership" : card.flow.checkoutOpened ? "Activate membership" : "Sign in with Patreon";
        UiButton connection = new UiButton(card.getX() + card.getWidth() - PAD - 142, y + card.memberY + ACCOUNT_ROW_OFFSET + (card.accountRowHeight() - CONNECTION_HEIGHT) / 2,
            142, CONNECTION_HEIGHT, Component.literal(action), connect, false);
        connection.active = state == null || (state.status() != SharingAuthService.Status.STARTING && state.status() != SharingAuthService.Status.CHECKING);
        screen.addSettingsWidget(connection);
        int rx = card.stacked ? card.getX() + PAD + card.innerW - 174 : card.railX() + 12;
        screen.addSettingsWidget(new UiButton(rx, y + card.purchaseY, card.stacked ? 174 : card.railW - 24, 28,
            Component.literal("Join on Patreon"), () -> {
                if (openPlans()) {
                    // Keep native widgets stable while the browser takes focus.
                    screen.sharingAccount.checkoutOpened = true;
                    connection.setMessage(Component.literal(linked ? "Refresh membership" : "Activate membership"));
                }
            }, true, UiButton.Style.MEMBERSHIP));
        int next = y + card.getHeight() + gap;
        return SettingsContentRows.addHeader(screen, next + 12, "Sharing preferences");
    }

    static boolean openPlans() {
        if (com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreviewActive()) return false;
        try { Util.getPlatform().openUri(java.net.URI.create("https://www.patreon.com/wSmoothie/membership")); return true; }
        catch (RuntimeException failure) {
            UiToast.post("Could not open your browser. Visit patreon.com/wSmoothie/membership.", UiToast.Level.WARN, System.currentTimeMillis());
            return false;
        }
    }

    private int railX() { return getX() + PAD + (stacked ? 0 : innerW - railW); }
    private int textHeight(String text, int width, boolean bold) {
        Component value = bold ? Component.literal(text).withStyle(ChatFormatting.BOLD) : Component.literal(text);
        return font.split(value, Math.max(1, width)).size() * (font.lineHeight + 3) - 3;
    }

    @Override public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        int x = getX(), y = getY(), right = x + getWidth();
        UiRenderUtil.fillRounded(graphics, x, y, right, y + getHeight(), 0xFF201C1F);
        UiRenderUtil.outlineRounded(graphics, x, y, right, y + getHeight(), 0xFF66504B);
        graphics.fill(x + 1, y + 1, right - 1, y + 3, 0xFFCF7861);
        text(graphics, "WWAYPOINT SHARING", x + PAD, y + PAD, headlineW, ACCENT, true);
        int ty = y + 36;
        headline(graphics, "Your waypoints, shared.", x + PAD, ty);
        renderBenefits(graphics);
        renderOffer(graphics);
        renderConnection(graphics);
    }

    private void renderOffer(GuiGraphics graphics) {
        int rx = railX(), ry = getY() + railY;
        if (!stacked) {
            UiRenderUtil.fillRounded(graphics, rx, ry, rx + railW, ry + railH, 0xFF302529);
            UiRenderUtil.outlineRounded(graphics, rx, ry, rx + railW, ry + railH, 0xFF805B50);
            text(graphics, "SHARING MEMBERSHIP", rx + 12, ry + 12, railW - 24, ACCENT, true);
        }
        int priceX = stacked ? getX() + PAD : rx + 12;
        int priceY = getY() + (stacked ? purchaseY + 4 : railY + 32);
        int scale = stacked ? 2 : 3;
        var pose = GuiCompat.pose(graphics);
        pose.pushMatrix(); pose.translate(priceX, priceY); pose.scale(scale, scale);
        graphics.drawString(font, PartyMembershipBenefits.PRICE, 0, 0, UiTheme.TEXT, false);
        pose.popMatrix();
        graphics.drawString(font, "/ month", priceX + font.width(PartyMembershipBenefits.PRICE) * scale + 8,
            priceY + (stacked ? 6 : 15), MUTED, false);
        text(graphics, "Join, then sign in below.", stacked ? getX() + PAD : rx + 12,
            getY() + purchaseY + 28 + 8, stacked ? innerW : railW - 24, MUTED, false);
    }

    private void renderBenefits(GuiGraphics graphics) {
        int left = getX() + PAD, top = getY() + benefitsY;
        String[] icons = {"sharing_sent", "folder_open"};
        for (int i = 0; i < TITLES.length; i++) {
            int x = left + i * (featureW + GAP);
            UiRenderUtil.fillRounded(graphics, x, top, x + featureW, top + featureH, 0xFF292427);
            UiRenderUtil.outlineRounded(graphics, x, top, x + featureW, top + featureH, 0xFF55454A);
            GuiCompat.blit(graphics, CompatId.of("wwaypoints", "textures/gui/icons/" + icons[i] + ".png"),
                x + 12, top + 12, 0, 0, 16, 16, 16, 16, ACCENT);
            text(graphics, TITLES[i], x + 34, UiRenderUtil.centeredTextY(top + 12, 16, font.lineHeight), featureW - 46, UiTheme.TEXT, true);
            text(graphics, DESCRIPTIONS[i], x + 12, top + bodyY, featureW - 24, MUTED, false);
        }
    }

    private int statusWidth() { return Math.max(58, innerW - 176); }

    private int accountRowHeight() {
        return Math.max(CONNECTION_HEIGHT, textHeight(connectionStatus(), statusWidth(), false));
    }

    private void renderConnection(GuiGraphics graphics) {
        int x = getX() + PAD, y = getY() + memberY;
        graphics.fill(x, y, getX() + getWidth() - PAD, y + 1, 0xFF55454A);
        int width = Math.max(80, innerW - 154);
        String heading = flow.checkoutOpened ? "Finished on Patreon?" : account != null && account.patreonConnected()
            ? "Already connected" : "Already a member?";
        text(graphics, heading, x, y + PAD, width, UiTheme.TEXT, true);
        String status = connectionStatus();
        int rowY = y + ACCOUNT_ROW_OFFSET;
        int rowHeight = accountRowHeight();
        SharePlayerFace.render(graphics, account != null && !account.minecraftUsername().isBlank()
            ? account.minecraftUsername() : net.minecraft.client.Minecraft.getInstance().getUser().getName(),
            x, rowY + (rowHeight - AVATAR_SIZE) / 2, AVATAR_SIZE);
        int statusInkHeight = Math.max(1, textHeight(status, statusWidth(), false) - 2);
        text(graphics, status, x + 22, rowY + (rowHeight - statusInkHeight + 1) / 2, statusWidth(), MUTED, false);
    }

    private String connectionStatus() {
        return flow.checkoutOpened ? "Connect to verify your membership." : account == null ? "Connect your membership to Minecraft."
            : account.status() != SharingAuthService.Status.SIGNED_IN ? account.message()
            : account.patreonConnected() ? com.wwaypoints.client.sharing.SharingMembershipStatus.description(account)
            : "Minecraft: " + account.minecraftUsername();
    }

    private void headline(GuiGraphics graphics, String text, int x, int y) {
        var pose = GuiCompat.pose(graphics);
        pose.pushMatrix(); pose.translate(x, y); pose.scale(2, 2);
        graphics.drawString(font, Component.literal(text).withStyle(ChatFormatting.BOLD), 0, 0, UiTheme.TEXT, false);
        pose.popMatrix();
    }

    private void text(GuiGraphics graphics, String value, int x, int y, int width, int color, boolean bold) {
        Component text = bold ? Component.literal(value).withStyle(ChatFormatting.BOLD) : Component.literal(value);
        for (var line : font.split(text, Math.max(1, width))) {
            graphics.drawString(font, line, x, y, color, false);
            y += font.lineHeight + 3;
        }
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { }
}
