package com.wwaypoints.client.sharing;

import com.google.gson.JsonElement;

/**
 * How fast the backend asks this client to go, as last told over the stream.
 *
 * The backend tracks its own load and says so in the ready frame and whenever the
 * level changes. Every value is clamped to a range the client is willing to
 * honour in either direction: a server that asks for nothing at all, or for an
 * hour between presence updates, gets a bounded result rather than a client that
 * floods or goes silent.
 *
 * The defaults are what an idle backend asks for, and they equal the values the
 * client used before the backend could ask, so nothing changes until it does. A
 * field the backend omits keeps its previous value, which is what lets the
 * backend add a new pace field later without every older client misreading it.
 *
 * <ul>
 *   <li>presence: least gap between presence publications that only move the tab list</li>
 *   <li>read: least gap between consecutive resource reads</li>
 *   <li>reconnect: base delay before reconnecting a dropped socket</li>
 *   <li>discovery: least gap between player-discovery and roster reads</li>
 *   <li>upload: how long an edit settles before it is uploaded</li>
 *   <li>retry: floor under every retry of a failed background request</li>
 * </ul>
 */
record SharingStreamPace(long presenceMillis, long readMillis, long reconnectMillis,
	long discoveryMillis, long uploadMillis, long retryMillis) {
	static final SharingStreamPace DEFAULT = new SharingStreamPace(5_000L, 3_000L, 5_000L, 3_000L, 350L, 1_000L);
	private static final long MAX = 120_000L;

	/** The three original fields, with the rest at their defaults. */
	SharingStreamPace(long presenceMillis, long readMillis, long reconnectMillis) {
		this(presenceMillis, readMillis, reconnectMillis,
			DEFAULT.discoveryMillis, DEFAULT.uploadMillis, DEFAULT.retryMillis);
	}

	/** Reads a pace object; a missing or malformed one leaves {@code current} in place. */
	static SharingStreamPace parse(JsonElement element, SharingStreamPace current) {
		if (element == null || !element.isJsonObject()) return current;
		var pace = element.getAsJsonObject();
		return new SharingStreamPace(
			field(pace, "presence_ms", current.presenceMillis(), 1_000L, MAX),
			field(pace, "read_ms", current.readMillis(), 1_000L, MAX),
			field(pace, "reconnect_ms", current.reconnectMillis(), 1_000L, MAX),
			field(pace, "discovery_ms", current.discoveryMillis(), 1_000L, MAX),
			// An edit must not wait long enough to be lost to a closed game.
			field(pace, "upload_ms", current.uploadMillis(), DEFAULT.uploadMillis, 30_000L),
			field(pace, "retry_ms", current.retryMillis(), 1_000L, 300_000L));
	}

	private static long field(com.google.gson.JsonObject pace, String name, long fallback, long min, long max) {
		var value = pace.get(name);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return fallback;
		return Math.max(min, Math.min(max, value.getAsLong()));
	}

	// The pace the running mod follows. The deep schedulers read it instead of being
	// handed it, so a new pace field reaches them without new plumbing.
	private static volatile SharingStreamPace current = DEFAULT;

	static SharingStreamPace current() { return current; }

	static void publish(SharingStreamPace pace) { current = pace; }

	/** Back to the defaults: a new account must not inherit the previous one's pace. */
	static void reset() { current = DEFAULT; }
}
