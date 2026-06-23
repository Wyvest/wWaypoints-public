package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSortServiceTest {
	@Test
	void naturalOrderingHandlesNumbersAndLeadingZeroes() {
		assertBefore("Waypoint 2", "Waypoint 10");
		assertBefore("Waypoint 2", "Waypoint 02");
		assertBefore("alpha", "Beta");
	}

	private static void assertBefore(String left, String right) {
		assertTrue(
			WaypointSortService.compareNatural(left, right) < 0,
			() -> left + " should sort before " + right
		);
	}
}
