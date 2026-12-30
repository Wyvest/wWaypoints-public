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

/**
 * Optional refresh hints. Authenticated REST remains authoritative for all shared data.
 *
 * This speaks the v3 stream, which carries the v2 signals unchanged and adds the
 * backend's pacing: how soon to publish presence, how soon to read again and how
 * long to wait before reconnecting. A refused connection is retried no sooner
 * than the Retry-After it was refused with, and a client that exhausts its attempt
 * budget keeps trying, slowly, rather than waiting for a relaunch.
 *
 * The v2 stream differs from v1 in carrying the revision each
 * signal refers to. A signal whose revision the client already holds produces no
 * refresh at all, which removes the read rather than making it cheaper: on v1 a
 * reconnect always re-read everything, and 43% of production traffic arrived as
 * conditional reads that ended in 304.
 *
 * v2 also carries an account channel for entitlement changes and waiting
 * messages, which is what lets this client stop polling /api/v1/auth/session
 * every thirty seconds the way 0.8.0 does.
 */
final class SharingLiveConnection {
	static final int PARTY = 1;
	static final int FOLDERS = 2;
	static final int INBOX = 4;
	static final int ALL = PARTY | FOLDERS | INBOX;
	/** Entitlement changed, or a message is waiting. Never implied by ALL. */
	static final int CLIENT = 8;
	static final int PRESENCE = 16;
	/** Proven world-only discovery change; can skip a confirmed Party roster read. */
	static final int WORLD_PRESENCE = 64;
	/** A player this client asked about appeared, left or moved, or the watch just took hold: read party presence again. */
	static final int WATCHED = 128;
	/** A successful socket establishment, not a data invalidation. */
	static final int OPENED = 32;
	private static final long STALE_MS = 130_000L;
	/** Longest wait between attempts, and the cadence once the attempt budget is spent. */
	private static final long SLOW_RETRY_MS = 300_000L;
	/**
	 * Largest frame accepted before the connection is treated as hostile.
	 *
	 * A full roster can contain 200 entries, and one delta can replace all 200.
	 * This bound fits both server messages while capping fragmented input.
	 */
	private static final int MAX_MESSAGE_CHARS = 32_768;
	/**
	 * Connection attempts before the client stops trying and says so.
	 *
	 * Giving up is a deliberate choice rather than retrying forever. Ten attempts
	 * with the existing one-to-sixty-second backoff spans several minutes, which
	 * is far longer than a restart or a deployment, so reaching the end of the
	 * budget means something is wrong that the client cannot fix by waiting. The
	 * player is told once instead of the socket churning silently for an hour.
	 *
	 * reset() clears the budget, so switching account recovers without a relaunch.
	 */
	static final int MAX_CONNECT_ATTEMPTS = 10;
	/**
	 * How long a connection must stay up before it counts as healthy.
	 *
	 * 0.9.1 cleared the budget and the backoff on the ready frame itself, so a
	 * socket that died a moment after ready reconnected at the base delay forever.
	 * Only a connection that has survived this long clears them now; a quicker drop
	 * keeps escalating like any other failure.
	 */
	static final long STABLE_MS = 60_000L;
	/**
	 * Longest a superseded handshake may block the next one.
	 *
	 * The JDK cannot cancel an opening handshake, so a superseded attempt is left to
	 * finish (and is then aborted) while no other starts. Its own connect timeout is
	 * eight seconds; this bound only guards against a future that never completes.
	 */
	static final long SUPERSEDED_HANDSHAKE_MS = 30_000L;
	private final Connector connector;
	private final LongSupplier clock;
	private final LongSupplier jitter;
	/** Closed until the launch check has said this release is served. */
	private final java.util.function.BooleanSupplier gate;
	private volatile SharingStreamPace pace = SharingStreamPace.DEFAULT;
	private String token = "";
	private long generation;
	private long retryAt;
	private long retryDelay = SharingStreamPace.DEFAULT.reconnectMillis();
	private long lastMessageAt;
	private boolean connecting;
	private boolean ready;
	/** When the current socket became ready; it is healthy once STABLE_MS have passed. */
	private long readyAt;
	/** The one handshake that may be in flight, superseded or not, and when it began. */
	private CompletableFuture<WebSocket> handshake;
	private long handshakeAt;
	private long handshakeAttempt;
	/** One drop notice and one recovery notice per unstable run, not one per flap. */
	private boolean dropAnnounced;
	private boolean recoveryAnnounced;
	/**
	 * Consecutive failed connection attempts since the last healthy connection.
	 *
	 * Reset once a connection has stayed up for STABLE_MS, and by reset(), which runs
	 * only when the account changes, so signing out and back in recovers without
	 * restarting the game. A world change or a gate closure keeps it.
	 */
	private int failures;
	/** Set once the attempt budget is spent; attempts continue at the slow cadence. */
	private boolean exhausted;
	private int refresh;
	private WebSocket socket;
	// Last revision observed per channel, and whether any baseline is held at
	// all. Without a baseline the client has to read; with one it can compare.
	private boolean baseline;
	private long revAll, revParty, revFolders, revClient, revPresence;
	private final SharingPresenceHints presenceHints = new SharingPresenceHints();
	/** What happens when the backend says this release is retired. A seam so tests do not latch the shared gate. */
	private java.util.function.Consumer<SharingBlockReason> retire = SharingLaunchGate.SHARED::markBlocked;
	private boolean retired;

