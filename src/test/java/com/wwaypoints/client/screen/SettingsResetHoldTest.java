package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsResetHoldTest {
    @Test void requiresThreeContinuousSecondsAndCompletesOnlyOnce() {
        var hold = new SettingsResetHold();
        assertFalse(hold.complete(10_000));
        hold.start(500);
        assertEquals(3_000, hold.remainingMs(500));
        assertFalse(hold.complete(3_499));
        assertEquals(1, hold.remainingMs(3_499));
        assertTrue(hold.complete(3_500));
        assertFalse(hold.complete(5_000));
    }

    @Test void releaseOrLeavingTheButtonRequiresAFreshHold() {
        var hold = new SettingsResetHold();
        hold.start(0);
        assertEquals(0.5F, hold.progress(1_500));
        hold.cancel();
        assertEquals(0.0F, hold.progress(3_000));
        assertFalse(hold.complete(3_000));
        hold.start(4_000);
        assertFalse(hold.complete(6_999));
        assertTrue(hold.complete(7_000));
    }
}
