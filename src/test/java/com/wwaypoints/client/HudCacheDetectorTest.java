package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HudCacheDetectorTest {
	private static final long SECOND = 1_000_000_000L;

	/** Drives the detector for a span, drawing the HUD at hudRate while the game reports frameRate. */
	private static boolean run(HudCacheDetector detector, int hudRate, int frameRate, double seconds, long startAt) {
		boolean reported = false;
		int draws = (int) Math.round(hudRate * seconds);
		for (int i = 1; i <= draws; i++) {
			long now = startAt + (long) (SECOND * seconds * i / draws);
			if (detector.observeHudDraw(frameRate, now)) {
				reported = true;
			}
		}
		return reported;
	}

	@Test
	@DisplayName("a HUD pinned near 20Hz while the game runs at 120 is reported")
	void aCachedHudIsReported() {
		HudCacheDetector detector = new HudCacheDetector();
		assertTrue(run(detector, 20, 120, 10, 0), "20Hz HUD at 120fps should be reported");
		assertTrue(detector.hasReported());
	}

	@Test
	@DisplayName("a healthy HUD drawing every frame is never reported")
	void aHealthyHudIsSilent() {
		for (int frameRate : new int[] {60, 120, 144, 240}) {
			HudCacheDetector detector = new HudCacheDetector();
			assertFalse(run(detector, frameRate, frameRate, 20, 0),
					"HUD matching " + frameRate + "fps must stay silent");
		}
	}

	// A slow machine has a slow HUD and that is correct, not a defect. Reporting
	// it would send players chasing a setting that is not their problem.
	@Test
	@DisplayName("a genuinely slow machine is not accused")
	void aSlowMachineIsNotAccused() {
		HudCacheDetector detector = new HudCacheDetector();
		assertFalse(run(detector, 20, 20, 20, 0), "20fps with a 20Hz HUD is consistent, not cached");
		HudCacheDetector marginal = new HudCacheDetector();
		assertFalse(run(marginal, 25, 30, 20, 0), "30fps is below the judging floor");
	}

	// The notice is worth giving once. Repeating it every two seconds would be
	// worse than the bug.
	@Test
	@DisplayName("the notice is given exactly once")
	void reportedOnlyOnce() {
		HudCacheDetector detector = new HudCacheDetector();
		assertTrue(run(detector, 20, 120, 10, 0));
		assertFalse(run(detector, 20, 120, 60, 100 * SECOND), "must not repeat after reporting");
	}

	// One unlucky window -- a world load, a shader reload -- is not evidence.
	@Test
	@DisplayName("a single bad window does not convict")
	void oneBadWindowIsNotEnough() {
		HudCacheDetector detector = new HudCacheDetector();
		assertFalse(run(detector, 20, 120, 2.2, 0), "one throttled window is not a verdict");
	}

	@Test
	@DisplayName("a recovered HUD clears the streak")
	void recoveryResetsTheStreak() {
		HudCacheDetector detector = new HudCacheDetector();
		// Two throttled windows, then healthy frames, then two more throttled:
		// never three in a row, so nothing is reported.
		long at = 0;
		assertFalse(run(detector, 20, 120, 4.2, at));
		at += (long) (4.2 * SECOND);
		assertFalse(run(detector, 120, 120, 6, at));
		at += 6 * SECOND;
		assertFalse(run(detector, 20, 120, 4.2, at));
	}

	// Without a frame rate there is nothing to compare against, so the detector
	// must hold its tongue rather than guess.
	@Test
	@DisplayName("no frame rate means no verdict")
	void withoutAFrameRateNothingIsClaimed() {
		HudCacheDetector detector = new HudCacheDetector();
		assertFalse(run(detector, 20, 0, 30, 0), "a zero frame rate proves nothing");
	}
}