	private boolean permitted() { return !retired && gate.getAsBoolean(); }

	private void retireRelease(SharingBlockReason reason) {
		if (retired) return;
		retired = true;
		retire.accept(reason);
		reset();
	}

	void onRetired(Runnable hook) { retire = hook == null ? SharingLaunchGate.SHARED::markBlocked : reason -> hook.run(); }
	void onBlocked(java.util.function.Consumer<SharingBlockReason> hook) { retire = hook == null ? SharingLaunchGate.SHARED::markBlocked : hook; }
	/** Longest a presence report may wait for the backend's answer before it counts as failed. */
	private static final long PRESENCE_ANSWER_MS = 10_000L;
	/** Handshakes in any minute, whatever the reason for them. */
	private static final int MAX_HANDSHAKES = 6;
	private static final long HANDSHAKE_WINDOW_MS = 60_000L;
	/** Wait after an intentional close, plus a uniform spread to absorb mass kicks. */
	private static final long LEAVE_WAIT_MS = 1_000L;
	private static final long LEAVE_SPREAD_MS = 5_000L;
	/**
	 * Least gap from the last handshake after an intentional close, before up to LEAVE_JITTER_MS
	 * more. A close therefore costs at most 15 s: five such handshakes fit a minute, and the
	 * sixth is the one free of this gap when no more than one preceded it in that minute.
	 */
	private static final long LEAVE_SPACING_MS = 12_000L;
	private static final long LEAVE_JITTER_MS = 3_000L;
	private final java.util.ArrayDeque<Long> handshakes = new java.util.ArrayDeque<>();
	/** Set from the ready frame of this connection: a REST disconnect is enough to withdraw the player. */
	private boolean disconnectWithdraws;
	/** Set from the ready frame: only a backend that says it takes presence frames is sent any. */
	private boolean presenceFrames;
	private long presenceSeq;
	/** The last presence report sent before the most recent world change. */
	private long reportsBeforeWorldChange;
	private final java.util.Map<Long, AwaitedPresence> awaitedPresence = new java.util.LinkedHashMap<>();
	private CompletableFuture<?> lastSend = CompletableFuture.completedFuture(null);
	/** The nearby-player list the backend pushes, when it says it does. */
	private final SharingRoster roster = new SharingRoster();
	/** The players this client asked the backend to tell it about. */
	private final SharingWatch watch = new SharingWatch();

	private record AwaitedPresence(CompletableFuture<Boolean> future, long sentAt) { }

	SharingLiveConnection() {
		this(defaultConnector(), System::currentTimeMillis, () -> ThreadLocalRandom.current().nextLong(1_000L),
			SharingLaunchGate.SHARED::open);
	}

	SharingLiveConnection(Connector connector, LongSupplier clock, LongSupplier jitter) {
		this(connector, clock, jitter, () -> true);
	}

	/** {@code jitter} supplies a sample in thousandths from 0 to 999. */
	SharingLiveConnection(Connector connector, LongSupplier clock, LongSupplier jitter, java.util.function.BooleanSupplier gate) {
		this.connector = connector;
		this.clock = clock;
		this.jitter = jitter;
		this.gate = gate;
	}

	/** What the backend last asked of this client. */
	SharingStreamPace pace() { return pace; }

	private static Connector defaultConnector() {
		HttpClient http = SharingHttpTransport.httpClient();
		return (token, listener) -> http.newWebSocketBuilder()
			.connectTimeout(Duration.ofSeconds(8))
			.header("Authorization", "Bearer " + token)
			.header("X-WSmoothie-Client", "wWaypoints")
			// The handshake must report the release like every other request.
			// Messages are pushed down this socket and the backend filters them
			// by the version it is told, so without this header a client that is
			// running 0.8.1 looks like an unknown version and silently receives
			// nothing that was aimed at a specific release.
			.header("X-WWaypoints-Version", ClientReleaseVersion.current())
			.header("X-WWaypoints-Large-Roster", "1")
			.buildAsync(SharingApiClient.STREAM, listener);
	}

