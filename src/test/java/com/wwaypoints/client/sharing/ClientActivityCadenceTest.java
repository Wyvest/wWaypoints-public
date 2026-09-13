package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class ClientActivityCadenceTest {
	@Test void successfulReportsAreHourlyDespiteReconnectOrTokenRefresh() {
		var clock = new ClientActivityCadence();
		var first = clock.poll("account-a", "token-a", 0);
		assertNotNull(first);
		assertNull(clock.poll("account-a", "token-a", 100));
		clock.complete(first, 204, 100);
		clock.pause();
		assertNull(clock.poll("account-a", "new-token", ClientActivityCadence.HOUR));
		assertNotNull(clock.poll("account-a", "new-token", ClientActivityCadence.HOUR + 100));
	}
	@Test void teardownAndAccountChangesIgnoreStaleCompletion() {
		var clock = new ClientActivityCadence();
		var a = clock.poll("a", "token-a", 0);
		clock.pause();
		var b = clock.poll("b", "token-b", 10);
		clock.complete(a, 204, 11);
		assertNull(clock.poll("b", "token-b", 12));
		clock.complete(b, 204, 20);
		assertNull(clock.poll("a", "token-a", 30));
		assertNull(clock.poll("", "token-a", 40));
		assertNull(clock.poll("a", "", 50));
	}
	@Test void failuresBackOffAndOldBackendWaitsAnHour() {
		var clock = new ClientActivityCadence();
		long now = 0;
		for (long minutes : new long[]{1, 5, 15, 60, 60}) {
			var ticket = clock.poll("a", "t", now);
			assertNotNull(ticket);
			clock.complete(ticket, 503, now);
			long delay = TimeUnit.MINUTES.toNanos(minutes);
			assertNull(clock.poll("a", "t", now + delay - 1));
			now += delay;
		}
		var old = clock.poll("a", "t", now);
		clock.complete(old, 404, now);
		assertNull(clock.poll("a", "t", now + ClientActivityCadence.HOUR - 1));
		assertNotNull(clock.poll("a", "t", now + ClientActivityCadence.HOUR));
	}
	@Test void authorizationFailureDoesNotInitiateRetriesUntilAuthChanges() {
		for (int status : new int[]{401, 403}) {
			var clock = new ClientActivityCadence();
			clock.complete(clock.poll("a", "expired", 0), status, 1);
			clock.pause();
			assertNull(clock.poll("a", "expired", ClientActivityCadence.HOUR * 2));
			assertNotNull(clock.poll("a", "renewed", ClientActivityCadence.HOUR * 2));
		}
	}
	@Test void monotonicClockWrapDoesNotLoseTheDeadline() {
		var clock = new ClientActivityCadence();
		long start = Long.MAX_VALUE - 10;
		clock.complete(clock.poll("a", "t", start), 204, start);
		assertNull(clock.poll("a", "t", start + ClientActivityCadence.HOUR - 1));
		assertNotNull(clock.poll("a", "t", start + ClientActivityCadence.HOUR));
	}
}
