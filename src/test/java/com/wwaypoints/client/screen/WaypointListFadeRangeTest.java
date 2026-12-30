package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaypointListFadeRangeTest {
	@Test
	void resetUsesTheWaypointsOwnDefault() {
		assertArrayEquals(new float[]{7.5F, 5.0F}, WaypointListBlockLabelEditActions.fadeRange(null, null, 7.5F, 5.0F));
		assertArrayEquals(new float[]{0.0F, 0.0F}, WaypointListBlockLabelEditActions.fadeRange(null, null, 0.0F, 0.0F));
	}

	@Test
	void chosenValuesStayOrderedAndZeroStaysZero() {
		assertArrayEquals(new float[]{8.0F, 3.0F}, WaypointListBlockLabelEditActions.fadeRange(3.0F, 8.0F, 7.5F, 5.0F));
		assertArrayEquals(new float[]{0.0F, 0.0F}, WaypointListBlockLabelEditActions.fadeRange(0.0F, 0.0F, 7.5F, 5.0F));
		assertArrayEquals(new float[]{2.0F, 0.0F}, WaypointListBlockLabelEditActions.fadeRange(2.0F, -1.0F, 7.5F, 5.0F));
	}

	@Test
	void theSliderStretchesOnlyForAnExistingLargerValue() {
		assertEquals(10.0F, WaypointListBlockLabelEditActions.fadeSliderMax(0.0F, 0.0F));
		assertEquals(10.0F, WaypointListBlockLabelEditActions.fadeSliderMax(10.0F, 4.0F));
		assertEquals(15.0F, WaypointListBlockLabelEditActions.fadeSliderMax(15.0F, 10.0F));
	}
}