	synchronized void tick(String nextToken) {
		String next = nextToken == null ? "" : nextToken;
		// Only an account change, including signing out, starts the socket's state over.
		if (!token.equals(next)) {
			reset();
			token = next;
		}
		if (token.isBlank()) return;
		// Nothing is opened, retried or counted until the launch check has cleared
		// this release; a deprecated one never connects at all. Closing for the gate
		// keeps the backoff and pace, so a gate that reopens does not reconnect at once.
		if (!permitted()) {
			if (socket != null || connecting || refresh != 0) suspend();
			return;
		}
		long now = clock.getAsLong();
		if (!ready) {
			// Without a live stream the only pace the backend can send rides on HTTP.
			SharingStreamPace served = SharingHttpPace.take(pace);
			if (served != null) {
				pace = served;
				SharingStreamPace.publish(pace);
			}
		}
		promoteIfStable(now);
		expirePresence(now);
		watch.expire(now);
		pumpWatch(now);
		if (socket != null && now - lastMessageAt >= STALE_MS) fail(generation);
		if (socket != null || connecting || now < retryAt) return;
		// Single flight: a superseded handshake still in progress blocks the next one.
		if (handshake != null && !handshake.isDone() && now - handshakeAt < SUPERSEDED_HANDSHAKE_MS) return;
		while (!handshakes.isEmpty() && now - handshakes.peekFirst() >= HANDSHAKE_WINDOW_MS) handshakes.removeFirst();
		if (handshakes.size() >= MAX_HANDSHAKES) return;
		handshakes.addLast(now);
		connecting = true;
		long attempt = ++generation;
		String attemptToken = token;
		try {
			CompletableFuture<WebSocket> opening = connector.connect(token, new Listener(attempt));
			handshake = opening;
			handshakeAt = now;
			handshakeAttempt = attempt;
			opening.whenComplete((opened, error) -> {
				synchronized (SharingLiveConnection.this) {
					if (handshake == opening) handshake = null;
					if (attempt != generation || !permitted()) {
						if (opened != null) opened.abort();
						// Leaving a world superseded it, but the backend's refusal, or its absence, still stands.
						else if (error != null && permitted() && token.equals(attemptToken) && socket == null && !connecting)
							failed(clock.getAsLong(), served(error), false);
					} else if (error != null) {
						fail(attempt, served(error));
					}
				}
			});
		} catch (RuntimeException error) {
			com.wwaypoints.WaypointsMod.LOGGER.warn("wWaypoints stream: connect threw", error);
			fail(attempt);
		}
	}

	/** Acts on a refused handshake's status and returns how long it asked this client to stay away. */
	private long served(Throwable error) {
		Throwable cause = error instanceof java.util.concurrent.CompletionException ? error.getCause() : error;
		if (!(cause instanceof java.net.http.WebSocketHandshakeException rejected)) return 0L;
		int status = rejected.getResponse().statusCode();
		if (status == 401 || status == 403) refresh |= CLIENT;
		if (status == SharingRetryBackoff.DEPRECATED) retireRelease(SharingBlockReason.fromResponse(rejected.getResponse()));
		// A refusal says how long to stay away. 0.8.1 ignored this and retried within seconds,
		// which is what turned an overloaded backend into a connection storm.
		return SharingRetryBackoff.parseRetryAfter(
			rejected.getResponse().headers().firstValue("Retry-After").orElse(""), System.currentTimeMillis());
	}

	synchronized boolean connected() {
		return ready && permitted();
	}

	/** Whether this account's current backend promises guarded withdrawals. */
	synchronized boolean disconnectWithdraws(String forToken) {
		return ready && disconnectWithdraws && token.equals(forToken) && permitted();
	}

	/** Whether presence currently travels down this socket rather than over HTTP. */
	synchronized boolean carriesPresence() {
		return ready && presenceFrames && socket != null && permitted();
	}

	/**
	 * The player left or changed world. The socket is account-scoped and stays up;
	 * only the pushed roster, which describes the old location, stops answering
	 * until the next acknowledged presence report says where the player is now.
	 */
	synchronized void worldChanged() {
		reportsBeforeWorldChange = presenceSeq;
		roster.awaitReport();
	}

