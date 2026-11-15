package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientActivityCadenceTest {
	private static final long MINUTE = 60_000L;

	@Test void successRegistersAccountOnceAcrossReconnectAndTokenChanges() {
		var clock = new ClientActivityCadence();
		var first = clock.begin("account-a", "token-a", 0);
		assertNotNull(first);
		assertNull(clock.begin("account-a", "token-a", 0));
		clock.complete(first, 204, 0);
		clock.pause();
		// A registered account never asks again, however long it runs for.
		for (int tick = 0; tick < 1_000; tick++) assertNull(clock.begin("account-a", "new-token", tick * MINUTE));
		assertNotNull(clock.begin("account-b", "token-b", 0));
	}

	@Test void teardownAndAccountChangesIgnoreStaleCompletion() {
		var clock = new ClientActivityCadence();
		var a = clock.begin("a", "token-a", 0);
		clock.pause();
		var b = clock.begin("b", "token-b", 0);
		clock.complete(a, 204, 0);
		assertNull(clock.begin("b", "token-b", 0));
		clock.complete(b, 204, 0);
		assertNotNull(clock.begin("a", "renewed-a", 0), "Stale success must not register a later account");
		clock.pause();
		assertNull(clock.begin("", "token-a", 0));
		assertNull(clock.begin("a", "", 0));
	}

	@Test void permanentRefusalsAreNeverRetriedForTheSameSession() {
		// Asking again cannot change an answer about who the caller is, so these
		// must stay silent for the life of the token.
		for (int status : new int[]{401, 403, 404}) {
			var clock = new ClientActivityCadence();
			clock.complete(clock.begin("a", "token", 0), status, 0);
			clock.pause();
			for (int tick = 0; tick < 1_000; tick++) assertNull(clock.begin("a", "token", tick * MINUTE),
				"status " + status + " must not be retried");
			assertNotNull(clock.begin("a", "renewed-token", 0), "a new session deserves a fresh attempt");
		}
	}

	@Test void transientFailuresRetryOnceTheBackoffElapses() {
		// The registration is the only thing that can create the analytics row, so a
		// refusal or a server fault must not cost the account its visibility.
		for (int status : new int[]{0, 429, 500, 502, 503, 504}) {
			var clock = new ClientActivityCadence();
			var first = clock.begin("a", "token", 0);
			assertNotNull(first);
			clock.complete(first, status, 0);
			assertNull(clock.begin("a", "token", 29_999), "status " + status + " retried too early");
			var retry = clock.begin("a", "token", 30_000);
			assertNotNull(retry, "status " + status + " was never retried");
			clock.complete(retry, 204, 30_000);
			assertNull(clock.begin("a", "token", 10 * MINUTE), "success must end the retries");
		}
	}

	@Test void repeatedFailuresBackOffAndStayCapped() {
		var clock = new ClientActivityCadence();
		long now = 0;
		for (long expected : new long[]{30_000, 60_000, 120_000, 240_000, 480_000, 900_000, 900_000}) {
			var ticket = clock.begin("a", "token", now);
			assertNotNull(ticket, "a transient failure must always leave a later attempt available");
			clock.complete(ticket, 503, now);
			assertNull(clock.begin("a", "token", now + expected - 1),
				"attempt was allowed before " + expected + "ms had passed");
			now += expected;
		}
		// Four requests an hour is the worst a permanently failing client can cost.
		assertNotNull(clock.begin("a", "token", now));
	}

	@Test void onlyOneRequestIsOutstandingAtATime() {
		var clock = new ClientActivityCadence();
		var ticket = clock.begin("a", "token", 0);
		assertNotNull(ticket);
		// While an attempt is in flight the backoff has not been set yet, so the
		// pending guard is the only thing preventing a request on every tick.
		for (int tick = 0; tick < 100; tick++) assertNull(clock.begin("a", "token", tick * MINUTE));
		clock.complete(ticket, 503, 0);
		assertNotNull(clock.begin("a", "token", MINUTE));
	}

	@Test void backendRetryFloorCanExceedTheLocalBackoffCeiling() {
		var clock = new ClientActivityCadence();
		clock.complete(clock.begin("a", "token", 0), 429, 100, 3_600_000);
		assertNull(clock.begin("a", "token", 3_600_099));
		assertNotNull(clock.begin("a", "token", 3_600_100));
	}

	@Test void shorterServerHintCannotReduceTheLocalBackoff() {
		var clock = new ClientActivityCadence();
		clock.complete(clock.begin("a", "token", 0), 503, 100, 1_000);
		assertNull(clock.begin("a", "token", 30_099));
		assertNotNull(clock.begin("a", "token", 30_100));
	}
}
