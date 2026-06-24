package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UiRenderUtilTest {
	@Test
	void argbLerpClampsAtEndpointsAndInterpolatesChannels() {
		assertEquals(0x10203040, UiRenderUtil.argbLerp(0x10203040, 0x90A0B0C0, -1.0f));
		assertEquals(0x90A0B0C0, UiRenderUtil.argbLerp(0x10203040, 0x90A0B0C0, 2.0f));
		assertEquals(0x50607080, UiRenderUtil.argbLerp(0x10203040, 0x90A0B0C0, 0.5f));
	}

	@Test
	void overlapRatioReturnsCoveredPortionOfBaseRect() {
		assertEquals(0.0f, UiRenderUtil.overlapRatio(0, 0, 10, 10, 20, 20, 30, 30));
		assertEquals(0.25f, UiRenderUtil.overlapRatio(0, 0, 10, 10, 0, 0, 5, 5));
		assertEquals(1.0f, UiRenderUtil.overlapRatio(0, 0, 10, 10, -5, -5, 15, 15));
		assertEquals(0.0f, UiRenderUtil.overlapRatio(0, 0, 0, 10, 0, 0, 10, 10));
	}

	@Test
	void clampDoubleBoundsValues() {
		assertEquals(0.0, UiRenderUtil.clampDouble(-1.0, 0.0, 10.0));
		assertEquals(5.0, UiRenderUtil.clampDouble(5.0, 0.0, 10.0));
		assertEquals(10.0, UiRenderUtil.clampDouble(11.0, 0.0, 10.0));
	}
}
