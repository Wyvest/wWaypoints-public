package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SharingPresenceScheduleTest {
	private static final SharingWorldContext ALONE = world("Host");
	private static final SharingWorldContext TOGETHER = world("Host", "Guest");

	@Test void visibilityChangePublishesOnceThenDaysOfIdleTimeProduceNoRequests() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		assertNotEquals(0, initial);
		schedule.completed(initial, true, 50);
		assertEquals(0, schedule.begin(ALONE, 500));
		long joined = schedule.begin(TOGETHER, 500);
		assertNotEquals(0, joined, "a joining player changes the backend's visibility evidence");
		schedule.completed(joined, true, 550);
		for (long now : new long[]{2_000, 30_000, 32_000, 600_000, 86_400_000}) {
			assertEquals(0, schedule.begin(TOGETHER, now));
		}
	}

	@Test void changesDuringRequestArePublishedOnCompletionWithoutOverlappingRequests() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		assertEquals(0, schedule.begin(TOGETHER, 1_000));
		schedule.completed(initial, true, 2_100);
		long joined = schedule.begin(TOGETHER, 2_100);
		assertNotEquals(0, joined);
		assertEquals(0, schedule.begin(TOGETHER, 2_101), "the visibility update cannot overlap itself");
		schedule.completed(joined, true, 2_150);
		assertEquals(0, schedule.begin(TOGETHER, 86_400_000));
	}

	@Test void failedVisibilityPublicationRetriesWithoutOverlappingRequests() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		schedule.completed(initial, true, 10);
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
		long current = schedule.begin(elsewhere(), 10);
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

	@Test void intermediateVisibilityChangesCoalesceToTheLatestAfterPendingPublication() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		assertEquals(0, schedule.begin(TOGETHER, 500));
		assertEquals(0, schedule.begin(world("Host", "Third"), 1_000));
		schedule.completed(initial, true, 1_100);
		var latest = world("Host", "Third", "Guest");
		long publication = schedule.begin(latest, 2_000);
		assertNotEquals(0, publication);
		schedule.completed(publication, true, 2_010);
		assertEquals(0, schedule.begin(latest, 30_000));
		assertEquals(0, schedule.begin(latest, 86_400_000));
	}

	@Test void transientVisibilityChangesThatReturnToAcknowledgedDataNeedNoPublication() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		assertEquals(0, schedule.begin(TOGETHER, 500));
		assertEquals(0, schedule.begin(world("Host", "Third"), 1_000));
		schedule.completed(initial, true, 1_100);
		assertEquals(0, schedule.begin(ALONE, 2_000));
		assertEquals(0, schedule.begin(ALONE, 86_400_000));
	}

	@Test void repeatedFailuresStopPublishingTheSameContextUntilItsDataChanges() {
		var schedule = new SharingPresenceSchedule();
		long at = 0;
		for (int attempt = 1; attempt <= SharingPresenceSchedule.MAX_ATTEMPTS; attempt++) {
			long request = schedule.begin(ALONE, at);
			assertNotEquals(0, request, "attempt " + attempt + " should still be published");
			schedule.completed(request, false, at, 0);
			at += 1_000;
		}
		// The fifth failure abandons this context until new semantic data arrives.
		assertEquals(0, schedule.begin(ALONE, at));
		assertEquals(0, schedule.begin(ALONE, at + 60_000));
		assertEquals(0, schedule.begin(ALONE, at + 86_400_000));
		at += 86_520_000;
		for (int attempt = 1; attempt <= SharingPresenceSchedule.MAX_ATTEMPTS; attempt++) {
			long request = schedule.begin(TOGETHER, at);
			assertNotEquals(0, request, "new visibility data gets a fresh bounded allowance");
			schedule.completed(request, false, at, 0);
			at += 1_000;
		}
		assertEquals(0, schedule.begin(TOGETHER, at + 86_400_000));
	}

	@Test void newVisibilityResetsTheFailureAllowanceBeforeExhaustion() {
		var schedule = new SharingPresenceSchedule();
		long at = 0;
		for (int attempt = 0; attempt < SharingPresenceSchedule.MAX_ATTEMPTS - 1; attempt++) {
			schedule.completed(schedule.begin(ALONE, at), false, at);
			at += 1_000;
		}
		for (int attempt = 0; attempt < SharingPresenceSchedule.MAX_ATTEMPTS; attempt++) {
			long request = schedule.begin(TOGETHER, at);
			assertNotEquals(0, request, "changed visibility has its own full retry allowance");
			schedule.completed(request, false, at);
			at += 1_000;
		}
		assertEquals(0, schedule.begin(TOGETHER, at));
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
		assertEquals(0, schedule.begin(ALONE, at), "success does not schedule another request");
		// The counter reset, so the allowance is whole again rather than one attempt from exhaustion.
		for (int attempt = 0; attempt < SharingPresenceSchedule.MAX_ATTEMPTS; attempt++) {
			long request = schedule.begin(elsewhere(), at);
			assertNotEquals(0, request, "attempt " + attempt + " after a success");
			schedule.completed(request, false, at, 0);
			at += 1_000;
		}
		assertEquals(0, schedule.begin(elsewhere(), at), "the fresh allowance is now spent too");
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

	@Test void idlePresenceHasNoDisconnectedPollingFallback() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0);
		assertNotEquals(0, initial, "the first publish establishes where the client is");
		schedule.completed(initial, true, 50);

		// Days of standing still must not produce a single request.
		for (long now : new long[]{31_000, 60_000, 600_000, 86_400_000}) {
			assertEquals(0, schedule.begin(ALONE, now),
				"socket state cannot turn idle time into a heartbeat at " + now);
		}
	}

	@Test void movingIsStillPublishedImmediatelyAfterAcknowledgement() {
		var schedule = new SharingPresenceSchedule();
		schedule.completed(schedule.begin(ALONE, 0), true, 50);
		var elsewhere = new SharingWorldContext("server", "other-world", "dimension", "instance", List.of("Host"));
		assertNotEquals(0, schedule.begin(elsewhere, 1_000),
			"a new location is new information regardless of the stream");
	}

	@Test void visibilityChangesPublishWithoutWaitingForARecipientPicker() {
		var schedule = new SharingPresenceSchedule();
		schedule.completed(schedule.begin(ALONE, 0), true, 50);
		// Mutual visibility authorizes sharing even when the host's picker stays closed.
		long joined = schedule.begin(TOGETHER, 10_000);
		assertNotEquals(0, joined);
		schedule.completed(joined, true, 10_010);
		assertEquals(0, schedule.begin(TOGETHER, 100_000));
	}

	@Test void lifecycleResetRepublishesTheLocationOnce() {
		var schedule = new SharingPresenceSchedule();
		schedule.completed(schedule.begin(ALONE, 0), true, 50);
		assertEquals(0, schedule.begin(ALONE, 86_400_000));
		schedule.clear();
		long registration = schedule.begin(ALONE, 86_400_001);
		assertNotEquals(0, registration);
		schedule.completed(registration, true, 86_400_002);
		assertEquals(0, schedule.begin(ALONE, 172_800_000));
	}

	@Test void theFirstPublishRegistersLocationWithoutNeedingPriorSocketState() {
		var schedule = new SharingPresenceSchedule();
		// Nothing has been published yet, so the backend has no context at all and
		// an open socket cannot supply one.
		assertNotEquals(0, schedule.begin(ALONE, 5_000));
	}

	private static SharingWorldContext elsewhere() {
		return new SharingWorldContext("server", "other-world", "dimension", "instance", List.of("Host"));
	}

	private static SharingWorldContext world(String... players) {
		return new SharingWorldContext("server", "world", "dimension", "instance", List.of(players));
	}

	/**
	 * A busy server changes the tab list constantly, and each change used to be a
	 * request. The backend now says how far apart those may be.
	 */
	@Test void tabListChurnIsSpacedByTheBackendsPaceButMovingIsNever() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0, 15_000);
		assertNotEquals(0, initial);
		schedule.completed(initial, true, 100);
		assertEquals(0, schedule.begin(TOGETHER, 5_000, 15_000), "a tab-list-only change inside the spacing was published");
		assertEquals(0, schedule.begin(TOGETHER, 14_999, 15_000));
		long joined = schedule.begin(TOGETHER, 15_000, 15_000);
		assertNotEquals(0, joined, "the held-back change was lost");
		schedule.completed(joined, true, 15_100);

		// Changing world or dimension is the change other players actually need.
		var elsewhere = new SharingWorldContext("server", "other-world", "dimension", "instance", List.of("Host"));
		assertNotEquals(0, schedule.begin(elsewhere, 15_200, 15_000), "a move was held back by the tab-list spacing");
	}

	@Test void aFailedPublicationRetriesWithoutWaitingOutTheSpacing() {
		var schedule = new SharingPresenceSchedule();
		long initial = schedule.begin(ALONE, 0, 45_000);
		schedule.completed(initial, false, 10);
		assertNotEquals(0, schedule.begin(ALONE, 1_100, 45_000), "a failure must be retried on the failure schedule");
	}

	@Test void aFailedPublicationWaitsForTheBackendsRetryFloor() {
		try {
			var schedule = new SharingPresenceSchedule();
			long initial = schedule.begin(ALONE, 0);
			SharingStreamPace.publish(new SharingStreamPace(5_000, 3_000, 5_000, 3_000, 350, 8_000));
			schedule.completed(initial, false, 100);
			assertEquals(0, schedule.begin(ALONE, 8_099), "retried inside the backend's retry floor");
			assertNotEquals(0, schedule.begin(ALONE, 8_100));
		} finally {
			SharingStreamPace.reset();
		}
	}
}
