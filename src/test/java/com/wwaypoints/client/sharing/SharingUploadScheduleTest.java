package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharingUploadScheduleTest {
	@Test
	void hintCannotOvertakeDirtyBatchButContinuousEditsYieldWithinTwoSeconds() {
		var schedule = new SharingUploadSchedule();
		schedule.changed(1_000);
		assertTrue(schedule.deferRefresh(1_025, 1_020, false));
		assertFalse(schedule.ready(1_025));
		schedule.changed(2_900);
		assertTrue(schedule.deferRefresh(3_019, 1_020, false));
		assertFalse(schedule.deferRefresh(3_020, 1_020, false));
		assertFalse(schedule.deferRefresh(1_100, 1_020, true));
		schedule.consumed();
		assertFalse(schedule.deferRefresh(1_100, 1_020, false));
	}
	@Test
	void readyUploadCanProceedWithoutRefreshButWaitsForInflightWorkAndConflictRecovery() {
		var schedule = new SharingUploadSchedule();
		schedule.changed(0);
		assertFalse(schedule.canUpload(99, false, false));
		assertTrue(schedule.canUpload(100, false, false));
		assertFalse(schedule.canUpload(100, true, false));
		assertFalse(schedule.canUpload(100, false, true));
		assertTrue(schedule.canUpload(500, false, false));
		schedule.consumed();
		assertFalse(schedule.canUpload(501, false, false));
	}
	@Test
	void rapidEditsCoalesceWithoutStarvingContinuousInput() {
		var schedule = new SharingUploadSchedule();
		schedule.changed(0);
		schedule.changed(90);
		assertFalse(schedule.ready(99));
		assertTrue(schedule.ready(100));
		assertEquals(2000L, schedule.queuedMs(2000));
		schedule.consumed();
		assertEquals(0L, schedule.queuedMs(2001));
		assertFalse(schedule.ready(101));
		// An edit after an upload has started must get its own subsequent upload.
		schedule.changed(110);
		assertTrue(schedule.ready(210));
		assertEquals(100L, schedule.queuedMs(210));
	}
}
