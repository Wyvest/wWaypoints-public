package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/** The pushed list of nearby players: kept in order, refused on a gap, never guessed at. */
class SharingRosterTest {
	private static JsonObject json(String text) { return JsonParser.parseString(text).getAsJsonObject(); }

	private static SharingRoster started(String snapshot) {
		SharingRoster roster = new SharingRoster();
		roster.install(JsonParser.parseString(snapshot));
		return roster;
	}

	private static List<String> names(SharingRoster roster) {
		return roster.players().orElseThrow().stream().map(SharingApiClient.Player::username).toList();
	}

	@Test void aSnapshotThenFramesBuildTheListInOrder() {
		SharingRoster roster = started("{\"rev\":3,\"players\":[{\"u\":2,\"n\":\"Bob\",\"id\":\"b2\",\"p\":true}]}");
		assertEquals(List.of("Bob"), names(roster));
		assertTrue(roster.apply(json("{\"type\":\"roster\",\"rev\":4,\"added\":[{\"u\":3,\"n\":\"alice\",\"id\":\"a3\",\"p\":true}]}")));
		assertEquals(List.of("alice", "Bob"), names(roster), "sorted by name, ignoring case");
		assertTrue(roster.apply(json("{\"type\":\"roster\",\"rev\":5,\"removed\":[2]}")));
		assertEquals(List.of("alice"), names(roster));
		assertEquals(5, roster.revision());
	}

	@Test void aSkippedRevisionIsAGapAndIsRefused() {
		SharingRoster roster = started("{\"rev\":1,\"players\":[]}");
		assertFalse(roster.apply(json("{\"type\":\"roster\",\"rev\":3,\"added\":[{\"u\":9,\"n\":\"Zed\",\"id\":\"z\"}]}")));
		assertEquals(1, roster.revision(), "a refused frame changes nothing");
	}

	@Test void aRepeatedOrOlderFrameIsIgnored() {
		SharingRoster roster = started("{\"rev\":4,\"players\":[{\"u\":2,\"n\":\"Bob\",\"id\":\"b\",\"p\":true}]}");
		assertTrue(roster.apply(json("{\"type\":\"roster\",\"rev\":4,\"removed\":[2]}")));
		assertTrue(roster.apply(json("{\"type\":\"roster\",\"rev\":2,\"removed\":[2]}")));
		assertEquals(List.of("Bob"), names(roster));
	}

	@Test void withoutASnapshotTheRosterStaysOutOfTheWay() {
		SharingRoster roster = new SharingRoster();
		assertTrue(roster.players().isEmpty(), "inactive means ask the backend");
		roster.install(null);
		assertTrue(roster.players().isEmpty());
	}

	@Test void theListIsNotReadBeforeTheReportThatProducedItArrives() {
		SharingRoster roster = started("{\"rev\":1,\"players\":[]}");
		roster.require(3);
		assertTrue(roster.players().isEmpty(), "the report is not reflected yet");
		roster.apply(json("{\"type\":\"roster\",\"rev\":2,\"added\":[]}"));
		assertTrue(roster.players().isEmpty());
		roster.apply(json("{\"type\":\"roster\",\"rev\":3,\"added\":[{\"u\":2,\"n\":\"Bob\",\"id\":\"b\",\"p\":true}]}"));
		assertEquals(List.of("Bob"), names(roster));
	}

	@Test void aFreePlayerIsListedForAnySenderBecauseTheQuoteDecidesAtSendTime() {
		SharingRoster roster = started("{\"rev\":1,\"players\":[{\"u\":2,\"n\":\"Bob\",\"id\":\"b\"}]}");
		var listed = roster.players().orElseThrow();
		assertEquals(List.of("Bob"), listed.stream().map(SharingApiClient.Player::username).toList(),
			"a free sender asking about a free player used to fall back to a request on every change");
		assertFalse(listed.get(0).paid());
		assertTrue(listed.get(0).canOneTimeShare(), "credits are checked by the quote, not hidden here");
	}

	@Test void aPaidPlayerCanBeSentToByAFreeSender() {
		SharingRoster roster = started("{\"rev\":1,\"players\":[{\"u\":2,\"n\":\"Bob\",\"id\":\"b\",\"p\":true}]}");
		var player = roster.players().orElseThrow().get(0);
		assertTrue(player.canOneTimeShare());
		assertEquals("b", player.uuid());
	}

