package com.wwaypoints.client.screen;

/** Scroll geometry shared by normal, detached, and map shared-folder editors. */
record WaypointSharedFolderEditorLayout(
	int keybindY, int lockedY, int modeY, int advancedBottom,
	int invitationsTop, int inviteY, int invitationsBottom
) {
	static WaypointSharedFolderEditorLayout create(
		int top, int keybindHeight, int lockedHeight, int modeHeight,
		int inviteHeight, int rowGap, int captionHeight
	) {
		int gap = Math.max(6, rowGap);
		int keybindY = top + 26;
		int lockedY = keybindY + Math.max(0, keybindHeight) + gap;
		int modeY = lockedY + Math.max(0, lockedHeight)
			+ (lockedHeight > 0 ? gap : 0) + captionHeight + 4;
		int advancedBottom = modeY + modeHeight + gap + 4;
		int invitationsTop = advancedBottom + 10;
		int inviteY = invitationsTop + 30;
		return new WaypointSharedFolderEditorLayout(keybindY, lockedY, modeY, advancedBottom,
			invitationsTop, inviteY, inviteY + inviteHeight + gap + 4);
	}

	int contentHeight(int viewportTop) {
		return Math.max(0, invitationsBottom - viewportTop);
	}

	double clampScroll(double scroll, int viewportTop, int viewportBottom) {
		return WaypointListViewportModel.clampDetailsScroll(scroll, contentHeight(viewportTop), viewportTop, viewportBottom);
	}
}
