package com.wwaypoints.client.sharing;

import com.google.gson.JsonElement;

/**
 * How fast the backend asks this client to go, as last told over the stream.
 *
 * The backend tracks its own load and says so in the ready frame and whenever the
 * level changes. Every value is clamped to a range the client is willing to
 * honour in either direction: a server that asks for nothing at all, or for an
 * hour between presence updates, gets a bounded result rather than a client that
 * floods or goes silent. The defaults are what an idle backend asks for, and are
 * used until a frame says otherwise and again after a reset.
 */
record SharingStreamPace(long presenceMillis, long readMillis, long reconnectMillis) {
	static final SharingStreamPace DEFAULT = new SharingStreamPace(5_000L, 3_000L, 5_000L);
	private static final long MIN = 1_000L;
	private static final long MAX = 120_000L;

	/** Reads a pace object; a missing or malformed one leaves {@code current} in place. */
	static SharingStreamPace parse(JsonElement element, SharingStreamPace current) {
		if (element == null || !element.isJsonObject()) return current;
		var pace = element.getAsJsonObject();
		return new SharingStreamPace(
			field(pace, "presence_ms", current.presenceMillis()),
			field(pace, "read_ms", current.readMillis()),
			field(pace, "reconnect_ms", current.reconnectMillis()));
	}

	private static long field(com.google.gson.JsonObject pace, String name, long fallback) {
		var value = pace.get(name);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return fallback;
		return Math.max(MIN, Math.min(MAX, value.getAsLong()));
	}
}
