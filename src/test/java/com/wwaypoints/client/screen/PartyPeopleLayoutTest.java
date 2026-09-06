package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PartyPeopleLayoutTest {
	@Test
	void compactRosterKeepsControlsAboveNoticeAndFooter() {
		for (boolean owned : new boolean[] {true, false}) {
			for (int width : new int[] {220, 340, 440}) {
				for (int count = 0; count <= 8; count++) {
					int height = PartyPeopleLayout.preferredHeight(width, count, owned);
					var layout = PartyPeopleLayout.create(width, height, count, owned, 0);
					assertEquals(Math.min(4, Math.max(1, count)), layout.capacity());
					int last = Math.max(0, layout.to() - 1);
					assertTrue(layout.memberY(last) + layout.rowHeight() <= height - 66);
				}
			}
		}
	}

	@Test
	void removedMembersClampLastPageWithoutSkippingAnyone() {
		var layout = PartyPeopleLayout.create(440, 324, 3, true, 99);
		assertEquals(2, layout.capacity());
		assertEquals(1, layout.page());
		assertEquals(2, layout.from());
		assertEquals(3, layout.to());
		var afterRemoval = PartyPeopleLayout.create(440, 324, 2, true, layout.page());
		assertEquals(0, afterRemoval.page());
		assertEquals(0, afterRemoval.from());
		assertEquals(2, afterRemoval.to());
	}

	@Test
	void narrowRowsReserveAnotherLineForAccessControls() {
		assertEquals(62, PartyPeopleLayout.rowHeight(340));
		assertEquals(38, PartyPeopleLayout.rowHeight(440));
	}
}
