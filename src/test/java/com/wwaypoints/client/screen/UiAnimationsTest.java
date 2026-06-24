package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UiAnimationsTest {
	@Test
	void cubicEasingClampsInputsAndMatchesCurveEndpoints() {
		assertEquals(0.0f, UiAnimations.easeInCubic(-1.0f));
		assertEquals(0.125f, UiAnimations.easeInCubic(0.5f));
		assertEquals(1.0f, UiAnimations.easeInCubic(2.0f));

		assertEquals(0.0f, UiAnimations.easeOutCubic(-1.0f));
		assertEquals(0.875f, UiAnimations.easeOutCubic(0.5f));
		assertEquals(1.0f, UiAnimations.easeOutCubic(2.0f));

		assertEquals(0.0f, UiAnimations.easeInOutCubic(-1.0f));
		assertEquals(0.5f, UiAnimations.easeInOutCubic(0.5f));
		assertEquals(1.0f, UiAnimations.easeInOutCubic(2.0f));
	}
}
