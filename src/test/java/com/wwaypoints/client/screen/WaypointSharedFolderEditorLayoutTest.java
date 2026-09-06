package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSharedFolderEditorLayoutTest {
	@Test
	void invitationsRemainReachableBelowAdvancedInShortEditors() {
		int top = 180;
		int bottom = 310;
		var layout = WaypointSharedFolderEditorLayout.create(top, 22, 22, 22, 22, 4, 9);
		assertTrue(layout.modeY() > layout.lockedY() + 22);
		assertTrue(layout.invitationsTop() > layout.advancedBottom());
		double scroll = layout.clampScroll(Double.MAX_VALUE, top, bottom);
		assertTrue(scroll > 0);
		assertTrue(layout.inviteY() - scroll >= top);
		assertTrue(layout.inviteY() + 22 - scroll <= bottom);
		assertEquals(bottom, layout.invitationsBottom() - scroll);
	}

	@Test
	void tallEditorsNeedNoScrollAndKeepFixedCardOutOfScrollContent() {
		var upper = WaypointSharedFolderEditorLayout.create(120, 20, 20, 20, 20, 6, 9);
		var lower = WaypointSharedFolderEditorLayout.create(220, 20, 20, 20, 20, 6, 9);
		assertEquals(upper.contentHeight(120), lower.contentHeight(220));
		assertEquals(0, upper.clampScroll(100, 120, 600));
		assertEquals(0, lower.clampScroll(-100, 220, 600));
	}

	@Test
	void sharedFolderLayoutOmitsTheLockRowGap() {
		var layout = WaypointSharedFolderEditorLayout.create(100, 22, 0, 22, 22, 6, 9);
		assertEquals(layout.keybindY() + 22 + 6 + 9 + 4, layout.modeY());
	}
}
