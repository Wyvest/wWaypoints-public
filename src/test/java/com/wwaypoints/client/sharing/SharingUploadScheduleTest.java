package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharingUploadScheduleTest {
	@Test void repeatedAdmissionRejectionsPauseUntilAnActualEditOrRebase() {
		var schedule = new SharingUploadSchedule();
		schedule.changed(0);
		var error = new SharingApiClient.SharingApiException(429, "sharing_rate_limited", 2_000);
		for (int attempt = 0; attempt < 3; attempt++) {
			assertTrue(schedule.ready(350 + attempt * 2_000L));
			schedule.consumed();
			assertFalse(schedule.failed(error, 350 + attempt * 2_000L));
		}
		assertTrue(schedule.pending(), "unsent edits remain available");
		assertFalse(schedule.ready(86_400_000));
		schedule.changed(86_400_000);
		assertTrue(schedule.ready(86_400_000));
	}
	@Test void ambiguousServerFailureRequiresReadBeforeAnotherUpload() {
		for (int status : new int[]{500, 502, 503, 504}) {
			var schedule = new SharingUploadSchedule();
			schedule.changed(0);
			schedule.consumed();
			var error = new SharingApiClient.SharingApiException(status, "sharing_service_unavailable", 2_000);
			assertTrue(SharingRetryBackoff.isThrottled(error));
			assertTrue(schedule.failed(error, 100));
			assertFalse(schedule.canUpload(2_100, false, true));
		}
		var schedule = new SharingUploadSchedule();
		assertTrue(schedule.failed(new SharingApiClient.SharingApiException(503, "sharing_limits_unavailable", 2_000), 100));
		assertFalse(schedule.canUpload(2_100, false, true));
	}
	@Test
	void throttledWriteKeepsQueuedEditsAndDeadlineButRealConflictStillRequiresRecovery() {
		var schedule = new SharingUploadSchedule();
		schedule.changed(0);
		schedule.consumed();
		schedule.changed(400); // Another edit while the first write is in flight.
		assertFalse(schedule.failed(new SharingApiClient.SharingApiException(429, "sharing_rate_limited", 5_000), 500));
		schedule.changed(800);
		assertTrue(schedule.pending());
		assertFalse(schedule.canUpload(5_499, false, false));
		assertTrue(schedule.canUpload(5_500, false, false));
		assertTrue(schedule.failed(new SharingApiClient.SharingApiException(409, "revision_conflict"), 5_500));
		assertFalse(schedule.canUpload(5_500, false, true));
	}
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

	@Test void anEditSettlesForAsLongAsTheBackendAsksButNeverLessThanBefore() {
		try {
			var schedule = new SharingUploadSchedule();
			schedule.changed(0);
			assertFalse(schedule.ready(349));
			assertTrue(schedule.ready(350));
			schedule.consumed();
			SharingStreamPace.publish(new SharingStreamPace(5_000, 3_000, 5_000, 3_000, 2_000, 1_000));
			schedule.changed(10_000);
			assertFalse(schedule.ready(11_999), "the backend's longer settle time was ignored");
			assertTrue(schedule.ready(12_000));
			schedule.consumed();
			SharingStreamPace.publish(new SharingStreamPace(5_000, 3_000, 5_000, 3_000, 350, 1_000));
			schedule.changed(20_000);
			assertTrue(schedule.ready(20_350));
		} finally {
			SharingStreamPace.reset();
		}
	}
}
