package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MembershipCelebrationClockTest {
	@Test void advancesOnlyAfterStarting() {
		var clock = new MembershipCelebrationClock(MembershipCelebrationTiming.TOTAL_SECONDS);
		clock.advance(1_000_000_000L, true);
		clock.advance(1_050_000_000L, true);
		assertEquals(0, clock.seconds());
		clock.start();
		clock.advance(2_000_000_000L, true);
		clock.advance(2_050_000_000L, true);
		assertEquals(0.05, clock.seconds(), 0.0001);
	}

	@Test void focusReturnDoesNotSkipTheCelebration() {
		var clock = new MembershipCelebrationClock(MembershipCelebrationTiming.TOTAL_SECONDS);
		clock.start();
		clock.advance(1_000_000_000L, true);
		clock.advance(1_050_000_000L, true);
		clock.advance(1_100_000_000L, false);
		clock.advance(60_000_000_000L, true);
		assertEquals(0.05, clock.seconds(), 0.0001);
		clock.advance(60_050_000_000L, true);
		assertEquals(0.1, clock.seconds(), 0.0001);
	}

	@Test void finishesOnceAndClampsLongFrames() {
		var clock = new MembershipCelebrationClock(MembershipCelebrationTiming.TOTAL_SECONDS);
		clock.start();
		clock.advance(1_000_000_000L, true);
		clock.advance(9_000_000_000L, true);
		assertEquals(0.1, clock.seconds(), 0.0001);
		for (int i = 1; i <= 200; i++) clock.advance(9_000_000_000L + i * 50_000_000L, true);
		assertTrue(clock.finished());
		assertEquals(MembershipCelebrationTiming.TOTAL_SECONDS, clock.seconds());
	}
}
