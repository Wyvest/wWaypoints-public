package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSharedFolderEditorLayoutTest {
	@Test
	void invitationsRemainReachableBelowAdvancedInShortEditors() {
		int top = 180;
		int bottom = 310;
		var layout = WaypointSharedFolderEditorLayout.create(top, 22, 80, 4);
		assertTrue(layout.invitationsTop() > layout.advancedBottom());
		double scroll = layout.clampScroll(Double.MAX_VALUE, top, bottom);
		assertTrue(scroll > 0);
		assertTrue(layout.inviteY() - scroll >= top);
		assertTrue(layout.inviteY() + 22 - scroll <= bottom);
		assertEquals(bottom, layout.invitationsBottom() - scroll);
	}

	@Test
	void tallEditorsNeedNoScrollAndKeepFixedCardOutOfScrollContent() {
		var upper = WaypointSharedFolderEditorLayout.create(120, 20, 20, 6);
		var lower = WaypointSharedFolderEditorLayout.create(220, 20, 20, 6);
		assertEquals(upper.contentHeight(120), lower.contentHeight(220));
		assertEquals(0, upper.clampScroll(100, 120, 600));
		assertEquals(0, lower.clampScroll(-100, 220, 600));
	}

	@Test
	void partyFolderLayoutOmitsAdvancedSection() {
		var layout = WaypointSharedFolderEditorLayout.create(100, 0, 22, 6);
		assertEquals(100, layout.advancedBottom());
		assertEquals(110, layout.invitationsTop());
	}
}
