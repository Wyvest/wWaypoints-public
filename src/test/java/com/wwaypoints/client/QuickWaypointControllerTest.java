package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuickWaypointControllerTest {
	@Test
	void movementWithinSneakTargetingStartsPaint() {
		assertTrue(QuickWaypointController.shouldEnterPaintMode(true, true, 2L, 1L, true, true));
	}

	@Test
	void releasingSneakWhileCreateKeyIsHeldDoesNotStartPaint() {
		assertFalse(QuickWaypointController.shouldEnterPaintMode(true, true, 2L, 1L, true, false));
	}

	@Test
	void pressingSneakWhileCreateKeyIsHeldDoesNotStartPaint() {
		assertFalse(QuickWaypointController.shouldEnterPaintMode(true, true, 2L, 1L, false, true));
	}
}