	private static boolean advertises(com.google.gson.JsonObject event, String feature) {
		var features = event.get("features");
		if (features == null || !features.isJsonArray()) return false;
		for (var entry : features.getAsJsonArray()) {
			if (entry.isJsonPrimitive() && feature.equals(entry.getAsString())) return true;
		}
		return false;
	}

	/**
	 * Reports presence down the open socket instead of as a request of its own.
	 *
	 * Returns null whenever the socket cannot take it: not connected, a backend that
	 * has not said it accepts presence frames, or a
	 * different account. The caller then uses REST, so a missing feature costs
	 * efficiency and never presence. The answer arrives as a frame; a refusal carries
	 * the same status and delay a REST response would, so the caller's existing
	 * back-off applies unchanged.
	 */
	synchronized CompletableFuture<Boolean> sendPresence(String forToken, SharingWorldContext context) {
		if (!permitted() || !ready || !presenceFrames || socket == null || !token.equals(forToken)) return null;
		long seq = ++presenceSeq;
		com.google.gson.JsonObject frame = SharingApiClient.contextJson(context);
		frame.addProperty("type", "presence");
		frame.addProperty("seq", seq);
		CompletableFuture<Boolean> answer = new CompletableFuture<>();
		awaitedPresence.put(seq, new AwaitedPresence(answer, clock.getAsLong()));
		WebSocket destination = socket;
		long attempt = generation;
		// A watch write can still be in flight when initial presence is due. Keep
		// presence on this socket: REST cannot establish its realtime roster.
		lastSend = lastSend.handle((ignored, error) -> null).thenCompose(ignored -> {
			synchronized (SharingLiveConnection.this) {
				if (!permitted() || generation != attempt || socket != destination || !ready || !awaitedPresence.containsKey(seq))
					return CompletableFuture.failedFuture(new java.io.IOException("Presence connection changed or timed out."));
				return destination.sendText(frame.toString(), true);
			}
		});
		long sent = seq;
		lastSend.whenComplete((ignored, error) -> {
			if (error != null) synchronized (SharingLiveConnection.this) {
				AwaitedPresence lost = awaitedPresence.remove(sent);
				if (lost != null) settle(lost.future(), error);
			}
		});
		return answer;
	}

	/**
	 * The nearby players from the pushed list, or empty when the backend does not push one,
	 * the list is behind this client's last report, or the answer would not be exact.
	 */
	synchronized java.util.Optional<java.util.List<SharingApiClient.Player>> rosterPlayers(String forToken) {
		if (!permitted() || !ready || !token.equals(forToken)) return java.util.Optional.empty();
		return roster.players();
	}

	/**
	 * Names the players whose arrival, departure or move this client wants to hear about. The list
	 * replaces the previous one and is sent when the socket is up, again after a reconnect, and when
	 * it changes; a backend that does not take a watch never sees it.
	 */
	synchronized void watch(String forToken, java.util.List<String> names) {
		if (!permitted() || !token.equals(forToken)) return;
		watch.want(names);
		pumpWatch(clock.getAsLong());
	}

	private void pumpWatch(long now) {
		if (!permitted() || !ready || socket == null || !lastSend.isDone()) return;
		String frame = watch.next(now);
		if (frame == null) return;
		try {
			lastSend = socket.sendText(frame, true);
		} catch (RuntimeException error) {
			watch.sendFailed(now);
			return;
		}
		lastSend.whenComplete((ignored, error) -> {
			if (error != null) synchronized (SharingLiveConnection.this) { watch.sendFailed(clock.getAsLong()); }
		});
	}

	private void settleWatch(com.google.gson.JsonObject event, boolean accepted) {
		long now = clock.getAsLong();
		// A confirmed list asks for one more read, in case a player changed before the watch took hold.
		if (watch.answer(revisionOf(event, "seq"), accepted, (int) revisionOf(event, "status"), revisionOf(event, "retry_ms"), now)) refresh |= WATCHED;
		pumpWatch(now);
	}

	private void settlePresence(com.google.gson.JsonObject event, boolean accepted) {
		long seq = revisionOf(event, "seq");
		AwaitedPresence awaited = awaitedPresence.remove(seq);
		if (awaited == null) return;
		if (accepted) {
			// An answer to a report from the previous world does not describe this one.
			roster.require(revisionOf(event, "roster_rev"), seq > reportsBeforeWorldChange);
			settle(awaited.future(), null);
			return;
		}
		int status = (int) revisionOf(event, "status");
		long retryMs = revisionOf(event, "retry_ms");
		// The same verdict a 426 on any request carries: this release is retired.
		if (status == SharingRetryBackoff.DEPRECATED) retireRelease(SharingBlockReason.parse(event));
		var code = event.get("error");
		settle(awaited.future(), new SharingApiClient.SharingApiException(status == 0 ? 400 : status,
			code != null && code.isJsonPrimitive() ? code.getAsString() : "presence_refused", retryMs));
	}

