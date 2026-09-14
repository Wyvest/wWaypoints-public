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
		long joined = schedule.begin(TOGETHER, 500);
		assertNotEquals(0, joined);
		schedule.completed(joined, true, 550);
		assertEquals(0, schedule.begin(TOGETHER, 30_499));
		assertNotEquals(0, schedule.begin(TOGETHER, 30_500));
	}

	@Test void changesDuringRequestArePublishedOnCompletionWithoutOverlappingRequests() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		assertEquals(0, schedule.begin(TOGETHER, 1_000));
		schedule.completed(initial, true, 1_100);
		assertNotEquals(0, schedule.begin(TOGETHER, 1_100));
	}

	@Test void rapidChurnAndFailedRequestsDoNotFloodTheBackend() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		schedule.completed(initial, true, 10);
		assertEquals(0, schedule.begin(TOGETHER, 100));
		long update = schedule.begin(TOGETHER, 250);
		assertNotEquals(0, update);
		schedule.completed(update, false, 300);
		assertEquals(0, schedule.begin(TOGETHER, 1_299));
		assertNotEquals(0, schedule.begin(TOGETHER, 1_300));
	}

	@Test void oldCompletionCannotReleaseANewWorldsRequest() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		schedule.clear();
		long current = schedule.begin(TOGETHER, 10);
		schedule.completed(initial, true, 11);
		assertEquals(0, schedule.begin(ALONE, 1_000));
		schedule.completed(current, true, 1_001);
		assertNotEquals(0, schedule.begin(ALONE, 1_001));
	}

	private static SharingWorldContext world(String... players) {
		return new SharingWorldContext("server", "world", "dimension", "instance", List.of(players));
	}
}
