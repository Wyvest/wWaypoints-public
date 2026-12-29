package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The watch through the live connection: what goes down the socket and what an answer or a hint does. */
class SharingWatchLiveTest {
	private static final String READY = "{\"type\":\"ready\",\"v\":4,\"features\":[\"presence\",\"roster\",\"watch\"],"
		+ "\"roster\":{\"rev\":1,\"players\":[]}}";

	@AfterEach void resetSharedPace() { SharingStreamPace.reset(); }

	private static List<JsonObject> watchFrames(SharingRosterTest.Socket socket) {
		return socket.sentText().stream().map(text -> JsonParser.parseString(text).getAsJsonObject())
			.filter(frame -> "watch".equals(frame.get("type").getAsString())).toList();
	}

	private static String names(JsonObject frame) { return frame.get("names").toString(); }

	@Test void theWantedNamesGoDownTheSocketOnceTheBackendSaysItTakesAWatch() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text(READY);
		f.connection.watch("account", List.of("Bob", "alice"));
		List<JsonObject> sent = watchFrames(f.socket);
		assertEquals(1, sent.size());
		assertEquals("[\"alice\",\"bob\"]", names(sent.get(0)));
	}

	@Test void aWatchAskedForBeforeTheSocketIsReadyIsSentWhenItIs() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.connection.watch("account", List.of("bob"));
		assertTrue(watchFrames(f.socket).isEmpty(), "nothing can be sent before the backend has said what it accepts");
		f.socket.text(READY);
		assertEquals(1, watchFrames(f.socket).size());
	}

	@Test void aBackendWithoutTheFeatureIsNeverSentAWatch() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\"]}");
		f.connection.watch("account", List.of("bob"));
		f.connection.tick("account");
		assertTrue(watchFrames(f.socket).isEmpty());
	}

	@Test void aWatchForAnotherAccountIsIgnored() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text(READY);
		f.connection.watch("someone-else", List.of("bob"));
		assertTrue(watchFrames(f.socket).isEmpty());
	}

	@Test void anEmptyWatchIsNotSentBecauseTheBackendStartsWithNone() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text(READY);
		f.connection.watch("account", List.of());
		assertTrue(watchFrames(f.socket).isEmpty());
	}

	@Test void aConfirmedWatchAsksForOneMoreReadAndAHintAsksForAnother() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text(READY);
		f.connection.takeRefresh();
		f.connection.watch("account", List.of("bob"));
		long seq = watchFrames(f.socket).get(0).get("seq").getAsLong();

		f.socket.text("{\"type\":\"watch_ack\",\"seq\":" + seq + "}");
		int afterAck = f.connection.takeRefresh();
		assertNotEquals(0, afterAck & SharingLiveConnection.WATCHED, "a player may have changed before the watch took hold");
		assertEquals(0, afterAck & (SharingLiveConnection.PRESENCE | SharingLiveConnection.WORLD_PRESENCE),
			"it is a party read, not a discovery change");

		f.socket.text("{\"type\":\"party_presence\"}");
		assertNotEquals(0, f.connection.takeRefresh() & SharingLiveConnection.WATCHED);
	}

	@Test void aHintBeforeTheSocketIsReadyIsNotActedOn() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text("{\"type\":\"party_presence\"}");
		assertEquals(0, f.connection.takeRefresh() & SharingLiveConnection.WATCHED);
	}

	@Test void aBusyAnswerIsRetriedAfterTheTimeTheBackendNamed() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text(READY);
		f.connection.watch("account", List.of("bob"));
		long seq = watchFrames(f.socket).get(0).get("seq").getAsLong();

		f.socket.text("{\"type\":\"watch_nack\",\"seq\":" + seq + ",\"status\":429,\"retry_ms\":3000}");
		f.now.addAndGet(2_999);
		f.connection.tick("account");
		assertEquals(1, watchFrames(f.socket).size(), "too soon");
		f.now.addAndGet(1);
		f.connection.tick("account");
		assertEquals(2, watchFrames(f.socket).size());
		assertEquals(names(watchFrames(f.socket).get(0)), names(watchFrames(f.socket).get(1)));
	}

	@Test void aLostAnswerIsSentAgain() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text(READY);
		f.connection.watch("account", List.of("bob"));
		f.now.addAndGet(10_000);
		f.socket.text("{\"type\":\"pace\",\"pace\":{}}"); // the socket is alive; only the answer is missing
		f.connection.tick("account");
		f.now.addAndGet(5_000);
		f.connection.tick("account");
		assertEquals(2, watchFrames(f.socket).size());
	}

	@Test void aNewListWaitsForTheAnswerToTheLastOne() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text(READY);
		f.connection.watch("account", List.of("bob"));
		f.connection.watch("account", List.of("bob", "carol"));
		assertEquals(1, watchFrames(f.socket).size(), "one frame in flight at a time");
		long seq = watchFrames(f.socket).get(0).get("seq").getAsLong();
		f.socket.text("{\"type\":\"watch_ack\",\"seq\":" + seq + "}");
		List<JsonObject> sent = watchFrames(f.socket);
		assertEquals(2, sent.size());
		assertEquals("[\"bob\",\"carol\"]", names(sent.get(1)));
	}

	@Test void anotherAccountDoesNotInheritTheWatchedNames() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text(READY);
		f.connection.watch("account", List.of("bob"));

		f.connection.tick("other-account");
		assertEquals(2, f.listeners.size(), "the other account opened its own connection");
		SharingRosterTest.Socket second = new SharingRosterTest.Socket(f.listeners.get(1));
		f.listeners.get(1).onOpen(second);
		second.text(READY);
		assertTrue(watchFrames(second).isEmpty(), "bob was the first account's party member");
		f.connection.watch("other-account", List.of("carol"));
		assertEquals("[\"carol\"]", names(watchFrames(second).get(0)));
	}

	@Test void aReconnectSendsTheWatchAgain() {
		SharingRosterTest.Fixture f = new SharingRosterTest.Fixture();
		f.socket.text(READY);
		f.connection.watch("account", List.of("bob"));
		long seq = watchFrames(f.socket).get(0).get("seq").getAsLong();
		f.socket.text("{\"type\":\"watch_ack\",\"seq\":" + seq + "}");

		f.socket.text("{\"type\":\"retry\",\"after_ms\":1000}"); // the backend asks it to come back later
		assertFalse(f.connection.connected());
		f.now.addAndGet(600_000);
		f.connection.tick("account");
		assertEquals(2, f.listeners.size(), "a second connection was opened");
		SharingRosterTest.Socket second = new SharingRosterTest.Socket(f.listeners.get(1));
		f.listeners.get(1).onOpen(second);
		second.text(READY);

		assertEquals(1, watchFrames(f.socket).size(), "the old connection sent its one frame and no more");
		List<JsonObject> resent = watchFrames(second);
		assertEquals(1, resent.size(), "the new connection holds an empty watch, so the names go again");
		assertEquals("[\"bob\"]", names(resent.get(0)));
	}
}