	private void expirePresence(long now) {
		var iterator = awaitedPresence.values().iterator();
		while (iterator.hasNext()) {
			AwaitedPresence awaited = iterator.next();
			if (now - awaited.sentAt() < PRESENCE_ANSWER_MS) continue;
			iterator.remove();
			// This socket stays silent about presence: REST carries it until the next connection, and
			// the pushed list, which only an answered report can confirm, no longer stands in for a read.
			presenceFrames = false;
			roster.awaitReport();
			settle(awaited.future(), new java.io.IOException("No answer to a presence report."));
		}
	}

	private void failPresence(Throwable error) {
		presenceFrames = false;
		for (AwaitedPresence awaited : awaitedPresence.values()) settle(awaited.future(), error);
		awaitedPresence.clear();
		lastSend = CompletableFuture.completedFuture(null);
	}

	/**
	 * Completes a report's future off this connection's lock. The continuation runs
	 * the presence cache's code, which holds its own lock while it asks this class to
	 * send; completing here, under ours, would let the two wait for each other.
	 */
	private static void settle(CompletableFuture<Boolean> future, Throwable error) {
		java.util.concurrent.ForkJoinPool.commonPool().execute(() -> {
			if (error == null) future.complete(true); else future.completeExceptionally(error);
		});
	}

	/** Drained on the game thread; several rapid events cause one refresh. */
	synchronized int takeRefresh() {
		if (!permitted()) { dropUnreadRefresh(); return 0; }
		int result = refresh;
		refresh = 0;
		return result;
	}

	/**
	 * Starts over for a different account or a sign-out: the only reset that clears
	 * backoff, budget and pace. World changes, an invalid world context and a
	 * temporarily closed gate must not call this; see suspend(). A handshake still
	 * in flight is superseded here but keeps blocking the next one until it ends.
	 */
	synchronized void reset() {
		if (ready) SharingHttpPace.reset();
		generation++;
		WebSocket previous = socket;
		socket = null;
		connecting = false;
		ready = false;
		refresh = 0;
		token = "";
		retryAt = 0L;
		retryDelay = SharingStreamPace.DEFAULT.reconnectMillis();
		pace = SharingStreamPace.DEFAULT;
		SharingStreamPace.reset();
		failures = 0;
		exhausted = false;
		dropAnnounced = false;
		recoveryAnnounced = false;
		// Revisions belong to an account. Dropping them with the token stops a
		// different account inheriting another's baseline and skipping reads.
		baseline = false;
		failPresence(new java.io.IOException("Stream reset."));
		roster.reset();
		watch.forget();
		presenceHints.reset();
		revAll = revParty = revFolders = revClient = revPresence = 0L;
		if (previous != null) previous.abort();
	}

	/**
	 * Closes the socket without forgetting the account: revisions, pace, budget and
	 * backoff all survive, and any handshake in flight is superseded. Used while the
	 * launch gate is closed. Closing a live or opening socket this way also defers
	 * the next attempt, so a gate that flapped could not reconnect on every tick.
	 */
	synchronized void suspend() {
		boolean active = socket != null || connecting;
		long now = clock.getAsLong();
		close(now);
		if (active) backOff(now, 0L);
	}

	/**
	 * The player left a world or server. A backend that does not withdraw a player on
	 * request goes on listing them while this socket is open, so unless the current
	 * connection said it does, the socket closes. Nothing is announced or counted as a
	 * failure, and backoff, budget and pace survive. The player is off every pushed roster
	 * until the next socket. The leave delay spreads mass rejoins over five seconds at any pace.
	 * An unready connection in an outage also respects the established backoff.
	 * Aborted rather than closed in order, as every release has done: the server drops
	 * the player either way, and an orderly close could wait behind a presence write.
	 */
	synchronized void leaveWorld() {
		worldChanged();
		if (ready && disconnectWithdraws || socket == null && !connecting) return;
		long now = clock.getAsLong();
		boolean wasReady = ready;
		close(now);
		long until = now + LEAVE_WAIT_MS + LEAVE_SPREAD_MS * jitterSample() / 1_000L;
		long recent = handshakes.stream().filter(at -> now - at < HANDSHAKE_WINDOW_MS).count();
		if (recent > 1) until = Math.max(until, handshakeAt + LEAVE_SPACING_MS
			+ LEAVE_JITTER_MS * jitterSample() / 1_000L);
		if (!wasReady && failures > 0) until = Math.max(until, now + spread(baseWait()));
		retryAt = Math.max(retryAt, until);
	}

