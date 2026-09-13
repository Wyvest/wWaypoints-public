package com.wwaypoints.client.screen;

import net.minecraft.resources.Identifier;

import java.util.function.Consumer;

/** Builds the paired mode cards without making the sharing screen own their presentation details. */
final class FolderShareModeControls {
	private FolderShareModeControls() {
	}

	static void build(ScaledModalScreen host, int x, int y, int width, Identifier sendIcon, Identifier shareIcon,
		boolean sharing, boolean enabled, boolean shareEnabled, Consumer<Boolean> selectSharing) {
		int gap = 6;
		int cardWidth = (width - gap) / 2;
		FolderShareModeButton send = new FolderShareModeButton(
			x, y, cardWidth, 54, "Send", "Send once to selected players",
			sendIcon, () -> !sharing, () -> selectSharing.accept(false));
		send.active = enabled;
		host.addModalWidget(send);
		FolderShareModeButton share = new FolderShareModeButton(
			x + cardWidth + gap, y, width - cardWidth - gap, 54, "Share", shareEnabled
				? "Keep it shared and sync changes" : "Live sync · Patreon membership",
			shareIcon, () -> sharing, () -> selectSharing.accept(true));
		share.active = enabled;
		host.addModalWidget(share);
	}
}
