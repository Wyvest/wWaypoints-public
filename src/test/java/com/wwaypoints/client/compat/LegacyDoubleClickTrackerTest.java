package com.wwaypoints.client.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacyDoubleClickTrackerTest {
	@Test
	void matchesMinecraftTimingButtonAndHandledClickRules() {
		LegacyDoubleClickTracker tracker = new LegacyDoubleClickTracker();
		Object screen = new Object();

		assertFalse(tracker.isDoubleClick(1_000L, 0, screen));
		tracker.recordHandledClick(1_000L, 0, screen);
		assertTrue(tracker.isDoubleClick(1_249L, 0, screen));
		assertFalse(tracker.isDoubleClick(1_250L, 0, screen));
		assertFalse(tracker.isDoubleClick(1_100L, 1, screen));
	}

	@Test
	void switchingScreensBreaksTheClickSequence() {
		LegacyDoubleClickTracker tracker = new LegacyDoubleClickTracker();
		Object firstScreen = new Object();
		Object secondScreen = new Object();

		tracker.recordHandledClick(1_000L, 0, firstScreen);
		assertFalse(tracker.isDoubleClick(1_100L, 0, secondScreen));
		tracker.recordHandledClick(1_100L, 0, secondScreen);
		assertFalse(tracker.isDoubleClick(1_200L, 0, firstScreen));
	}

	@Test
	void forwardedDoubleClickContextIsNestedAndRestored() {
		assertNull(InputCompat.legacyDoubleClick());
		boolean result = InputCompat.withLegacyDoubleClick(true, () -> {
			assertEquals(Boolean.TRUE, InputCompat.legacyDoubleClick());
			return InputCompat.withLegacyDoubleClick(false, () -> {
				assertEquals(Boolean.FALSE, InputCompat.legacyDoubleClick());
				return true;
			});
		});

		assertTrue(result);
		assertNull(InputCompat.legacyDoubleClick());
	}
}
