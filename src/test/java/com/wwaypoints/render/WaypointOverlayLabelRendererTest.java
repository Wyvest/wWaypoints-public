package com.wwaypoints.render;

import com.wwaypoints.api.VisibleWaypoint;
import com.wwaypoints.client.ServerFeaturePolicy;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.protocol.WaypointsFeature;
import com.wwaypoints.protocol.WaypointsPolicyPayload;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;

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
	void visibleWaypointsCopyOnlyTheGatheredLabels() {
		Waypoint[] points = {
			new Waypoint("near", BlockPos.ZERO, null, 0xFF8800, "", false, Waypoint.Type.NORMAL),
			new Waypoint("far", BlockPos.ZERO, "Base", 0x00FF00, "", false, Waypoint.Type.GROUP),
			new Waypoint("stale", BlockPos.ZERO, "Old", 0, "", false, Waypoint.Type.NORMAL)
		};
		var visible = WaypointOverlayLabelRenderer.snapshot(points, new double[] {0.5, -10, 1}, new double[] {65, 70, 1},
			new double[] {2.5, 40, 1}, new float[] {1.0F, 0.4F, 1.0F}, 2, null);
		assertEquals(List.of(
			new VisibleWaypoint("near", "", 0.5, 65, 2.5, 0xFF8800, 1.0F, "W", null, null),
			new VisibleWaypoint("far", "Base", -10, 70, 40, 0x00FF00, 0.4F, "B", null, null)
		), visible);
	}

	@Test
	void visibleWaypointsPointToTheLabelsCustomImage() throws Exception {
		LabelComposition composition = new LabelComposition();
		composition.icon = new IconElement();
		composition.icon.source = IconElement.Source.CUSTOM;
		composition.icon.customIconFile = "supply_drop.png";
		Waypoint drop = new Waypoint("drop", BlockPos.ZERO, "Drop", 0, "", false, Waypoint.Type.NORMAL);
		drop.setLabelComposition(composition);
		double[] zero = {0};
		var image = WaypointOverlayLabelRenderer.snapshot(new Waypoint[] {drop}, zero, zero, zero, new float[] {1}, 1, null)
			.get(0).image();
		try (var stream = image.toURL().openStream()) {
			assertEquals(0x89, stream.read());
		}
		composition.icon.customIconFile = "../outside.png";
		assertEquals(new WaypointLabelIcon("?", null, null), WaypointLabelIcon.of(drop, null, new HashMap<>()));
	}

	@Test
	void visibleWaypointsFollowTheLabelsCapitalization() {
		LabelComposition composition = new LabelComposition();
		composition.icon = new IconElement();
		Waypoint base = new Waypoint("base", BlockPos.ZERO, "base", 0, "", false, Waypoint.Type.NORMAL);
		base.setLabelComposition(composition);
		assertEquals("B", WaypointLabelIcon.of(base, null, new HashMap<>()).letter());
		composition.icon.capitalizeInitial = false;
		assertEquals("b", WaypointLabelIcon.of(base, null, new HashMap<>()).letter());
	}

	@Test
	void visibleWaypointsSkipLabelsWithEveryPartHidden() {
		LabelComposition composition = new LabelComposition();
		composition.icon = new IconElement();
		Waypoint base = new Waypoint("base", BlockPos.ZERO, "Base", 0, "", false, Waypoint.Type.NORMAL);
		base.setLabelComposition(composition);
		double[] zero = {0};
		assertEquals(1, WaypointOverlayLabelRenderer.snapshot(new Waypoint[] {base}, zero, zero, zero, new float[] {1}, 1, null).size());
		composition.icon.visible = false;
		assertEquals(List.of(), WaypointOverlayLabelRenderer.snapshot(new Waypoint[] {base}, zero, zero, zero, new float[] {1}, 1, null));
	}

	@Test
	void visibleWaypointsAreDroppedInAnotherLevelOrWhenTheServerDisablesTheMod() {
		Object overworld = new Object();
		assertTrue(WaypointOverlayLabelRenderer.isCurrent(overworld, overworld));
		assertFalse(WaypointOverlayLabelRenderer.isCurrent(overworld, new Object()));
		assertFalse(WaypointOverlayLabelRenderer.isCurrent(null, null));
		try {
			ServerFeaturePolicy.apply(new WaypointsPolicyPayload(
				WaypointsPolicyPayload.PROTOCOL_VERSION, WaypointsFeature.ENTIRE_MOD.mask(), true));
			assertFalse(WaypointOverlayLabelRenderer.isCurrent(overworld, overworld));
		} finally {
			ServerFeaturePolicy.reset();
		}
	}

	@Test
	void yawPitchFacingDotMatchesForwardDirection() {
		assertEquals(1.0F, LabelProjection.cameraFacingDot(0.0F, 0.0F, 0.0, 0.0, 10.0), 0.0001F);
		assertEquals(-1.0F, LabelProjection.cameraFacingDot(0.0F, 0.0F, 0.0, 0.0, -10.0), 0.0001F);
	}
}