	/** Ends the connection but not the account's reconnect state. */
	private void close(long now) {
		promoteIfStable(now);
		if (ready) SharingHttpPace.reset();
		dropUnreadRefresh();
		generation++;
		WebSocket previous = socket;
		socket = null;
		connecting = false;
		ready = false;
		failPresence(new java.io.IOException("Stream closed by this client."));
		roster.reset();
		watch.reset();
		if (previous != null) previous.abort();
	}

	/** As suspend(), but the caller dropped its sharing state, so the next connection reads everything. */
	synchronized void suspendAndForget() {
		suspend();
		baseline = false;
	}

	/** A signal nobody acted on must not survive as a revision this client claims to hold. */
	private void dropUnreadRefresh() {
		if (refresh != 0) baseline = false;
		refresh = 0;
	}

	/** A connection that has stayed up for STABLE_MS has earned a fresh budget. */
	private void promoteIfStable(long now) {
		if (!ready || now - readyAt < STABLE_MS) return;
		if (failures == 0 && !exhausted && !dropAnnounced && retryDelay == pace.reconnectMillis()) return;
		failures = 0;
		exhausted = false;
		dropAnnounced = false;
		recoveryAnnounced = false;
		retryDelay = pace.reconnectMillis();
	}

	/** Schedules the next attempt, then doubles the delay for the one after, with jitter. */
	private void backOff(long now, long servedDelayMs) {
		retryAt = Math.max(retryAt, now + spread(Math.max(baseWait(), servedDelayMs)));
		retryDelay = Math.min(SLOW_RETRY_MS, Math.max(retryDelay, pace.reconnectMillis()) * 2L);
	}

	/** After the budget the cadence stays at the slow ceiling: such a client tries again, but rarely. */
	private long baseWait() {
		return failures >= MAX_CONNECT_ATTEMPTS ? SLOW_RETRY_MS : Math.max(retryDelay, pace.reconnectMillis());
	}

	/** Up to double again, so a restart returns clients over a window as wide as the wait, not in one wave. */
	private long spread(long wait) {
		return wait + wait * jitterSample() / 500L;
	}

	private long jitterSample() {
		return Math.max(0L, Math.min(999L, jitter.getAsLong()));
	}

	private void fail(long attempt) { fail(attempt, 0L); }

	private void fail(long attempt, long servedDelayMs) {
		if (attempt != generation) return;
		if (!permitted()) { suspend(); return; }
		long now = clock.getAsLong();
		// Headers seen while the stream was up are older than its own pace.
		if (ready) SharingHttpPace.reset();
		// A drop after a long healthy run starts a new budget; a quick one does not.
		promoteIfStable(now);
		generation++;
		WebSocket previous = socket;
		socket = null;
		connecting = false;
		boolean wasReady = ready;
		failPresence(new java.io.IOException("Stream closed."));
		roster.reset();
		watch.reset();
		// A dropped connection is not a resource change. Reconnect's baseline
		// repairs missed events without switching to an HTTP polling fallback.
		ready = false;
		failed(now, servedDelayMs, wasReady);
		if (previous != null) previous.abort();
	}

	/** Counts a failure, says so when it is worth saying, and schedules the next attempt. */
	private void failed(long now, long servedDelayMs, boolean wasReady) {
		failures++;
		if (failures == MAX_CONNECT_ATTEMPTS) {
			exhausted = true;
			announceExhausted();
		} else if (failures < MAX_CONNECT_ATTEMPTS && wasReady && !dropAnnounced) {
			// Only worth mentioning when a working connection dropped. Failing to
			// establish one is announced once the budget runs out, not on each try,
			// which would put a notice on screen ten times over several minutes.
			// A socket that keeps dropping right after ready is announced once.
			dropAnnounced = true;
			recoveryAnnounced = false;
			announceDropped();
		}
		backOff(now, servedDelayMs);
	}

	/**
	 * Where connection notices go.
	 *
	 * Indirected through a sink so the state machine stays testable off the game
	 * thread: the default posts a toast, and a test can substitute a recorder
	 * without a window, a font or a Minecraft instance.
	 */
	public interface NoticeSink {
		void connected(boolean recovered);

		void dropped();

		void exhausted();
	}

