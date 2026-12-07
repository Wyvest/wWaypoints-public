package com.wwaypoints.client.screen;

import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Builds the paired mode cards without making the sharing screen own their presentation details. */
final class FolderShareModeControls {
	static final int MINIMUM_HEIGHT = 344;
	private static final Layout COMPACT = new Layout(62, 40, 110, 128);
	private static final Layout REGULAR = new Layout(68, 54, 132, 152);
	private static final String SEND_DESCRIPTION = "Send once to selected players";
	private static final String SHARE_DESCRIPTION = "Keep it shared and sync changes";

	private FolderShareModeControls() {
	}

	record Layout(int cardsTop, int cardsHeight, int policyTop, int pickerTop) {}

	static Layout layout(int panelHeight) {
		return panelHeight < 360 ? COMPACT : REGULAR;
	}

	static Boolean focusedChoice(ScaledModalScreen host) {
		return host.getFocused() instanceof FolderShareModeButton button ? button.sharingChoice() : null;
	}

	static void build(ScaledModalScreen host, int x, int y, int width, int height, Identifier sendIcon, Identifier shareIcon,
		boolean sharing, boolean enabled, Boolean focusedChoice, Consumer<Boolean> selectSharing) {
		int gap = 6;
		int cardWidth = (width - gap) / 2;
		int shareWidth = width - cardWidth - gap;
		var font = net.minecraft.client.Minecraft.getInstance().font;
		var sendDetail = font.split(Component.literal(SEND_DESCRIPTION), FolderShareModeButton.textWidth(cardWidth));
		var shareDetail = font.split(Component.literal(SHARE_DESCRIPTION), FolderShareModeButton.textWidth(shareWidth));
		int descriptionRows = Math.min(2, Math.max(sendDetail.size(), shareDetail.size()));
		FolderShareModeButton send = new FolderShareModeButton(
			x, y, cardWidth, height, false, SEND_DESCRIPTION, sendDetail, descriptionRows,
			sendIcon, () -> !sharing, () -> selectSharing.accept(false));
		send.active = enabled;
		host.addModalWidget(send);
		FolderShareModeButton share = new FolderShareModeButton(
			x + cardWidth + gap, y, shareWidth, height, true, SHARE_DESCRIPTION, shareDetail, descriptionRows,
			shareIcon, () -> sharing, () -> selectSharing.accept(true));
		share.active = enabled;
		host.addModalWidget(share);
		if (enabled && focusedChoice != null) host.setFocused(focusedChoice ? share : send);
	}
}
