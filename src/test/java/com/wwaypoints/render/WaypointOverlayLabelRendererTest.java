package com.wwaypoints.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointOverlayLabelRendererTest {
	@Test
	void acceptsDeepZoomFovInsteadOfFallingBack() {
		assertEquals(0.5F, WaypointOverlayLabelRenderer.sanitizeFovDegrees(0.5F, 70.0F));
	}

	@Test
	void deepZoomScalingContinuesPastLegacyTwentyTimesCap() {
		float scale = WaypointOverlayLabelRenderer.fovScaleMultiplier(1.0F, 70.0F);
		assertTrue(scale > 20.0F);
	}

	@Test
	void zoomAwareMarginKeepsPartiallyVisibleLabelsAlive() {
		float margin = WaypointOverlayLabelRenderer.viewportMargin(960, 540, 12.0F);
		assertTrue(WaypointOverlayLabelRenderer.isWithinExpandedViewport(-200.0F, 270.0F, 960, 540, margin));
		assertFalse(WaypointOverlayLabelRenderer.isWithinExpandedViewport(-2000.0F, 270.0F, 960, 540, margin));
	}
}
