package com.wwaypoints.client.screen;

/** Keeps Warp immediately before Invite without covering the adjacent waypoint list. */
record PartyWarpFooterLayout(int warpX, int inviteX, int deleteX, int doneX, int buttonWidth) {
	static PartyWarpFooterLayout create(int right, int availableWidth) {
		int width = Math.min(80, Math.max(1, (availableWidth - 18) / 4));
		int done = right - width;
		int delete = done - 6 - width;
		int invite = delete - 6 - width;
		return new PartyWarpFooterLayout(invite - 6 - width, invite, delete, done, width);
	}
}
