package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PushRefreshScheduleTest {
	@Test void successfulReadLeavesNoDeadlineEvenAfterDaysIdle() {
		var schedule = new PushRefreshSchedule();
		assertNull(schedule.begin(0));
		schedule.request(3);
		var read = schedule.begin(0);
		assertEquals(3, read.scope());
		schedule.complete(read, false, 1, 0);
		for (long now : new long[]{3_000, 20_000, 30_000, 300_000, 86_400_000}) assertNull(schedule.begin(now));
	}

	@Test void pushDuringReadSurvivesCompletionAndCoalescesScopes() {
		var schedule = new PushRefreshSchedule();
		schedule.request(1);
		var read = schedule.begin(0);
		schedule.request(2);
		schedule.request(4);
		schedule.complete(read, false, 1, 0);
		assertEquals(6, schedule.begin(1).scope());
	}

	@Test void failedDemandRetriesOnlyThreeTimesAndHonorsServerDelay() {
		var schedule = new PushRefreshSchedule();
		schedule.request(1);
		for (int attempt = 0; attempt < 3; attempt++) {
			long now = attempt * 10_000L;
			var read = schedule.begin(now);
			assertNotNull(read);
			schedule.complete(read, true, now, 10_000);
			assertNull(schedule.begin(now + 9_999));
		}
		assertNull(schedule.begin(86_400_000));
		schedule.request(1);
		assertNotNull(schedule.begin(86_400_000));
	}

	@Test void resetPreventsOldFailuresFromResurrectingReads() {
		var schedule = new PushRefreshSchedule();
		schedule.request(1);
		var read = schedule.begin(0);
		schedule.reset();
		schedule.complete(read, true, 1, 0);
		assertNull(schedule.begin(86_400_000));
	}

	@Test void discoveryCadenceCoalescesHintsWithoutPollingOrLosingTheNewestDemand() {
		var schedule = new PushRefreshSchedule(SharingPlayerDiscovery.REFRESH_INTERVAL_MS);
		schedule.request(1);
		var first = schedule.begin(100);
		assertNotNull(first);
		for (long now = 110; now < 3_100; now += 10) {
			schedule.request(2);
			assertNull(schedule.begin(now));
		}
		schedule.complete(first, false, 200, 0);
		assertEquals(2, schedule.begin(3_100).scope(), "New hints survive the previous completion and share one read");
		assertNull(schedule.begin(100_000), "Cadence alone never generates another request");
	}

	@Test void discoveryCadenceStillHonorsLongerServerBackpressure() {
		var schedule = new PushRefreshSchedule(SharingPlayerDiscovery.REFRESH_INTERVAL_MS);
		schedule.request(1);
		var read = schedule.begin(100);
		schedule.complete(read, true, 200, 10_000);
		assertNull(schedule.begin(3_100));
		assertNull(schedule.begin(10_199));
		assertNotNull(schedule.begin(10_200));
	}

	@Test void theBackendsPaceSpacesConsecutiveReadsWithoutDelayingTheFirst() {
		var schedule = new PushRefreshSchedule();
		schedule.request(1);
		var first = schedule.begin(0, 8_000);
		assertNotNull(first, "the first read after idle must not wait");
		schedule.complete(first, false, 10, 0);
		schedule.request(1);
		assertNull(schedule.begin(7_999, 8_000));
		assertNotNull(schedule.begin(8_000, 8_000));
	}

	@Test void aFixedMinimumStillAppliesWhenThePaceIsShorter() {
		var schedule = new PushRefreshSchedule(3_000);
		schedule.request(1);
		assertNotNull(schedule.begin(0, 1_000));
		schedule.request(1);
		assertNull(schedule.begin(2_999, 1_000));
		assertNotNull(schedule.begin(3_000, 1_000));
	}

	@Test void aFailedReadWaitsForTheBackendsRetryFloor() {
		try {
			var schedule = new PushRefreshSchedule();
			schedule.request(1);
			var read = schedule.begin(0);
			SharingStreamPace.publish(new SharingStreamPace(5_000, 3_000, 5_000, 3_000, 350, 9_000));
			schedule.complete(read, true, 0, 0);
			assertNull(schedule.begin(8_999));
			assertNotNull(schedule.begin(9_000));
		} finally {
			SharingStreamPace.reset();
		}
	}
}
