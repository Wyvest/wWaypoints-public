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
		assertFalse(schedule.canUpload(349, false, false));
		assertTrue(schedule.canUpload(350, false, false));
		assertFalse(schedule.canUpload(350, true, false));
		assertFalse(schedule.canUpload(350, false, true));
		assertTrue(schedule.canUpload(500, false, false));
		schedule.consumed();
		assertFalse(schedule.canUpload(501, false, false));
	}
	@Test
	void rapidEditsCoalesceWithoutStarvingContinuousInput() {
		var schedule = new SharingUploadSchedule();
		schedule.changed(0);
		schedule.changed(90);
		assertFalse(schedule.ready(349));
		assertTrue(schedule.ready(350));
		assertEquals(2000L, schedule.queuedMs(2000));
		schedule.consumed();
		assertEquals(0L, schedule.queuedMs(2001));
		assertFalse(schedule.ready(101));
		// An edit after an upload has started must get its own subsequent upload.
		schedule.changed(110);
		assertTrue(schedule.ready(460));
		assertEquals(350L, schedule.queuedMs(460));
	}
}
