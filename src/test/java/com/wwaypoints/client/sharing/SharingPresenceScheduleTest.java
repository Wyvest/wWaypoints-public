package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SharingPresenceScheduleTest {
	private static final SharingWorldContext ALONE = world("Host");
	private static final SharingWorldContext TOGETHER = world("Host", "Guest");

	@Test void aJoiningPlayerPublishesBeforeTheNextThirtySecondHeartbeat() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		assertNotEquals(0, initial);
		schedule.completed(initial, true, 50);
		assertEquals(0, schedule.begin(ALONE, 500));
		assertEquals(0, schedule.begin(TOGETHER, 500));
		long joined = schedule.begin(TOGETHER, 2_000);
		assertNotEquals(0, joined);
		schedule.completed(joined, true, 2_050);
		assertEquals(0, schedule.begin(TOGETHER, 31_999));
		assertNotEquals(0, schedule.begin(TOGETHER, 32_000));
	}

	@Test void changesDuringRequestArePublishedOnCompletionWithoutOverlappingRequests() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		assertEquals(0, schedule.begin(TOGETHER, 1_000));
		schedule.completed(initial, true, 2_100);
		assertNotEquals(0, schedule.begin(TOGETHER, 2_100));
	}

	@Test void rapidChurnAndFailedRequestsDoNotFloodTheBackend() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		schedule.completed(initial, true, 10);
		assertEquals(0, schedule.begin(TOGETHER, 100));
		assertEquals(0, schedule.begin(TOGETHER, 1_999));
		long update = schedule.begin(TOGETHER, 2_000);
		assertNotEquals(0, update);
		schedule.completed(update, false, 2_050);
		assertEquals(0, schedule.begin(TOGETHER, 3_049));
		assertNotEquals(0, schedule.begin(TOGETHER, 3_050));
	}

	@Test void oldCompletionCannotReleaseANewWorldsRequest() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		schedule.clear();
		long current = schedule.begin(TOGETHER, 10);
		schedule.completed(initial, true, 11);
		assertEquals(0, schedule.begin(ALONE, 1_000));
		schedule.completed(current, true, 2_010);
		assertNotEquals(0, schedule.begin(ALONE, 2_010));
	}

	@Test void locationChangesDoNotWaitForRosterBatching() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		schedule.completed(initial, true, 10);
		var changed = new SharingWorldContext("server", "other-world", "dimension", "instance", List.of("Host"));
		assertNotEquals(0, schedule.begin(changed, 11));
	}

	@Test void intermediateRosterChangesCollapseToLatestWithoutDelayingHeartbeat() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		schedule.completed(initial, true, 10);
		assertEquals(0, schedule.begin(TOGETHER, 500));
		assertEquals(0, schedule.begin(world("Host", "Third"), 1_000));
		assertEquals(0, schedule.begin(ALONE, 2_000));
		assertNotEquals(0, schedule.begin(ALONE, 30_000));
	}

	private static SharingWorldContext world(String... players) {
		return new SharingWorldContext("server", "world", "dimension", "instance", List.of(players));
	}
}
