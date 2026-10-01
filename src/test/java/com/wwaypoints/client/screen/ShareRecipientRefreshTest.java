package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShareRecipientRefreshTest {
	@Test
	void refreshesOnlyForANewRevisionAndNeverWhileHiddenOrBusy() {
		var schedule = new ShareRecipientRefresh.Schedule();
		assertFalse(schedule.ready(1, true, false), "Opening performs the initial read explicitly");
		schedule.started(1);
		for (int tick = 0; tick < 10_000; tick++) assertFalse(schedule.ready(1, true, false));
		assertTrue(schedule.ready(2, true, false));
		assertFalse(schedule.ready(2, false, false));
		assertFalse(schedule.ready(2, true, true));
		schedule.started(2);
		assertFalse(schedule.ready(2, true, false));
		assertTrue(schedule.ready(3, true, false));
	}

	@Test
	void startingAReadConsumesOnlyItsRevisionRegardlessOfSuccess() {
		var schedule = new ShareRecipientRefresh.Schedule();
		schedule.started(8);
		assertFalse(schedule.ready(8, true, false), "Failed reads do not create a retry timer");
		assertFalse(schedule.ready(9, true, true));
		assertTrue(schedule.ready(9, true, false), "An event arriving during the read is not lost");
		schedule.started(9);
		assertFalse(schedule.ready(9, true, false));
	}
}
