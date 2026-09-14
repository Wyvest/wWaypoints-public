package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class OneTimeSendAuthorizationTest {
	@TempDir Path temporary;

	@Test void knownPatreonSkipsQuoteAndCapsSendAtZeroWithoutInventingWalletData() {
		var attempt = attempt();
		var quoteCalls = new AtomicInteger();
		var preparation = attempt.prepareAuthorization(true, () -> {
			quoteCalls.incrementAndGet(); return CompletableFuture.completedFuture(quote());
		});
		assertTrue(preparation.isDone());
		assertEquals(0, quoteCalls.get());
		assertEquals(0, attempt.maximumCost());
		assertNull(attempt.quote);
		var plan = new SharingCreditService.Plan(List.of(attempt));
		assertFalse(plan.requiresConfirmation());
		assertEquals("", plan.blockedReason());
		assertEquals("", plan.expiry());
	}

	@Test void freeOrUnknownRecipientsStillWaitForAuthoritativeQuote() {
		var attempt = attempt();
		var quote = new CompletableFuture<SharingApiClient.CreditQuote>();
		var preparation = attempt.prepareAuthorization(false, () -> quote);
		assertFalse(preparation.isDone());
		quote.complete(quote());
		preparation.join();
		assertEquals(3, attempt.maximumCost());
		assertTrue(new SharingCreditService.Plan(List.of(attempt)).requiresConfirmation());
	}

	@Test void mixedRecipientsUseOnlyTheActualQuoteForBalanceAndExpiry() {
		var free = attempt();
		free.prepareAuthorization(true, () -> { throw new AssertionError("Unexpected quote"); }).join();
		var paid = attempt();
		paid.authorize(quote());
		var plan = new SharingCreditService.Plan(List.of(free, paid));
		assertEquals(3, plan.cost());
		assertEquals(10, plan.balance());
		assertEquals("", plan.blockedReason());
		assertEquals("Spend credits through October 31, 2026.", plan.expiry());
	}

	@Test void uncertainDirectSendKeepsZeroCapAndIdentityAfterRestart() {
		var original = attempt();
		original.prepareAuthorization(true, () -> { throw new AssertionError("Unexpected quote"); }).join();
		original.attempted = true;
		var journal = new OneTimeSendJournal(temporary.resolve("pending.json"));
		assertTrue(journal.save(Map.of("key", original)));
		var restored = journal.load().get("key");
		assertEquals(original.requestId, restored.requestId);
		assertEquals(original.body, restored.body);
		assertEquals(0, restored.maximumCost());
		restored.prepareAuthorization(false, () -> { throw new AssertionError("Retry must reuse consent"); }).join();
		assertEquals(0, restored.maximumCost());
	}

	@Test void paidRetryCannotBeSilentlyReauthorizedFromNewMembershipHint() {
		var attempt = attempt();
		attempt.authorize(quote());
		attempt.attempted = true;
		attempt.prepareAuthorization(true, () -> { throw new AssertionError("Retry must reuse consent"); }).join();
		assertEquals(3, attempt.maximumCost());
	}

	private static SharingApiClient.CreditQuote quote() {
		return new SharingApiClient.CreditQuote(3, 10, true, "2026-11-01T04:00:00Z");
	}
	private static OneTimeSendAttempt attempt() {
		return new OneTimeSendAttempt("account", new SharingWorldContext("server", "world", "dimension", "instance", List.of()),
			"Friend", new JsonObject());
	}
}
