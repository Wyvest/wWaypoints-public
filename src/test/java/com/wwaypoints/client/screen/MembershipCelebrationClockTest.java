package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MembershipCelebrationClockTest {
	@Test void waitsForExplicitContinueAndReplayResets() {
		var clock = new MembershipCelebrationClock();
		clock.advance(1_000_000_000L, true);
		clock.advance(1_050_000_000L, true);
		assertEquals(0, clock.seconds());
		clock.start();
		clock.advance(2_000_000_000L, true);
		clock.advance(2_050_000_000L, true);
		assertEquals(0.05, clock.seconds(), 0.0001);
		clock.start();
		assertEquals(0, clock.seconds());
		clock.reset();
		assertFalse(clock.started());
	}

	@Test void focusReturnDoesNotSkipTheCelebration() {
		var clock = new MembershipCelebrationClock();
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
		var clock = new MembershipCelebrationClock();
		clock.start();
		clock.advance(1_000_000_000L, true);
		clock.advance(9_000_000_000L, true);
		assertEquals(0.1, clock.seconds(), 0.0001);
		for (int i = 1; i <= 100; i++) clock.advance(9_000_000_000L + i * 50_000_000L, true);
		assertTrue(clock.finished());
		assertEquals(MembershipCelebrationClock.DURATION, clock.seconds());
	}
}
