package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointToggleAlignmentTest {
	@Test void stackedAdvancedRowsShareThePanelEdge() {
		assertEquals(586, WaypointListDetailsPanelController.toggleRightEdge(586, false, 20, 570));
		assertEquals(586, WaypointListDetailsPanelController.toggleRightEdge(586, false, 24, 558));
	}
	@Test void compactRowsKeepTheirOwnSwitchesInsideTheirColumns() {
		assertEquals(276, WaypointListDetailsPanelController.toggleRightEdge(586, true, 20, 260));
		assertEquals(586, WaypointListDetailsPanelController.toggleRightEdge(586, true, 330, 260));
	}
}
