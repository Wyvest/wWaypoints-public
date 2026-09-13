package com.wwaypoints.client.sharing;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Process-local monotonic pacing. The backend deduplicates launches and parallel clients by UUID. */
final class ClientActivityCadence {
	static final long HOUR = TimeUnit.HOURS.toNanos(1);
	private static final long[] RETRY = {TimeUnit.MINUTES.toNanos(1), TimeUnit.MINUTES.toNanos(5), TimeUnit.MINUTES.toNanos(15), HOUR};
	private final Map<String, Account> accounts = new HashMap<>();
	private String account = "", session = "";
	private long generation;
	private Ticket pending;

	synchronized Ticket poll(String identity, String token, long now) {
		if (identity.isBlank() || token.isBlank()) { pause(); return null; }
		if (!account.equals(identity) || !session.equals(token)) {
			generation++;
			pending = null;
			account = identity;
			session = token;
		}
		// Never evict cooldowns to allow reconnects to manufacture extra reports.
		if (!accounts.containsKey(identity) && accounts.size() >= 32) return null;
		Account state = accounts.computeIfAbsent(identity, key -> new Account());
		if (pending != null || token.equals(state.rejectedSession) || state.scheduled && now - state.next < 0) return null;
		state.next = now + HOUR;
		state.scheduled = true;
		pending = new Ticket(identity, generation);
		return pending;
	}

	synchronized void complete(Ticket ticket, int status, long now) {
		if (pending != ticket || ticket.generation != generation) return;
		pending = null;
		Account state = accounts.get(ticket.account);
		if (status == 204) { state.failures = 0; state.next = now + HOUR; }
		else if (status == 401 || status == 403) { state.rejectedSession = session; }
		else if (status == 404 || status >= 400 && status < 500) { state.next = now + HOUR; }
		else { state.next = now + RETRY[Math.min(state.failures++, RETRY.length - 1)]; state.failures = Math.min(state.failures, RETRY.length); }
	}

	synchronized void pause() {
		if (!account.isEmpty() || pending != null) generation++;
		account = "";
		session = "";
		pending = null;
	}

	record Ticket(String account, long generation) { }
	private static final class Account {
		long next;
		boolean scheduled;
		int failures;
		String rejectedSession = "";
	}
}
