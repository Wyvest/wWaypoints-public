package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientActivityCadenceTest {
	@Test void successRegistersAccountOnceAcrossReconnectAndTokenChanges() {
		var clock = new ClientActivityCadence();
		var first = clock.begin("account-a", "token-a");
		assertNotNull(first);
		assertNull(clock.begin("account-a", "token-a"));
		clock.complete(first, 204);
		clock.pause();
		for (int tick = 0; tick < 1_000; tick++) assertNull(clock.begin("account-a", "new-token"));
		assertNotNull(clock.begin("account-b", "token-b"));
	}
	@Test void teardownAndAccountChangesIgnoreStaleCompletion() {
		var clock = new ClientActivityCadence();
		var a = clock.begin("a", "token-a");
		clock.pause();
		var b = clock.begin("b", "token-b");
		clock.complete(a, 204);
		assertNull(clock.begin("b", "token-b"));
		clock.complete(b, 204);
		assertNotNull(clock.begin("a", "renewed-a"), "Stale success must not register a later account");
		clock.pause();
		assertNull(clock.begin("", "token-a"));
		assertNull(clock.begin("a", ""));
	}
	@Test void failuresNeverScheduleRepeatedRequestsForTheSameSession() {
		for (int status : new int[]{0, 401, 403, 404, 429, 503}) {
			var clock = new ClientActivityCadence();
			clock.complete(clock.begin("a", "token"), status);
			clock.pause();
			for (int tick = 0; tick < 1_000; tick++) assertNull(clock.begin("a", "token"));
			assertNotNull(clock.begin("a", "renewed-token"));
		}
	}
}
