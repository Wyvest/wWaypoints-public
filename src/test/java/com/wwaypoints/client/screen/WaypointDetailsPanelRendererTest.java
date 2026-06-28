package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointDetailsPanelRendererTest {
	@Test
	void compactAdvancedCardsExtendToAdvancedBoundaryBeyondScrollBottom() {
		assertEquals(190, WaypointDetailsPanelRenderer.editCardHeight(100, 230, 290, true));
	}

	@Test
	void nonCompactCardsRemainClampedToScrollBottom() {
		assertEquals(130, WaypointDetailsPanelRenderer.editCardHeight(100, 230, 290, false));
	}
}
