package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** Shared layout for Party and durable-folder people and invite controls. */
record SharingRosterLayout(boolean compact, int inviteHeight, int rowHeight, int footerInset) {
	static final int MINIMUM_WIDTH = 502;
	static final int MINIMUM_HEIGHT = 344;
	private static final int ROW_GAP = 4;

	static SharingRosterLayout create(boolean compact, boolean stacked, boolean showInvite, int regularFooterInset) {
		int inviteHeight = showInvite ? (compact ? 40 : stacked ? 82 : 56) : 0;
		return new SharingRosterLayout(compact, inviteHeight, compact ? 40 : stacked ? 62 : 48,
			compact ? 60 : regularFooterInset);
	}

	PartyPeopleLayout roster(int height, int membershipOffset, int suggestionsHeight, int memberCount, int scrollRow) {
		int headerGap = inviteHeight == 0 ? 12 : compact ? 26 : 36;
		int ownerTop = 64 + membershipOffset + inviteHeight + headerGap + suggestionsHeight;
		int memberTop = ownerTop + rowHeight + ROW_GAP;
		int available = height - footerInset - memberTop;
		int capacity = Math.max(1, available / (rowHeight + ROW_GAP));
		int from = UiListViewport.clampScrollRow(scrollRow, memberCount, capacity);
		return new PartyPeopleLayout(ownerTop, rowHeight, capacity, 0, from, Math.min(memberCount, from + capacity));
	}

	boolean showsRoster(boolean suggestionsVisible) {
		return !compact || !suggestionsVisible || inviteHeight == 0;
	}

	void renderInviteCard(GuiGraphics graphics, Font font, Identifier icon, int x, int y, int width) {
		graphics.fill(x, y, x + width, y + inviteHeight, UiTheme.CONTROL_BG_STRONG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, inviteHeight, UiTheme.CONTROL_BORDER);
		WaypointListRenderUtil.blitTintedScaledIcon(graphics, icon, x + 12, y + (compact ? 12 : 19),
			16, 16, 16, UiTheme.TEXT);
		graphics.drawString(font, "Invite Player", x + 42, y + (compact ? 7 : 12), UiTheme.TEXT, false);
		graphics.drawString(font, "Invite by username.", x + 42, y + (compact ? 22 : 30), UiTheme.TEXT_MUTED, false);
	}
}
