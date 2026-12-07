package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharingRosterLayoutTest {
	@Test
	void compactOwnerCanSeeBothLeaderAndMemberWithPowerOfferAtMinimumHeight() {
		int height = SharingRosterLayout.MINIMUM_HEIGHT - 24;
		var layout = SharingRosterLayout.create(true, false, true, 84);
		var roster = layout.roster(height, PartyMembershipPrompt.COMPACT_OFFSET, 0, 8, 0);
		assertEquals(1, roster.capacity());
		assertTrue(roster.memberY(roster.to() - 1) + roster.rowHeight() <= height - layout.footerInset());
	}

	@Test
	void compactRosterCanScrollToTheLastMember() {
		var layout = SharingRosterLayout.create(true, false, true, 84);
		var roster = layout.roster(336, 0, 0, 8, 99);
		assertEquals(2, roster.capacity());
		assertEquals(6, roster.from());
		assertEquals(8, roster.to());
	}

	@Test
	void compactSharedFolderSuggestionsReplaceTheRosterWithoutChangingItsCapacity() {
		var layout = SharingRosterLayout.create(true, false, true, 72);
		var roster = layout.roster(336, 0, 0, 9, 7);
		assertEquals(2, roster.capacity());
		assertTrue(roster.memberY(roster.to() - 1) + roster.rowHeight() <= 336 - layout.footerInset());
		assertTrue(layout.showsRoster(false));
		assertFalse(layout.showsRoster(true));
	}
}
