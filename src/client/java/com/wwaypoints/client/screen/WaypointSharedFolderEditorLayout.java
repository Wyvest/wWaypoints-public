package com.wwaypoints.client.screen;

/** Scroll geometry shared by normal, detached, and map shared-folder editors. */
record WaypointSharedFolderEditorLayout(
	int keybindY, int advancedBottom,
	int invitationsTop, int inviteY, int invitationsBottom
) {
	static WaypointSharedFolderEditorLayout create(
		int top, int keybindHeight, int inviteHeight, int rowGap
	) {
		int gap = Math.max(6, rowGap);
		int keybindY = top + 26;
		int advancedBottom = keybindHeight > 0 ? keybindY + keybindHeight + gap + 4 : top;
		int invitationsTop = advancedBottom + 10;
		int inviteY = invitationsTop + 30;
		return new WaypointSharedFolderEditorLayout(keybindY, advancedBottom,
			invitationsTop, inviteY, inviteY + inviteHeight + gap + 4);
	}

	int contentHeight(int viewportTop) {
		return Math.max(0, invitationsBottom - viewportTop);
	}

	double clampScroll(double scroll, int viewportTop, int viewportBottom) {
		return WaypointListViewportModel.clampDetailsScroll(scroll, contentHeight(viewportTop), viewportTop, viewportBottom);
	}
}