	static final String RECONNECTED_TEXT = "Reconnected to backend successfully";
	static final String DROPPED_TEXT = "Lost connection to backend. Reconnecting…";
	static final String EXHAUSTED_TEXT = "Could not connect to backend. Still trying in the background.";

	private static final NoticeSink DEFAULT_NOTICES = new NoticeSink() {
		@Override public void connected(boolean recovered) {
			com.wwaypoints.client.screen.UiToast.post("connection", "Backend connection", RECONNECTED_TEXT,
				com.wwaypoints.client.screen.UiToast.Level.GOOD,
				com.wwaypoints.client.screen.UiToast.Icon.CONNECTION, System.currentTimeMillis());
		}

		@Override public void dropped() {
			com.wwaypoints.client.screen.UiToast.post("connection", "Backend connection", DROPPED_TEXT,
				com.wwaypoints.client.screen.UiToast.Level.WARN,
				com.wwaypoints.client.screen.UiToast.Icon.CONNECTION, System.currentTimeMillis());
		}

		@Override public void exhausted() {
			com.wwaypoints.client.screen.UiToast.post("connection", "Backend connection", EXHAUSTED_TEXT,
				com.wwaypoints.client.screen.UiToast.Level.BAD,
				com.wwaypoints.client.screen.UiToast.Icon.CONNECTION, System.currentTimeMillis());
		}
	};
	private static NoticeSink notices = DEFAULT_NOTICES;

	/** Test seam. Passing null restores the toast-posting default. */
	static void noticeSink(NoticeSink sink) {
		notices = sink == null ? DEFAULT_NOTICES : sink;
	}

	private void announceConnected(boolean recovered) {
		if (!recovered) return;
		NoticeSink sink = notices;
		if (sink != null) sink.connected(recovered);
	}

	private void announceDropped() {
		NoticeSink sink = notices;
		if (sink != null) sink.dropped();
	}

	private void announceExhausted() {
		NoticeSink sink = notices;
		if (sink != null) sink.exhausted();
	}

	private static long revisionOf(com.google.gson.JsonObject event, String field) {
		var value = event.get(field);
		return value != null && value.isJsonPrimitive() ? value.getAsLong() : 0L;
	}

	/**
	 * The ready frame carries every channel's current revision. On the first
	 * connection of a session there is nothing to compare against and everything
	 * must be read. On a later reconnect, only the channels that actually moved
	 * while the socket was down produce a refresh, so a brief disconnect no
	 * longer costs a full re-read of four resources.
	 */
	private void acceptBaseline(com.google.gson.JsonObject event) {
		long all = revisionOf(event, "rev");
		long party = revisionOf(event, "party");
		long folders = revisionOf(event, "folders");
		long client = revisionOf(event, "client");
		long presence = revisionOf(event, "presence");
		refresh |= OPENED;
		if (!baseline) {
			// A first connection knows nothing, so it reads everything once,
			// including the account channel. Without CLIENT here a launch would
			// never learn about a waiting message, because nothing else asks:
			// there is no timer anywhere in this path by design.
			refresh |= ALL | CLIENT | PRESENCE;
		} else {
			if (all != revAll) refresh |= ALL;
			if (party != revParty) refresh |= PARTY;
			if (folders != revFolders) refresh |= FOLDERS;
			if (client != revClient) refresh |= CLIENT;
			refresh |= presenceHints.accept(event, presence != revPresence);
		}
		revAll = all;
		revParty = party;
		revFolders = folders;
		revClient = client;
		revPresence = presence;
		if (!baseline) presenceHints.accept(event, true);
		baseline = true;
	}

