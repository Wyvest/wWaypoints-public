package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PartyRecoveryScheduleTest {
	@Test
	void repeatedFailuresConsumeTheRecoveryBudgetEvenWhenCloudReadsAreAllowed() {
		var recovery = new PartyRecoverySchedule();
		assertTrue(recovery.completed(recovery.started(), true));
		assertTrue(recovery.completed(recovery.started(), true));
		assertFalse(recovery.completed(recovery.started(), true));
		assertFalse(recovery.completed(recovery.started(), true));
		assertTrue(recovery.canRead(false, true, false));
	}
	@Test
	void freeShellCanRecoverOnStartupAndEachHintWithoutRecurringPolling() {
		var recovery = new PartyRecoverySchedule();
		assertTrue(recovery.canRead(true, false, false));
		recovery.completed(recovery.started(), false);
		assertFalse(recovery.canRead(true, false, false));
		recovery.request();
		recovery.request();
		assertTrue(recovery.canRead(true, false, false));
		recovery.completed(recovery.started(), false);
		assertFalse(recovery.canRead(true, false, false));
	}

	@Test
	void hintDuringReadRemainsAvailableAndCloudPartiesKeepRefreshing() {
		var recovery = new PartyRecoverySchedule();
		long pending = recovery.started();
		recovery.request();
		recovery.completed(pending, false);
		assertTrue(recovery.canRead(true, false, false));
		recovery.completed(recovery.started(), false);
		assertTrue(recovery.canRead(false, false, false));
		assertTrue(recovery.canRead(true, true, false));
		assertTrue(recovery.canRead(true, false, true));
		assertFalse(recovery.canRead(true, false, false));
	}

	@Test
	void failedFreeShellRecoveryStopsAfterThreeAttemptsUntilAnotherHint() {
		var recovery = new PartyRecoverySchedule();
		assertTrue(recovery.completed(recovery.started(), true));
		assertTrue(recovery.completed(recovery.started(), true));
		assertFalse(recovery.completed(recovery.started(), true));
		assertFalse(recovery.canRead(true, false, false));
		recovery.request();
		assertTrue(recovery.canRead(true, false, false));
	}
}
