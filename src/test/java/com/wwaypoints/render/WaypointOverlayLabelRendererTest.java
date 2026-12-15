package com.wwaypoints.render;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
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
	void drawPositionsFollowTheirLabelsThroughSortingTurningAndResizing() {
		double[] x = {-10, 1, 0, -17};
		double[] y = {7, 0, 0, 0};
		double[] z = {20, 5, -2, 5};
		double[] distances = {549, 26, 4, 314};
		float[] dots = new float[4];
		Waypoint[] points = new Waypoint[4];
		for (int i = 0; i < points.length; i++) {
			points[i] = new Waypoint("w" + i, BlockPos.ZERO, "", 0, "", false, Waypoint.Type.NORMAL);
		}
		var focus = new WaypointOverlayFocusState(points, distances, x, y, z,
			new float[4], new float[4], new boolean[4], dots);
		focus.updateScreenFocusEligibility(4, 0, 0, 0, 0, 0, 100, 320, 180, 640, 360, 32);
		focus.sortByDistance(4);
		assertEquals("w2", points[0].getId());
		assertFalse(focus.screenVisible[0]);
		assertEquals(-1, dots[0], 0.0001F);
		assertEquals("w1", points[1].getId());
		assertEquals(300, focus.screenX[1], 0.0001F);
		assertEquals(180, focus.screenY[1], 0.0001F);
		assertTrue(focus.screenVisible[2], "in the expanded margin");
		assertEquals(660, focus.screenX[2], 0.0001F);
		assertEquals(370, focus.screenX[3], 0.0001F);
		assertEquals(145, focus.screenY[3], 0.0001F);
		focus.updateScreenFocusEligibility(4, 0, 0, 0, 180, 0, 150, 250, 125, 500, 250, 32);
		assertTrue(focus.screenVisible[0]);
		assertEquals(250, focus.screenX[0], 0.0001F);
		assertEquals(125, focus.screenY[0], 0.0001F);
		assertEquals(1, dots[0], 0.0001F);
		for (int i = 1; i < 4; i++) assertFalse(focus.screenVisible[i]);
	}

	@Test
	void yawPitchFacingDotMatchesForwardDirection() {
		assertEquals(1.0F, LabelProjection.cameraFacingDot(0.0F, 0.0F, 0.0, 0.0, 10.0), 0.0001F);
		assertEquals(-1.0F, LabelProjection.cameraFacingDot(0.0F, 0.0F, 0.0, 0.0, -10.0), 0.0001F);
	}
}
