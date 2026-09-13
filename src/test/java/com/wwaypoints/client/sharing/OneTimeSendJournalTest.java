package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class OneTimeSendJournalTest {
	@TempDir Path temporary;

	@Test void restartKeepsUncertainSendIdentityPayloadAndCapWithoutBalanceOrToken() throws Exception {
		Path path = temporary.resolve("pending.json");
		OneTimeSendAttempt original = attempt();
		original.authorize(new SharingApiClient.CreditQuote(4, 10, true));
		original.attempted = true;
		original.inFlight = true;
		OneTimeSendJournal journal = new OneTimeSendJournal(path);
		assertTrue(journal.save(Map.of("account/location/selection/recipient", original)));
		OneTimeSendAttempt restored = new OneTimeSendJournal(path).load().values().iterator().next();
		assertEquals(original.requestId, restored.requestId);
		assertEquals(original.account, restored.account);
		assertEquals(original.context, restored.context);
		assertEquals(original.body, restored.body);
		assertEquals(4, restored.maximumCost());
		assertTrue(restored.attempted);
		assertFalse(restored.inFlight);
		assertThrows(IllegalStateException.class, () -> restored.authorize(new SharingApiClient.CreditQuote(5, 99, true)));
		String json = Files.readString(path);
		assertFalse(json.contains("balance"));
		assertFalse(json.contains("token"));
	}

	@Test void quotesAreNotPersistedAndConfirmedOutcomesCanBeRemoved() {
		Path path = temporary.resolve("pending.json");
		OneTimeSendJournal journal = new OneTimeSendJournal(path);
		assertTrue(journal.save(Map.of("key", attempt())));
		assertTrue(new OneTimeSendJournal(path).load().isEmpty());
		OneTimeSendAttempt pending = attempt();
		pending.authorize(new SharingApiClient.CreditQuote(1, 10, true));
		pending.attempted = true;
		assertTrue(journal.save(Map.of("key", pending)));
		assertTrue(journal.save(new LinkedHashMap<>()));
		assertTrue(new OneTimeSendJournal(path).load().isEmpty());
	}

	@Test void corruptJournalFailsClosedAndIsNotOverwritten() throws Exception {
		Path path = temporary.resolve("pending.json");
		Files.writeString(path, "broken recovery data");
		OneTimeSendJournal journal = new OneTimeSendJournal(path);
		assertTrue(journal.load().isEmpty());
		assertFalse(journal.readable());
		assertFalse(journal.save(Map.of()));
		assertEquals("broken recovery data", Files.readString(path));
	}

	@Test void payloadCopyCannotChangeAnAuthorizedSend() {
		JsonObject payload = new JsonObject();
		payload.addProperty("value", "original");
		OneTimeSendAttempt pending = new OneTimeSendAttempt("uuid", context(), "Friend", payload);
		payload.addProperty("value", "changed");
		assertEquals("original", pending.body.get("value").getAsString());
	}

	private static OneTimeSendAttempt attempt() {
		return new OneTimeSendAttempt("uuid", context(), "Friend", new JsonObject());
	}
	private static SharingWorldContext context() { return new SharingWorldContext("network", "world", "dimension", "instance", List.of("Friend")); }
}