	/**
	 * A change signal names one channel and the revision it moved to. An
	 * unchanged revision means this client already holds that state, which
	 * happens whenever its own write produced the signal, so it reads nothing.
	 */
	private void acceptChange(com.google.gson.JsonObject event) {
		String kind = event.has("kind") ? event.get("kind").getAsString() : "all";
		long revision = revisionOf(event, "rev");
		switch (kind) {
			case "presence" -> {
				if (revision != 0L && revision == revPresence) return;
				boolean changed = revision == 0L || revision != revPresence;
				revPresence = revision;
				refresh |= presenceHints.accept(event, changed);
			}
			case "party" -> {
				if (revision != 0L && revision == revParty) return;
				revParty = revision;
				refresh |= PARTY;
			}
			case "folders" -> {
				if (revision != 0L && revision == revFolders) return;
				revFolders = revision;
				refresh |= FOLDERS;
			}
			case "client" -> {
				if (revision != 0L && revision == revClient) return;
				revClient = revision;
				refresh |= CLIENT;
			}
			default -> {
				if (revision != 0L && revision == revAll) return;
				revAll = revision;
				refresh |= ALL;
			}
		}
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
				// Opened, current or not: the handshake itself is over.
				if (handshakeAttempt == attempt) handshake = null;
				if (attempt != generation || !permitted()) {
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
				if (!permitted()) { suspend(); return null; }
				if (data.length() > MAX_MESSAGE_CHARS - message.length()) {
					fail(attempt);
					return null;
				}
				message.append(data);
				if (last) {
					try {
						var event = JsonParser.parseString(message.toString()).getAsJsonObject();
						var typeElement = event.get("type");
						String type = typeElement != null && typeElement.isJsonPrimitive() ? typeElement.getAsString() : "";
						if ("ready".equals(type)) {
							boolean recovered = failures > 0 && !recoveryAnnounced;
							ready = true;
							readyAt = clock.getAsLong();
							pace = SharingStreamPace.parse(event.get("pace"), pace);
							SharingStreamPace.publish(pace);
							presenceFrames = advertises(event, "presence");
							disconnectWithdraws = advertises(event, "disconnect_withdraws");
							watch.connected(advertises(event, "watch"));
							if (advertises(event, "roster")) roster.install(event.get("roster")); else roster.reset();
							// The budget and backoff clear only after this socket has stayed
							// up for STABLE_MS (promoteIfStable), never on ready itself.
							if (recovered) recoveryAnnounced = true;
							announceConnected(recovered);
							acceptBaseline(event);
							pumpWatch(clock.getAsLong());
						} else if ("roster".equals(type) && ready) {
							// The list changed. A skipped revision means a change was missed, which only a
							// reconnect, starting from the full list, can repair.
							if (!roster.apply(event)) {
								fail(attempt);
								return null;
							}
							refresh |= WORLD_PRESENCE;
						} else if (("presence_ack".equals(type) || "presence_nack".equals(type)) && ready) {
							settlePresence(event, "presence_ack".equals(type));
						} else if ("party_presence".equals(type) && ready) {
							// A player this client asked about appeared, left or moved. The hint carries no data.
							refresh |= WATCHED;
						} else if (("watch_ack".equals(type) || "watch_nack".equals(type)) && ready) {
							settleWatch(event, "watch_ack".equals(type));
						} else if ("changed".equals(type) && ready) {
							acceptChange(event);
						} else if ("pace".equals(type) && ready) {
							// The backend's load moved. Applied from the next decision on;
							// nothing already scheduled is cancelled.
							pace = SharingStreamPace.parse(event.get("pace"), pace);
							SharingStreamPace.publish(pace);
						} else if ("deprecated".equals(type)) {
							// The backend retired this release while the socket was open. Nothing more
							// is sent, and no reconnect follows: the launch gate stays closed.
							retireRelease(SharingBlockReason.parse(event));
							return null;
						} else if ("retry".equals(type)) {
							// The backend asks this client to come back later. Honoured as a
							// refusal would be: close, then wait at least that long.
							long after = event.has("after_ms") && event.get("after_ms").isJsonPrimitive()
								? Math.max(1_000L, Math.min(600_000L, event.get("after_ms").getAsLong())) : pace.reconnectMillis();
							fail(attempt, after);
							return null;
						} else if ("message".equals(type)) {
							// Sent in full by the backend. The client never asks
							// for these; a request per message per player would
							// cost more than the payload being delivered.
							ClientMessage pushed = ClientMessage.fromSignal(event);
							if (pushed != null) ClientMessageService.get().deliver(pushed);
						}
						// Anything else is a frame this release does not know. The backend
						// can add one without a new client, so it is skipped, not fatal:
						// treating it as an error would drop every connected player at once.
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
				if (!permitted()) { suspend(); return null; }
				lastMessageAt = clock.getAsLong();
				opened.request(1);
				// java.net.http already replies to Ping with one protocol Pong.
				return null;
			}
		}

		@Override
		public CompletionStage<?> onBinary(WebSocket opened, ByteBuffer data, boolean last) {
			synchronized (SharingLiveConnection.this) { fail(attempt); }
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket opened, int status, String reason) {
			synchronized (SharingLiveConnection.this) {
				if (attempt == generation && (status == 4426 || reason != null && reason.contains("client_outdated"))) {
					retireRelease(SharingBlockReason.parse(reason));
				}
				if (attempt == generation && status == 1008) refresh |= CLIENT;
				fail(attempt);
			}
			return null;
		}

		@Override
		public void onError(WebSocket opened, Throwable error) {
			synchronized (SharingLiveConnection.this) { fail(attempt); }
		}
	}
}
