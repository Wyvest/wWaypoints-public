package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/**
 * The players this client asked the backend to tell it about, and whether the backend has them.
 *
 * The pushed list of nearby players only covers the client's own world. A party member who logs in
 * or out elsewhere on the network is not in it, so the client names the members it cares about and
 * the backend sends a hint when one of them appears, disappears or moves. The hint carries no data;
 * the party presence read it triggers stays authoritative.
 *
 * Nothing here is thread-safe or touches a socket: the live connection calls it under its own lock,
 * sends the frame {@link #next} returns, and feeds the answers back.
 */
final class SharingWatch {
	static final int MAX_NAMES = 200;
	private static final long ANSWER_MS = 10_000L;
	private static final long LOST_RETRY_MS = 5_000L;
	private static final long REFUSED_RETRY_MS = 60_000L;
	private static final long MIN_RETRY_MS = 1_000L;

	private boolean enabled;
	private List<String> wanted = List.of();
	/** What the backend holds for this connection; null while that is not known. */
	private List<String> confirmed;
	private List<String> inFlight;
	private long sequence;
	private long inFlightSeq;
	private long sentAt;
	private long retryAt;

	/** A new connection: the backend starts with an empty watch, and says whether it takes one. */
	void connected(boolean featureAdvertised) {
		enabled = featureAdvertised;
		confirmed = List.of();
		inFlight = null;
		retryAt = 0L;
	}

	void reset() {
		enabled = false;
		confirmed = null;
		inFlight = null;
		retryAt = 0L;
	}

	/** As reset(), but the next connection has nobody to ask for: another account must not get these names. */
	void forget() {
		reset();
		wanted = List.of();
	}

	/** Replaces the wanted names. Names the backend would refuse the whole list for are dropped here. */
	void want(List<String> names) {
		TreeSet<String> clean = new TreeSet<>();
		for (String name : names) {
			if (name == null) continue;
			String lower = name.toLowerCase(Locale.ROOT);
			if (lower.matches("[a-z0-9_]{1,16}")) clean.add(lower);
		}
		wanted = clean.size() > MAX_NAMES ? List.copyOf(clean).subList(0, MAX_NAMES) : List.copyOf(clean);
	}

	/** True only while the backend is known to hold exactly the names this client wants. */
	boolean active() {
		return enabled && confirmed != null && confirmed.equals(wanted);
	}

	/** The frame to send now, or null when nothing needs sending or it is too soon. */
	String next(long now) {
		if (!enabled || confirmed == null || inFlight != null || now < retryAt || confirmed.equals(wanted)) return null;
		inFlight = wanted;
		inFlightSeq = ++sequence;
		sentAt = now;
		JsonObject frame = new JsonObject();
		frame.addProperty("type", "watch");
		frame.addProperty("seq", inFlightSeq);
		JsonArray names = new JsonArray();
		inFlight.forEach(names::add);
		frame.add("names", names);
		return frame.toString();
	}

	/** The frame could not be written. */
	void sendFailed(long now) {
		inFlight = null;
		retryAt = now + LOST_RETRY_MS;
	}

	/**
	 * The backend's answer. Returns true when it confirmed a non-empty list, which is when the client
	 * should read once more: a player may have changed between its last read and the watch taking hold.
	 */
	boolean answer(long seq, boolean accepted, int status, long retryMs, long now) {
		if (inFlight == null || seq != inFlightSeq) return false;
		List<String> sent = inFlight;
		inFlight = null;
		if (accepted) {
			confirmed = sent;
			return !sent.isEmpty();
		}
		// A busy answer comes back when the backend says. Anything else would be refused again, so it
		// waits long enough not to become a loop; the client keeps its older behaviour meanwhile.
		retryAt = now + (status == 429 ? Math.max(retryMs, MIN_RETRY_MS) : REFUSED_RETRY_MS);
		return false;
	}

	/** An answer that never came: sent again later, as a refusal would be. */
	void expire(long now) {
		if (inFlight != null && now - sentAt >= ANSWER_MS) {
			inFlight = null;
			retryAt = now + LOST_RETRY_MS;
		}
	}
}
