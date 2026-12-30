package com.wwaypoints.client.sharing;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/** Presence sent down the v3 socket: only when advertised, answered by frame, refused with a delay. */
class SharingLivePresenceTest {
	private static final SharingWorldContext CONTEXT =
		new SharingWorldContext("srv.example", "world", "minecraft:overworld", "srv.example:1", List.of("Alice", "Bob"));

	@AfterEach void resetSharedPace() { SharingStreamPace.reset(); }

	@Test void nothingIsSentUntilTheBackendSaysItAcceptsPresence() {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"rev\":1}");
		assertNull(f.connection.sendPresence("account", CONTEXT), "an older backend would close the socket on an unknown frame");
		assertTrue(f.socket.sent.isEmpty());
	}

	@Test void aFeatureListWithoutPresenceDoesNotEnableIt() {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"something_else\"]}");
		assertNull(f.connection.sendPresence("account", CONTEXT));
	}

	@Test void nothingIsSentWithoutAConnectionOrForAnotherAccount() {
		Fixture f = new Fixture();
		assertNull(f.connection.sendPresence("account", CONTEXT), "no ready frame yet");
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\"]}");
		assertNull(f.connection.sendPresence("someone-else", CONTEXT), "a different account's token");
	}

	@Test void anAdvertisedBackendReceivesTheContextAndAnAckCompletesIt() throws Exception {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\"]}");
		CompletableFuture<Boolean> answer = f.connection.sendPresence("account", CONTEXT);
		assertNotNull(answer);
		assertEquals(1, f.socket.sent.size());
		var frame = JsonParser.parseString(f.socket.sent.get(0)).getAsJsonObject();
		assertEquals("presence", frame.get("type").getAsString());
		assertEquals("srv.example", frame.get("server_key").getAsString());
		assertEquals(2, frame.getAsJsonArray("visible_players").size());
		assertFalse(answer.isDone());
		f.socket.text("{\"type\":\"presence_ack\",\"seq\":" + frame.get("seq").getAsLong() + "}");
		assertTrue(answer.get(2, TimeUnit.SECONDS));
	}

	@Test void aRefusalCarriesTheStatusAndTheDelayARestResponseWould() {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\"]}");
		CompletableFuture<Boolean> answer = f.connection.sendPresence("account", CONTEXT);
		long seq = JsonParser.parseString(f.socket.sent.get(0)).getAsJsonObject().get("seq").getAsLong();
		f.socket.text("{\"type\":\"presence_nack\",\"seq\":" + seq + ",\"status\":429,\"error\":\"presence_rate_limited\",\"retry_ms\":2500}");
		ExecutionException failure = assertThrows(ExecutionException.class, () -> answer.get(2, TimeUnit.SECONDS));
		var api = assertInstanceOf(SharingApiClient.SharingApiException.class, failure.getCause());
		assertEquals(429, api.statusCode());
		assertEquals(2_500L, api.retryAfterMillis());
		assertEquals(2_500L, SharingRetryBackoff.retryAfterMillis(failure), "the presence schedule backs off by the delay it was given");
	}

	@Test void initialPresenceWaitsForAWatchWriteInsteadOfFallingBackToRest() throws Exception {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\",\"watch\",\"roster\"],\"roster\":{\"rev\":0,\"players\":[]}}");
		var writing = new CompletableFuture<WebSocket>();
		f.socket.nextWrite = writing;
		f.connection.watch("account", List.of("Bob"));
		var answer = f.connection.sendPresence("account", CONTEXT);
		assertNotNull(answer, "a busy socket must not divert presence to REST");
		assertEquals(1, f.socket.sent.size(), "presence waits for the watch write");
		writing.complete(f.socket);
		assertEquals(2, f.socket.sent.size());
		var frame = JsonParser.parseString(f.socket.sent.get(1)).getAsJsonObject();
		assertEquals("presence", frame.get("type").getAsString());
		f.socket.text("{\"type\":\"presence_ack\",\"seq\":" + frame.get("seq").getAsLong() + ",\"roster_rev\":1}");
		assertTrue(answer.get(2, TimeUnit.SECONDS));
		assertTrue(f.connection.rosterPlayers("account").isEmpty(), "the pre-report empty snapshot is withheld");
		f.socket.text("{\"type\":\"roster\",\"rev\":1,\"added\":[{\"u\":2,\"n\":\"Bob\",\"id\":\"b\"}]}");
		assertEquals("Bob", f.connection.rosterPlayers("account").orElseThrow().get(0).username());
	}

	@Test void aQueuedPresenceCannotWriteAfterResetOrTimeout() throws Exception {
		for (boolean reset : new boolean[] {true, false}) {
			Fixture f = new Fixture();
			f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\",\"watch\"]}");
			var writing = new CompletableFuture<WebSocket>();
			f.socket.nextWrite = writing;
			f.connection.watch("account", List.of("Bob"));
			var answer = f.connection.sendPresence("account", CONTEXT);
			assertNotNull(answer);
			if (reset) f.connection.reset();
			else { f.now.addAndGet(11_000); f.connection.tick("account"); }
			assertThrows(ExecutionException.class, () -> answer.get(2, TimeUnit.SECONDS));
			writing.complete(f.socket);
			assertEquals(1, f.socket.sent.size(), "obsolete queued presence never reaches the socket");
		}
	}

	@Test void aNewConnectionDoesNotWaitForAnOldSocketsUnfinishedWrite() throws Exception {
		Fixture f = new Fixture();
		String ready = "{\"type\":\"ready\",\"features\":[\"presence\",\"watch\"]}";
		f.socket.text(ready);
		var oldWrite = new CompletableFuture<WebSocket>();
		f.socket.nextWrite = oldWrite;
		f.connection.watch("account", List.of("Bob"));
		var oldAnswer = f.connection.sendPresence("account", CONTEXT);
		f.connection.reset();
		assertThrows(ExecutionException.class, () -> oldAnswer.get(2, TimeUnit.SECONDS));
		f.connection.tick("account");
		var listener = f.listeners.get(1);
		listener.onOpen(f.socket);
		listener.onText(f.socket, ready, true);
		int writesBeforePresence = f.socket.sent.size();
		assertNotNull(f.connection.sendPresence("account", CONTEXT));
		assertEquals(writesBeforePresence + 1, f.socket.sent.size(), "new presence is sent before the old write completes");
		assertEquals("presence", JsonParser.parseString(f.socket.sent.get(writesBeforePresence)).getAsJsonObject().get("type").getAsString());
		oldWrite.complete(f.socket);
		assertEquals(writesBeforePresence + 1, f.socket.sent.size(), "old queued presence remains cancelled");
	}

	@Test void aReportStillWaitingWhenTheSocketDropsFailsSoItCanBeRetriedOverRest() {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\"]}");
		CompletableFuture<Boolean> answer = f.connection.sendPresence("account", CONTEXT);
		f.socket.listener.onClose(f.socket, 1006, "gone");
		assertThrows(ExecutionException.class, () -> answer.get(2, TimeUnit.SECONDS));
		assertNull(f.connection.sendPresence("account", CONTEXT), "the capability belongs to a connection, not to the account");
	}

	@Test void aReportThatIsNeverAnsweredTimesOut() {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\"]}");
		CompletableFuture<Boolean> answer = f.connection.sendPresence("account", CONTEXT);
		f.now.addAndGet(11_000L);
		f.connection.tick("account");
		assertThrows(ExecutionException.class, () -> answer.get(2, TimeUnit.SECONDS));
	}

	@Test void aSilentSocketHandsTheRetryToRestUntilTheNextConnection() {
		Fixture f = new Fixture();
		String ready = "{\"type\":\"ready\",\"features\":[\"presence\",\"roster\"],\"roster\":{\"rev\":0,\"players\":[]}}";
		f.socket.text(ready);
		assertNotNull(f.connection.sendPresence("account", CONTEXT));
		f.now.addAndGet(9_999L);
		f.connection.tick("account");
		assertTrue(f.connection.carriesPresence(), "still within the time an answer may take");
		f.now.addAndGet(1L);
		f.connection.tick("account");
		assertNull(f.connection.sendPresence("account", CONTEXT), "null sends the retry over REST");
		assertFalse(f.connection.carriesPresence());
		assertTrue(f.connection.rosterPlayers("account").isEmpty(), "an unconfirmed list does not answer");
		assertTrue(f.connection.connected(), "the socket still brings everything else");

		f.connection.reset();
		f.connection.tick("account");
		f.listeners.get(1).onOpen(f.socket);
		f.listeners.get(1).onText(f.socket, ready, true);
		assertNotNull(f.connection.sendPresence("account", CONTEXT), "a new connection gets a new chance");
	}

	@Test void anAnsweredOrRefusedReportStaysOnTheSocket() {
		for (String answer : List.of("presence_ack\"", "presence_nack\",\"status\":429,\"retry_ms\":2500")) {
			Fixture f = new Fixture();
			f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\"]}");
			f.connection.sendPresence("account", CONTEXT);
			long seq = JsonParser.parseString(f.socket.sent.get(0)).getAsJsonObject().get("seq").getAsLong();
			f.socket.text("{\"seq\":" + seq + ",\"type\":\"" + answer + "}");
			f.now.addAndGet(11_000L);
			f.connection.tick("account");
			assertNotNull(f.connection.sendPresence("account", CONTEXT), answer);
		}
	}

	@Test void anAnswerForAReportNobodyIsWaitingForIsIgnored() {
		Fixture f = new Fixture();
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\"]}");
		f.socket.text("{\"type\":\"presence_ack\",\"seq\":999}");
		assertTrue(f.connection.connected());
	}

	@Test void aPresenceRefusalWithStatus426RetiresTheRelease() {
		Fixture f = new Fixture();
		int[] retired = {0};
		f.connection.onRetired(() -> retired[0]++);
		f.socket.text("{\"type\":\"ready\",\"features\":[\"presence\"]}");
		CompletableFuture<Boolean> answer = f.connection.sendPresence("account", CONTEXT);
		long seq = JsonParser.parseString(f.socket.sent.get(0)).getAsJsonObject().get("seq").getAsLong();
		f.socket.text("{\"type\":\"presence_nack\",\"seq\":" + seq + ",\"status\":426,\"error\":\"client_outdated\"}");
		assertThrows(ExecutionException.class, () -> answer.get(2, TimeUnit.SECONDS));
		assertEquals(1, retired[0]);
	}

	@Test void aDeprecatedFrameRetiresTheReleaseAndStopsTheSocket() {
		Fixture f = new Fixture();
		int[] retired = {0};
		f.connection.onRetired(() -> retired[0]++);
		f.socket.text("{\"type\":\"ready\"}");
		assertTrue(f.connection.connected());
		f.socket.text("{\"type\":\"deprecated\"}");
		assertEquals(1, retired[0]);
		assertFalse(f.connection.connected(), "the connection must not stay up for a retired release");
	}

	@Test void aCloseNamingTheOutdatedClientRetiresTheRelease() {
		Fixture f = new Fixture();
		int[] retired = {0};
		f.connection.onRetired(() -> retired[0]++);
		f.socket.text("{\"type\":\"ready\"}");
		f.socket.listener.onClose(f.socket, 4426, "client_outdated");
		assertEquals(1, retired[0]);
	}

	@Test void anOrdinaryCloseDoesNotRetireTheRelease() {
		Fixture f = new Fixture();
		int[] retired = {0};
		f.connection.onRetired(() -> retired[0]++);
		f.socket.text("{\"type\":\"ready\"}");
		f.socket.listener.onClose(f.socket, 1006, "gone");
		assertEquals(0, retired[0]);
	}

	private static final class Fixture {
		final AtomicLong now = new AtomicLong();
		final List<WebSocket.Listener> listeners = new ArrayList<>();
		final SharingLiveConnection connection;
		final Socket socket;

		Fixture() {
			CompletableFuture<WebSocket> opening = new CompletableFuture<>();
			connection = new SharingLiveConnection((token, listener) -> {
				listeners.add(listener);
				return opening;
			}, now::get, () -> 0L);
			connection.tick("account");
			socket = new Socket(listeners.get(0));
			listeners.get(0).onOpen(socket);
			opening.complete(socket);
		}
	}

	private static final class Socket implements WebSocket {
		final Listener listener;
		final List<String> sent = new ArrayList<>();
		CompletableFuture<WebSocket> nextWrite;
		Socket(Listener listener) { this.listener = listener; }
		void text(String value) { listener.onText(this, value, true); }
		@Override public CompletableFuture<WebSocket> sendText(CharSequence data, boolean last) {
			sent.add(data.toString());
			var result = nextWrite;
			nextWrite = null;
			return result != null ? result : CompletableFuture.completedFuture(this);
		}
		@Override public CompletableFuture<WebSocket> sendBinary(ByteBuffer data, boolean last) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPing(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendPong(ByteBuffer message) { return CompletableFuture.completedFuture(this); }
		@Override public CompletableFuture<WebSocket> sendClose(int statusCode, String reason) { return CompletableFuture.completedFuture(this); }
		@Override public void request(long n) { }
		@Override public String getSubprotocol() { return ""; }
		@Override public boolean isOutputClosed() { return false; }
		@Override public boolean isInputClosed() { return false; }
		@Override public void abort() { }
	}
}
