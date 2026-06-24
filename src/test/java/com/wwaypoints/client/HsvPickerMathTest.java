package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HsvPickerMathTest {
	@Test
	void saturationValueMapsAndClampsPickerCoordinates() {
		assertEquals(
			new HsvPickerMath.SaturationValue(0.5f, 0.75f),
			HsvPickerMath.saturationValue(60.0, 35.0, 10.0, 10.0, 100.0)
		);
		assertEquals(
			new HsvPickerMath.SaturationValue(0.0f, 0.0f),
			HsvPickerMath.saturationValue(-20.0, 200.0, 10.0, 10.0, 100.0)
		);
	}

	@Test
	void hueDegreesMapsAndClampsVerticalCoordinates() {
		assertEquals(180.0f, HsvPickerMath.hueDegrees(60.0, 10.0, 100.0));
		assertEquals(0.0f, HsvPickerMath.hueDegrees(-5.0, 10.0, 100.0));
		assertEquals(360.0f, HsvPickerMath.hueDegrees(500.0, 10.0, 100.0));
	}

	@Test
	void zeroOrNegativeSpanRetainsPreviousMinimumOnePixelBehavior() {
		assertEquals(
			new HsvPickerMath.SaturationValue(1.0f, 0.0f),
			HsvPickerMath.saturationValue(11.0, 11.0, 10.0, 10.0, 0.0)
		);
		assertEquals(360.0f, HsvPickerMath.hueDegrees(11.0, 10.0, -4.0));
	}
}
