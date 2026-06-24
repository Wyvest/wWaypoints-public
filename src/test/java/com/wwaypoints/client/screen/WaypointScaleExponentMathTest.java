package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointScaleExponentMathTest {
	@Test
	void exponentSliderMappingKeepsExistingBoundsAndRoundTrip() {
		assertEquals(0.0, WaypointScaleExponentMath.exponentToSlider(0.01), 0.000001);
		assertEquals(1.0, WaypointScaleExponentMath.exponentToSlider(0.60), 0.000001);
		assertEquals(0.01, WaypointScaleExponentMath.sliderToExponent(-1.0), 0.000001);
		assertEquals(0.60, WaypointScaleExponentMath.sliderToExponent(2.0), 0.000001);
		double midpoint = 0.10;
		assertEquals(midpoint, WaypointScaleExponentMath.sliderToExponent(WaypointScaleExponentMath.exponentToSlider(midpoint)), 0.000001);
	}

	@Test
	void formatForUiMatchesExistingStylistLabels() {
		assertEquals("?", WaypointScaleExponentMath.formatForUi(Double.NaN));
		assertEquals("0.1", WaypointScaleExponentMath.formatForUi(0.10));
		assertEquals("0.12", WaypointScaleExponentMath.formatForUi(0.123));
		assertEquals("1", WaypointScaleExponentMath.formatForUi(1.0));
	}

	@Test
	void clampExponentUsesStylistBounds() {
		assertEquals(0.01, WaypointScaleExponentMath.clampExponent(-1.0), 0.000001);
		assertEquals(0.10, WaypointScaleExponentMath.clampExponent(0.10), 0.000001);
		assertEquals(0.60, WaypointScaleExponentMath.clampExponent(1.0), 0.000001);
	}
}
