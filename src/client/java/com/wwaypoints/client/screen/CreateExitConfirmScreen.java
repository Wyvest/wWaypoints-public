package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class CreateExitConfirmScreen extends ScaledModalScreen {
	private static final int BUTTON_GAP = 6;
	private int buttonGroupTop;

	CreateExitConfirmScreen(WaypointListScreen parent) {
		super(parent, Component.literal("Waypoint not created"), 420, 176, 160);
		padding = 12;
	}

	@Override protected int minimumLayoutWidth() { return 280 + 24; }
	@Override protected int minimumLayoutHeight() { return minimumPanelHeight + 24; }

	@Override
	protected void initModal() {
		int buttonWidth = panelWidth - padding * 2;
		int buttonX = panelX + padding;
		buttonGroupTop = panelY + panelHeight - padding - (buttonHeight * 2 + BUTTON_GAP);
		addModalWidget(new UiButton(buttonX, buttonGroupTop, buttonWidth, buttonHeight,
			Component.literal("Continue editing"), this::closeToParent, true));
		addModalWidget(new UiButton(buttonX, buttonGroupTop + buttonHeight + BUTTON_GAP, buttonWidth, buttonHeight,
			Component.literal("Discard draft"), this::discardDraft, true, UiButton.Style.DANGER));
		addModalWidget(UiDialogClose.button(panelX + panelWidth, panelY, PANEL_HEADER_HEIGHT, this::closeToParent));
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int bodyTop = panelY + PANEL_HEADER_HEIGHT + 10;
		int bodyHeight = buttonGroupTop - 10 - bodyTop;
		int lineStep = font.lineHeight + 2;
		int textY = UiRenderUtil.centeredTextY(bodyTop, bodyHeight, font.lineHeight + lineStep);
		int centerX = panelX + panelWidth / 2;
		graphics.drawCenteredString(font, Component.literal("You didn't finish creating your waypoint."),
			centerX, textY, UiTheme.TEXT_MUTED);
		graphics.drawCenteredString(font, Component.literal("What would you like to do?"),
			centerX, textY + lineStep, UiTheme.TEXT_MUTED);
	}

	private void discardDraft() {
		Minecraft minecraft = Minecraft.getInstance();
		WaypointsClient.onWaypointMenuClosed(minecraft);
		minecraft.setScreen(null);
		WaypointsClient.scheduleWaylandCursorRegrab(minecraft);
	}
}
