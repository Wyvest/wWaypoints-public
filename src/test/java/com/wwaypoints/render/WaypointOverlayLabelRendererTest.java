package com.wwaypoints.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointOverlayLabelRendererTest {
	@Test
	void acceptsDeepZoomFovInsteadOfFallingBack() {
		assertEquals(0.5F, LabelProjection.sanitizeFovDegrees(0.5F, 70.0F));
	}

	@Test
	void deepZoomScalingContinuesPastLegacyTwentyTimesCap() {
		float scale = LabelProjection.fovScaleMultiplier(1.0F, 70.0F);
		assertTrue(scale > 20.0F);
	}

	@Test
	void zoomAwareMarginKeepsPartiallyVisibleLabelsAlive() {
		float margin = LabelProjection.viewportMargin(960, 540, 12.0F);
		assertTrue(LabelProjection.isWithinExpandedViewport(-200.0F, 270.0F, 960, 540, margin));
		assertFalse(LabelProjection.isWithinExpandedViewport(-2000.0F, 270.0F, 960, 540, margin));
	}

	@Test
	void yawPitchProjectionCentersPointOnForwardAxis() {
		float[] out = new float[2];
		assertTrue(LabelProjection.worldToScreen(0.0, 0.0, 0.0, 0.0F, 0.0F, 0.0, 0.0, 10.0, 100.0, 400.0, 300.0, out));
		assertEquals(400.0F, out[0], 0.0001F);
		assertEquals(300.0F, out[1], 0.0001F);
	}

	@Test
	void yawPitchProjectionUsesMinecraftScreenRightBasis() {
		float[] west = new float[2];
		float[] east = new float[2];
		assertTrue(LabelProjection.worldToScreen(0.0, 0.0, 0.0, 0.0F, 0.0F, -1.0, 0.0, 10.0, 100.0, 400.0, 300.0, west));
		assertTrue(LabelProjection.worldToScreen(0.0, 0.0, 0.0, 0.0F, 0.0F, 1.0, 0.0, 10.0, 100.0, 400.0, 300.0, east));
		assertTrue(west[0] > 400.0F);
		assertTrue(east[0] < 400.0F);
	}

	@Test
	void yawPitchProjectionMovesHigherWorldPointsUpScreen() {
		float[] out = new float[2];
		assertTrue(LabelProjection.worldToScreen(0.0, 0.0, 0.0, 0.0F, 0.0F, 0.0, 1.0, 10.0, 100.0, 400.0, 300.0, out));
		assertTrue(out[1] < 300.0F);
	}

	@Test
	void yawPitchFacingDotMatchesForwardDirection() {
		assertEquals(1.0F, LabelProjection.cameraFacingDot(0.0F, 0.0F, 0.0, 0.0, 10.0), 0.0001F);
		assertEquals(-1.0F, LabelProjection.cameraFacingDot(0.0F, 0.0F, 0.0, 0.0, -10.0), 0.0001F);
	}
}
