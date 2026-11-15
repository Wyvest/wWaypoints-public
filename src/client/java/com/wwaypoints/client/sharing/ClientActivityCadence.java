package com.wwaypoints.client.sharing;

import java.util.HashMap;
import java.util.Map;

/**
 * One activity registration per verified account launch. A transient failure is
 * retried with backoff; nothing else here is timed.
 *
 * The retry exists because this registration is the only thing that can create an
 * account's analytics row. The hourly observation an open socket performs joins the
 * account's previous row, so it maintains a registration but can never create one.
 * An account whose single attempt was refused therefore stayed invisible to
 * analytics for the life of its session token, which is thirty days.
 *
 * That was not hypothetical. On 2026-10-04 the backend spent an hour refusing about
 * half of all requests, and under the previous behaviour every player who launched
 * during it would have been erased from the dashboard until their session expired.
 *
 * Permanent answers are not retried. Repeating an unauthorised or forbidden result
 * cannot change it, and a client that is not allowed to register should stop asking.
 * This cadence also keeps analytics retries much quieter than ordinary sharing
 * recovery; the shared transport's backend cooldown remains an additional floor.
 */
final class ClientActivityCadence {
	// Thirty seconds is long enough that whatever refused the first attempt has
	// usually passed, and the ceiling holds a persistently failing client to four
	// requests an hour.
	private static final long FIRST_RETRY_MS = 30_000L;
	private static final long MAX_RETRY_MS = 900_000L;
	private static final int MAX_BACKOFF_DOUBLINGS = 5;

	private final Map<String, Account> accounts = new HashMap<>();
	private String account = "", session = "";
	private long generation;
	private Ticket pending;

	synchronized Ticket begin(String identity, String token, long now) {
		if (identity.isBlank() || token.isBlank()) { pause(); return null; }
		if (!account.equals(identity) || !session.equals(token)) {
			generation++;
			pending = null;
			account = identity;
			session = token;
		}
		// Retain completed registrations across world changes and reconnects.
		if (!accounts.containsKey(identity) && accounts.size() >= 32) return null;
		Account state = accounts.computeIfAbsent(identity, key -> new Account());
		if (pending != null || state.registered) return null;
		boolean sameSession = token.equals(state.attemptedSession);
		if (sameSession && (state.refusedPermanently || now < state.retryAfter)) return null;
		// A fresh session is a fresh chance: the refusal may have been about the old
		// token rather than the account.
		if (!sameSession) {
			state.failures = 0;
			state.retryAfter = 0;
			state.refusedPermanently = false;
		}
		state.attemptedSession = token;
		pending = new Ticket(identity, generation);
		return pending;
	}

	synchronized void complete(Ticket ticket, int status, long now) {
		complete(ticket, status, now, 0);
	}

	synchronized void complete(Ticket ticket, int status, long now, long retryAfterMillis) {
		if (pending != ticket || ticket.generation != generation) return;
		pending = null;
		Account state = accounts.get(ticket.account);
		if (state == null) return;
		if (status == 204) {
			state.registered = true;
			state.failures = 0;
			state.retryAfter = 0;
			return;
		}
		if (!retryable(status)) {
			state.refusedPermanently = true;
			return;
		}
		state.retryAfter = now + Math.max(Math.max(0, retryAfterMillis),
			Math.min(MAX_RETRY_MS, FIRST_RETRY_MS << Math.min(state.failures, MAX_BACKOFF_DOUBLINGS)));
		state.failures++;
	}

	/**
	 * Whether asking again could plausibly produce a different answer.
	 *
	 * Zero is reported when the exchange never produced a status at all, which
	 * covers a timeout or a dropped connection. A refusal and a server fault are
	 * both conditions the server itself describes as temporary.
	 */
	private static boolean retryable(int status) {
		return status == 0 || status == 429 || (status >= 500 && status <= 504);
	}

	synchronized void pause() {
		if (!account.isEmpty() || pending != null) generation++;
		account = "";
		session = "";
		pending = null;
	}

	record Ticket(String account, long generation) { }
	private static final class Account {
		boolean registered;
		boolean refusedPermanently;
		String attemptedSession = "";
		long retryAfter;
		int failures;
	}
}
