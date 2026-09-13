package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MembershipCelebrationTimingTest {
	@Test void buildupHasTimeToDevelopBeforeDockingAndReadableConfirmation() {
		assertEquals(0, MembershipCelebrationTiming.effectTime(0));
		assertEquals(0.8, MembershipCelebrationTiming.effectTime(1.2), 1e-9);
		assertEquals(1.6, MembershipCelebrationTiming.effectTime(2.4), 1e-9);
		assertEquals(0, MembershipCelebrationTiming.dock(2.4), 1e-9);
		assertEquals(3.2, MembershipCelebrationTiming.effectTime(3.6), 1e-9);
		assertEquals(0, MembershipCelebrationTiming.dim(3.6), 1e-9);
		assertEquals(1, MembershipCelebrationTiming.dock(3.6), 1e-9);
		for (double t = 3.6; t <= 6.7; t += 0.1)
			assertEquals(1, MembershipCelebrationTiming.messageAlpha(t), 1e-9);
		assertEquals(0, MembershipCelebrationTiming.messageAlpha(7.4), 1e-9);
		assertEquals(1, MembershipCelebrationTiming.exit(7.4), 1e-9);
	}
	@Test void longerConfirmationClockStillPausesOnFocusLoss() {
		var clock = new MembershipCelebrationClock(MembershipCelebrationTiming.TOTAL_SECONDS);
		clock.start();
		for (int i = 1; i <= 42; i++) clock.advance(i * 100_000_000L, true);
		assertFalse(clock.finished());
		double elapsed = clock.seconds();
		clock.advance(5_000_000_000L, false);
		clock.advance(60_000_000_000L, true);
		assertEquals(elapsed, clock.seconds());
		for (int i = 1; i <= 40; i++) clock.advance(60_000_000_000L + i * 100_000_000L, true);
		assertTrue(clock.finished());
	}
}
