package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class OneTimeSendAttemptLimitTest {
	@TempDir Path temporary;

	@Test void aSendStopsBeingRetriedAfterFiveFailedDeliveries() {
		var attempt = attempt();
		for (int delivery = 1; delivery < OneTimeSendAttempt.MAX_ATTEMPTS; delivery++) {
			attempt.recordAttempt();
			assertFalse(attempt.exhausted(), "Attempt " + delivery + " must still be retryable");
		}
		attempt.recordAttempt();
		assertEquals(5, attempt.attemptCount());
		assertTrue(attempt.exhausted());
		assertEquals(SharingCreditService.EXHAUSTED_MESSAGE, new SharingCreditService.Plan(List.of(attempt)).blockedReason());
	}

	@Test void anExhaustedSendKeepsItsRequestIdentitySoDeliveryIsNeverChargedTwice() {
		Path path = temporary.resolve("pending.json");
		var attempt = attempt();
		for (int delivery = 0; delivery < OneTimeSendAttempt.MAX_ATTEMPTS; delivery++) attempt.recordAttempt();
		var journal = new OneTimeSendJournal(path);
		assertTrue(journal.save(Map.of("key", attempt)));
		var restored = new OneTimeSendJournal(path).load().get("key");
		assertEquals(attempt.requestId, restored.requestId);
		assertEquals(attempt.body, restored.body);
		assertTrue(restored.exhausted());
	}

	@Test void restartingMinecraftDoesNotHandBackTheRemainingAttempts() {
		Path path = temporary.resolve("pending.json");
		var attempt = attempt();
		attempt.recordAttempt();
		attempt.recordAttempt();
		assertTrue(new OneTimeSendJournal(path).save(Map.of("key", attempt)));
		var restored = new OneTimeSendJournal(path).load().get("key");
		assertEquals(2, restored.attemptCount());
		assertFalse(restored.exhausted());
	}

	@Test void aJournalWrittenBeforeTheLimitCountsAsASingleAttempt() throws Exception {
		Path path = temporary.resolve("pending.json");
		var attempt = attempt();
		attempt.recordAttempt();
		assertTrue(new OneTimeSendJournal(path).save(Map.of("key", attempt)));
		Files.writeString(path, Files.readString(path).replace(",\"attemptCount\":1", ""));
		var restored = new OneTimeSendJournal(path).load().get("key");
		assertTrue(restored.attempted());
		assertEquals(1, restored.attemptCount());
	}

	@Test void aSendThatNeverLeftTheClientDoesNotConsumeAnAttempt() {
		var attempt = attempt();
		attempt.recordAttempt();
		attempt.recordAttempt();
		// Mirrors a failed recovery save: nothing was journalled and nothing was sent.
		attempt.discardAttempt();
		assertEquals(1, attempt.attemptCount());
	}

	private static OneTimeSendAttempt attempt() {
		var body = new JsonObject();
		body.addProperty("snapshot", "frozen coordinates");
		var attempt = new OneTimeSendAttempt("account",
			new SharingWorldContext("server", "world", "dimension", "instance", List.of()), "Friend", body);
		attempt.authorize(new SharingApiClient.CreditQuote(4, 10, true));
		return attempt;
	}
}
