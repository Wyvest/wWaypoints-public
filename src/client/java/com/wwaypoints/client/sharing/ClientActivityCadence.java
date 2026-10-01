package com.wwaypoints.client.sharing;

import java.util.HashMap;
import java.util.Map;
/** One activity registration per verified account launch, without timed requests or retries. */
final class ClientActivityCadence {
	private final Map<String, Account> accounts = new HashMap<>();
	private String account = "", session = "";
	private long generation;
	private Ticket pending;

	synchronized Ticket begin(String identity, String token) {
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
		if (pending != null || state.registered || token.equals(state.attemptedSession)) return null;
		state.attemptedSession = token;
		pending = new Ticket(identity, generation);
		return pending;
	}

	synchronized void complete(Ticket ticket, int status) {
		if (pending != ticket || ticket.generation != generation) return;
		pending = null;
		Account state = accounts.get(ticket.account);
		state.registered = status == 204;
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
		String attemptedSession = "";
	}
}