	@AfterEach void resetSharedPace() { SharingStreamPace.reset(); }

	// The same, through the live connection.

	private static final class Fixture {
		final AtomicLong now = new AtomicLong();
		final List<WebSocket.Listener> listeners = new ArrayList<>();
		final SharingLiveConnection connection;
		final Socket socket;

		Fixture() {
			CompletableFuture<WebSocket> opening = new CompletableFuture<>();
			connection = new SharingLiveConnection((token, listener) -> { listeners.add(listener); return opening; }, now::get, () -> 0L);
			connection.tick("account");
			socket = new Socket(listeners.get(0));
			listeners.get(0).onOpen(socket);
			opening.complete(socket);
		}
	}

	private static final class Socket implements WebSocket {
		final Listener listener;
		boolean aborted;
		private final List<String> sent = new ArrayList<>();
		Socket(Listener listener) { this.listener = listener; }
		void text(String value) { listener.onText(this, value, true); }
		List<String> sentText() { return sent; }
		@Override public CompletableFuture<WebSocket> sendText(CharSequence data, boolean last) { sent.add(data.toString()); return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendBinary(ByteBuffer data, boolean last) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPing(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPong(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendClose(int statusCode, String reason) { return CompletableFuture.completedFuture(this); }
		@Override public void request(long n) { }
		@Override public String getSubprotocol() { return ""; }
		@Override public boolean isOutputClosed() { return aborted; }
		@Override public boolean isInputClosed() { return aborted; }
		@Override public void abort() { aborted = true; }
	}

	@Test void aReadyFrameWithARosterServesTheListAndAFrameRaisesAWorldPresenceChange() {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"v\":4,\"features\":[\"presence\",\"roster\"],\"roster\":{\"rev\":1,\"players\":[]}}");
		f.connection.takeRefresh();
		assertEquals(List.of(), f.connection.rosterPlayers("account").orElseThrow());
		f.socket.text("{\"type\":\"roster\",\"rev\":2,\"added\":[{\"u\":2,\"n\":\"Bob\",\"id\":\"b\",\"p\":true}]}");
		assertEquals(SharingLiveConnection.WORLD_PRESENCE, f.connection.takeRefresh());
		assertEquals("Bob", f.connection.rosterPlayers("account").orElseThrow().get(0).username());
		assertTrue(f.connection.rosterPlayers("someone-else").isEmpty(), "another account never sees this list");
	}

	@Test void aBackendWithoutTheRosterFeatureKeepsAskingForTheList() {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\"]}");
		assertTrue(f.connection.rosterPlayers("account").isEmpty());
	}

	@Test void aGapInTheRosterDropsTheConnectionToStartFromTheFullList() {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"roster\"],\"roster\":{\"rev\":1,\"players\":[]}}");
		assertTrue(f.connection.connected());
		f.socket.text("{\"type\":\"roster\",\"rev\":4,\"added\":[]}");
		assertFalse(f.connection.connected(), "a missed change can only be repaired by reconnecting");
		assertTrue(f.connection.rosterPlayers("account").isEmpty());
	}

	@Test void theListIsWithheldUntilTheAckedRevisionArrives() throws Exception {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\",\"roster\"],\"roster\":{\"rev\":1,\"players\":[]}}");
		var answer = f.connection.sendPresence("account", new SharingWorldContext("srv", "w", "d", "i", List.of("Bob")));
		long seq = JsonParser.parseString(f.socket.sentText().get(0)).getAsJsonObject().get("seq").getAsLong();
		f.socket.text("{\"type\":\"presence_ack\",\"seq\":" + seq + ",\"roster_rev\":2}");
		answer.get(2, java.util.concurrent.TimeUnit.SECONDS);
		assertTrue(f.connection.rosterPlayers("account").isEmpty(), "the list has not reached the revision of the report");
		f.socket.text("{\"type\":\"roster\",\"rev\":2,\"added\":[{\"u\":2,\"n\":\"Bob\",\"id\":\"b\",\"p\":true}]}");
		assertEquals(1, f.connection.rosterPlayers("account").orElseThrow().size());
	}
}
