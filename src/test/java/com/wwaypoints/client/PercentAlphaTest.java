package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PercentAlphaTest {
	@Test
	void convertsOpacityPercentToAlphaWithExistingRules() {
		assertEquals(64, PercentAlpha.toAlpha(-1, 64));
		assertEquals(0, PercentAlpha.toAlpha(0, 64));
		assertEquals(128, PercentAlpha.toAlpha(50, 64));
		assertEquals(255, PercentAlpha.toAlpha(100, 64));
		assertEquals(255, PercentAlpha.toAlpha(101, 64));
	}
}
