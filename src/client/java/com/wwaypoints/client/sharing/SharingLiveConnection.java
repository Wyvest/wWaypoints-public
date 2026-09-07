package com.wwaypoints.client.sharing;

import com.google.gson.JsonParser;

import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;

/** Optional refresh hints. Authenticated REST remains authoritative for all shared data. */
final class SharingLiveConnection {
	static final long SAFETY_REFRESH_MS = 300_000L;
	static final int PARTY = 1;
	static final int FOLDERS = 2;
	static final int INBOX = 4;
	static final int ALL = PARTY | FOLDERS | INBOX;
	private static final long STALE_MS = 130_000L;
	private static final int MAX_MESSAGE_CHARS = 1_024;
	private final Connector connector;
	private final LongSupplier clock;
	private final LongSupplier jitter;
	private String token = "";
	private long generation;
	private long retryAt;
	private long retryDelay = 1_000L;
	private long lastMessageAt;
	private boolean connecting;
	private boolean ready;
	private int refresh;
	private WebSocket socket;

	SharingLiveConnection() {
		this(defaultConnector(), System::currentTimeMillis, () -> ThreadLocalRandom.current().nextLong(500L));
	}

	SharingLiveConnection(Connector connector, LongSupplier clock, LongSupplier jitter) {
		this.connector = connector;
		this.clock = clock;
		this.jitter = jitter;
	}

	private static Connector defaultConnector() {
		HttpClient http = SharingHttpTransport.httpClient();
		return (token, listener) -> http.newWebSocketBuilder()
			.connectTimeout(Duration.ofSeconds(8))
			.header("Authorization", "Bearer " + token)
			.header("X-WSmoothie-Client", "wWaypoints")
			.buildAsync(SharingApiClient.EVENTS, listener);
	}

	synchronized void tick(String nextToken) {
		if (!token.equals(nextToken)) {
			reset();
			token = nextToken;
		}
		if (token.isBlank()) return;
		long now = clock.getAsLong();
		if (socket != null && now - lastMessageAt >= STALE_MS) fail(generation);
		if (socket != null || connecting || now < retryAt) return;
		connecting = true;
		long attempt = ++generation;
		try {
			connector.connect(token, new Listener(attempt)).whenComplete((opened, error) -> {
				synchronized (SharingLiveConnection.this) {
					if (attempt != generation) {
						if (opened != null) opened.abort();
					} else if (error != null) fail(attempt);
				}
			});
		} catch (RuntimeException error) {
			fail(attempt);
		}
	}

	synchronized boolean connected() {
		return ready;
	}

	/** Drained on the game thread; several rapid events cause one refresh. */
	synchronized int takeRefresh() {
		int result = refresh;
		refresh = 0;
		return result;
	}

	synchronized void reset() {
		generation++;
		WebSocket previous = socket;
		socket = null;
		connecting = false;
		ready = false;
		refresh = 0;
		token = "";
		retryAt = 0L;
		retryDelay = 1_000L;
		if (previous != null) previous.abort();
	}

	private void fail(long attempt) {
		if (attempt != generation) return;
		generation++;
		WebSocket previous = socket;
		socket = null;
		connecting = false;
		// Immediately restore normal polling rather than waiting for the safety interval.
		if (ready) refresh |= ALL;
		ready = false;
		retryAt = clock.getAsLong() + retryDelay + jitter.getAsLong();
		retryDelay = Math.min(60_000L, retryDelay * 2L);
		if (previous != null) previous.abort();
	}

	@FunctionalInterface
	interface Connector {
		CompletableFuture<WebSocket> connect(String token, WebSocket.Listener listener);
	}

	private final class Listener implements WebSocket.Listener {
		private final long attempt;
		private final StringBuilder message = new StringBuilder();

		private Listener(long attempt) { this.attempt = attempt; }

		@Override
		public void onOpen(WebSocket opened) {
			synchronized (SharingLiveConnection.this) {
				if (attempt != generation) {
					opened.abort();
					return;
				}
				socket = opened;
				connecting = false;
				lastMessageAt = clock.getAsLong();
				opened.request(1);
			}
		}

		@Override
		public CompletionStage<?> onText(WebSocket opened, CharSequence data, boolean last) {
			synchronized (SharingLiveConnection.this) {
				if (attempt != generation) return null;
				if (message.length() + data.length() > MAX_MESSAGE_CHARS) {
					fail(attempt);
					return null;
				}
				message.append(data);
				if (last) {
					try {
						var event = JsonParser.parseString(message.toString()).getAsJsonObject();
						String type = event.get("type").getAsString();
						if ("ready".equals(type)) {
							ready = true;
							refresh |= ALL;
							retryDelay = 1_000L;
						} else if ("changed".equals(type) && ready) {
							String scope = event.has("scope") ? event.get("scope").getAsString() : "all";
							refresh |= switch (scope) {
								case "party" -> PARTY;
								case "folders" -> FOLDERS;
								default -> ALL;
							};
						}
						else throw new IllegalArgumentException("Unexpected sharing event");
						lastMessageAt = clock.getAsLong();
					} catch (RuntimeException error) {
						fail(attempt);
						return null;
					} finally {
						message.setLength(0);
					}
				}
				opened.request(1);
			}
			return null;
		}

		@Override
		public CompletionStage<?> onPing(WebSocket opened, ByteBuffer data) {
			synchronized (SharingLiveConnection.this) {
				if (attempt != generation) return null;
				lastMessageAt = clock.getAsLong();
				opened.request(1);
				return opened.sendPong(data);
			}
		}

		@Override
		public CompletionStage<?> onBinary(WebSocket opened, ByteBuffer data, boolean last) {
			synchronized (SharingLiveConnection.this) { fail(attempt); }
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket opened, int status, String reason) {
			synchronized (SharingLiveConnection.this) { fail(attempt); }
			return null;
		}

		@Override
		public void onError(WebSocket opened, Throwable error) {
			synchronized (SharingLiveConnection.this) { fail(attempt); }
		}
	}
}
