package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShareRecipientRefreshTest {
	@Test
	void refreshesFourSecondsAfterCompletionAndNeverWhileHiddenOrBusy() {
		var schedule = new ShareRecipientRefresh.Schedule();
		assertFalse(schedule.ready(10_000, true, false));
		schedule.finished(10_000, true);
		assertFalse(schedule.ready(13_999, true, false));
		assertTrue(schedule.ready(14_000, true, false));
		assertFalse(schedule.ready(14_000, false, false));
		assertFalse(schedule.ready(14_000, true, true));
		schedule.finished(16_000, true);
		assertFalse(schedule.ready(19_999, true, false));
		assertTrue(schedule.ready(20_000, true, false));
	}

	@Test
	void failedLoadsWaitFiveSecondsAndRecoverToNormalCadence() {
		var schedule = new ShareRecipientRefresh.Schedule();
		schedule.finished(1_000, false);
		assertFalse(schedule.ready(5_999, true, false));
		assertTrue(schedule.ready(6_000, true, false));
		schedule.finished(6_500, true);
		assertFalse(schedule.ready(10_499, true, false));
		assertTrue(schedule.ready(10_500, true, false));
	}
}
