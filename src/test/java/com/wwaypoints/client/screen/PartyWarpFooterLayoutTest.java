package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyWarpFooterLayoutTest {
	@Test
	void warpPrecedesInviteWithTheStandardGap() {
		PartyWarpFooterLayout layout = PartyWarpFooterLayout.create(900, 550);
		assertEquals(80, layout.buttonWidth());
		assertEquals(layout.warpX() + layout.buttonWidth() + 6, layout.inviteX());
		assertEquals(layout.inviteX() + layout.buttonWidth() + 6, layout.deleteX());
		assertEquals(layout.deleteX() + layout.buttonWidth() + 6, layout.doneX());
		assertEquals(900, layout.doneX() + layout.buttonWidth());
	}

	@Test
	void narrowEditorKeepsAllFourActionsInsideTheDetailsPanel() {
		for (int width : new int[]{180, 220, 260, 320, 338, 600}) {
			PartyWarpFooterLayout layout = PartyWarpFooterLayout.create(700, width);
			assertTrue(layout.warpX() >= 700 - width, "width=" + width);
			assertEquals(700, layout.doneX() + layout.buttonWidth());
		}
	}
}
