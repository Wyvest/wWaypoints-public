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

	@Test void repeatedFailuresStopPublishingTheSameLocation() {
		var schedule = new SharingPresenceSchedule();
		long at = 0;
		for (int attempt = 1; attempt <= SharingPresenceSchedule.MAX_ATTEMPTS; attempt++) {
			long request = schedule.begin(ALONE, at);
			assertNotEquals(0, request, "attempt " + attempt + " should still be published");
			schedule.completed(request, false, at, 0);
			at += 1_000;
		}
		// The fifth failure abandons this location: no later tick may publish it again.
		assertEquals(0, schedule.begin(ALONE, at));
		assertEquals(0, schedule.begin(ALONE, at + 60_000));
		assertEquals(0, schedule.begin(TOGETHER, at + 120_000), "roster churn must not revive an abandoned location");
	}

	@Test void movingSomewhereElseResumesPublishingAfterExhaustion() {
		var schedule = new SharingPresenceSchedule();
		long at = 0;
		for (int attempt = 0; attempt < SharingPresenceSchedule.MAX_ATTEMPTS; attempt++) {
			schedule.completed(schedule.begin(ALONE, at), false, at, 0);
			at += 1_000;
		}
		assertEquals(0, schedule.begin(ALONE, at));
		var elsewhere = new SharingWorldContext("server", "other-world", "dimension", "instance", List.of("Host"));
		assertNotEquals(0, schedule.begin(elsewhere, at), "a new location is new information");
	}

	@Test void aSuccessfulPublishClearsEarlierFailures() {
		var schedule = new SharingPresenceSchedule();
		long at = 0;
		for (int attempt = 0; attempt < SharingPresenceSchedule.MAX_ATTEMPTS - 1; attempt++) {
			schedule.completed(schedule.begin(ALONE, at), false, at, 0);
			at += 1_000;
		}
		schedule.completed(schedule.begin(ALONE, at), true, at, 0);
		at += 30_000;
		// The counter reset, so the allowance is whole again rather than one attempt from exhaustion.
		for (int attempt = 0; attempt < SharingPresenceSchedule.MAX_ATTEMPTS; attempt++) {
			long request = schedule.begin(ALONE, at);
			assertNotEquals(0, request, "attempt " + attempt + " after a success");
			schedule.completed(request, false, at, 0);
			at += 1_000;
		}
		assertEquals(0, schedule.begin(ALONE, at), "the fresh allowance is now spent too");
	}

	@Test void theServersRetryAfterHintIsHonouredWhenItIsLongerThanTheLocalDelay() {
		var schedule = new SharingPresenceSchedule();
		long request = schedule.begin(ALONE, 0);
		// The backend asked for two seconds; the local retry alone would have been one.
		schedule.completed(request, false, 0, 2_000);
		assertEquals(0, schedule.begin(ALONE, 1_000), "must not answer sooner than the server asked");
		assertEquals(0, schedule.begin(ALONE, 1_999));
		assertNotEquals(0, schedule.begin(ALONE, 2_000));
	}

	@Test void aShorterServerHintNeverShortensTheLocalRetry() {
		var schedule = new SharingPresenceSchedule();
		schedule.completed(schedule.begin(ALONE, 0), false, 0, 10);
		assertEquals(0, schedule.begin(ALONE, 999));
		assertNotEquals(0, schedule.begin(ALONE, 1_000));
	}

	@Test void clearingRestoresTheFullRetryAllowance() {
		var schedule = new SharingPresenceSchedule();
		long at = 0;
		for (int attempt = 0; attempt < SharingPresenceSchedule.MAX_ATTEMPTS; attempt++) {
			schedule.completed(schedule.begin(ALONE, at), false, at, 0);
			at += 1_000;
		}
		assertEquals(0, schedule.begin(ALONE, at));
		schedule.clear();
		assertNotEquals(0, schedule.begin(ALONE, at), "a new world or sign-in starts over");
	}

	// An open event stream already proves the client is present, and the instance
	// holding that socket re-marks the row for everybody. Repeating the claim over
	// HTTP every thirty seconds told the backend nothing it did not know, and at
	// fifteen hundred clients it was fifty requests a second.
	@Test void anOpenStreamStopsTheIdleHeartbeatEntirely() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0, true);
		assertNotEquals(0, initial, "the first publish establishes where the client is");
		schedule.completed(initial, true, 50);

		// Days of standing still must not produce a single request.
		for (long now : new long[]{31_000, 60_000, 600_000, 86_400_000}) {
			assertEquals(0, schedule.begin(ALONE, now, true),
				"a live stream owes no heartbeat at " + now);
		}
	}

	@Test void movingIsStillPublishedImmediatelyWithAStream() {
		var schedule = new SharingPresenceSchedule();
		schedule.completed(schedule.begin(ALONE, 0, true), true, 50);
		var elsewhere = new SharingWorldContext("server", "other-world", "dimension", "instance", List.of("Host"));
		assertNotEquals(0, schedule.begin(elsewhere, 1_000, true),
			"a new location is new information regardless of the stream");
	}

	@Test void tabListChurnStopsWhileTheStreamIsAlive() {
		var schedule = new SharingPresenceSchedule();
		schedule.completed(schedule.begin(ALONE, 0, true), true, 50);
		// Same place, different people visible: not liveness, and the picker sends
		// its own list, so this must not become a request.
		assertEquals(0, schedule.begin(TOGETHER, 10_000, true));
		assertEquals(0, schedule.begin(TOGETHER, 100_000, true));
	}

	// Without a stream there is nothing proving the client is there, so the
	// heartbeat has to behave exactly as it always did.
	@Test void losingTheStreamRestoresTheHeartbeat() {
		var schedule = new SharingPresenceSchedule();
		schedule.completed(schedule.begin(ALONE, 0, false), true, 50);
		assertEquals(0, schedule.begin(ALONE, 29_999, false));
		assertNotEquals(0, schedule.begin(ALONE, 30_000, false), "the fallback heartbeat must still fire");
	}

	@Test void theFirstPublishHappensEvenWithAStreamAlreadyUp() {
		var schedule = new SharingPresenceSchedule();
		// Nothing has been published yet, so the backend has no context at all and
		// an open socket cannot supply one.
		assertNotEquals(0, schedule.begin(ALONE, 5_000, true));
	}

	private static SharingWorldContext world(String... players) {
		return new SharingWorldContext("server", "world", "dimension", "instance", List.of(players));
	}
}
