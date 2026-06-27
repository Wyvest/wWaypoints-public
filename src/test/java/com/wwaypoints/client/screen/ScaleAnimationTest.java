package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScaleAnimationTest {
	@Test
	void surfaceTransformCanMatchMismatchedFramesWithoutJumping() {
		UiSurfaceScaleTransition.FrameSnapshot from = new UiSurfaceScaleTransition.FrameSnapshot(30.0F, 40.0F, 1010.0F, 600.0F);
		UiSurfaceScaleTransition.FrameSnapshot to = new UiSurfaceScaleTransition.FrameSnapshot(120.0F, 80.0F, 760.0F, 440.0F);

		UiSurfaceScaleTransition.Transform transform = UiSurfaceScaleTransition.transformBetween(from, to, 0.35F);
		UiSurfaceScaleTransition.FrameSnapshot visual = to.transformed(transform);

		assertEquals(transform.scaleX(), visual.width() / to.width(), 0.0001F);
		assertEquals(transform.scaleY(), visual.height() / to.height(), 0.0001F);
		assertTrue(visual.width() > 0.0F);
		assertTrue(visual.height() > 0.0F);
	}

	@Test
	void surfaceTransformStartsCenteredOnOldFrame() {
		UiSurfaceScaleTransition.FrameSnapshot from = new UiSurfaceScaleTransition.FrameSnapshot(30.0F, 40.0F, 1010.0F, 600.0F);
		UiSurfaceScaleTransition.FrameSnapshot to = new UiSurfaceScaleTransition.FrameSnapshot(120.0F, 80.0F, 760.0F, 440.0F);

		UiSurfaceScaleTransition.FrameSnapshot visual = to.transformed(UiSurfaceScaleTransition.transformBetween(from, to, 0.0F));

		assertEquals(from.centerX(), visual.centerX(), 0.0001F);
		assertEquals(from.centerY(), visual.centerY(), 0.0001F);
		assertFrameEquals(from, visual);
	}

	@Test
	void surfaceTransformEndsAtTargetIdentity() {
		UiSurfaceScaleTransition.FrameSnapshot from = new UiSurfaceScaleTransition.FrameSnapshot(30.0F, 40.0F, 1010.0F, 600.0F);
		UiSurfaceScaleTransition.FrameSnapshot to = new UiSurfaceScaleTransition.FrameSnapshot(120.0F, 80.0F, 760.0F, 440.0F);

		UiSurfaceScaleTransition.Transform transform = UiSurfaceScaleTransition.transformBetween(from, to, 1.0F);
		UiSurfaceScaleTransition.FrameSnapshot visual = to.transformed(transform);

		assertTrue(transform.identityLike());
		assertFrameEquals(to, visual);
	}

	@Test
	void midTransitionScaleChangeCanUseCurrentVisualFrameWithoutJumping() {
		UiSurfaceScaleTransition.FrameSnapshot from = new UiSurfaceScaleTransition.FrameSnapshot(30.0F, 40.0F, 1010.0F, 600.0F);
		UiSurfaceScaleTransition.FrameSnapshot to = new UiSurfaceScaleTransition.FrameSnapshot(120.0F, 80.0F, 760.0F, 440.0F);
		UiSurfaceScaleTransition.FrameSnapshot current = to.transformed(UiSurfaceScaleTransition.transformBetween(from, to, 0.5F));
		UiSurfaceScaleTransition.FrameSnapshot next = new UiSurfaceScaleTransition.FrameSnapshot(60.0F, 70.0F, 900.0F, 540.0F);

		UiSurfaceScaleTransition.FrameSnapshot restarted = next.transformed(UiSurfaceScaleTransition.transformBetween(current, next, 0.0F));

		assertEquals(current.centerX(), restarted.centerX(), 0.0001F);
		assertEquals(current.centerY(), restarted.centerY(), 0.0001F);
		assertFrameEquals(current, restarted);
	}

	@Test
	void largeScaleAspectRatioChangeStartsFromExactOldFrame() {
		UiSurfaceScaleTransition.FrameSnapshot medium = new UiSurfaceScaleTransition.FrameSnapshot(333.0F, 173.0F, 947.0F, 547.0F);
		UiSurfaceScaleTransition.FrameSnapshot large = new UiSurfaceScaleTransition.FrameSnapshot(8.0F, 8.0F, 845.0F, 472.0F);

		UiSurfaceScaleTransition.FrameSnapshot visual = large.transformed(UiSurfaceScaleTransition.transformBetween(medium, large, 0.0F));

		assertFrameEquals(medium, visual);
	}

	@Test
	void waypointListOnlyAnimatesReinitWhenWindowSizeIsUnchanged() {
		assertTrue(WaypointListInitControlsCoordinator.shouldAnimateReinit(true, 1920, 1080, 1920, 1080));
		assertFalse(WaypointListInitControlsCoordinator.shouldAnimateReinit(false, 1920, 1080, 1920, 1080));
		assertFalse(WaypointListInitControlsCoordinator.shouldAnimateReinit(true, 1280, 720, 1920, 1080));
		assertTrue(UiSurfaceScaleTransition.sameWindowDimensions(true, 1920, 1080, 1920, 1080));
		assertFalse(UiSurfaceScaleTransition.sameWindowDimensions(true, 1920, 1080, 1600, 900));
	}

	@Test
	void pillIndicatorCanSnapToTargetLayout() {
		PillIndicator indicator = new PillIndicator();
		indicator.setTarget(300, 260, 520, 282);
		indicator.setTarget(60, 120, 250, 142);
		indicator.snap();

		assertEquals(60.0F, indicator.x0, 0.0001F);
		assertEquals(120.0F, indicator.y0, 0.0001F);
		assertEquals(250.0F, indicator.x1, 0.0001F);
		assertEquals(142.0F, indicator.y1, 0.0001F);
	}

	private static void assertFrameEquals(UiSurfaceScaleTransition.FrameSnapshot expected, UiSurfaceScaleTransition.FrameSnapshot actual) {
		assertEquals(expected.left(), actual.left(), 0.0001F);
		assertEquals(expected.top(), actual.top(), 0.0001F);
		assertEquals(expected.right(), actual.right(), 0.0001F);
		assertEquals(expected.bottom(), actual.bottom(), 0.0001F);
	}
}
