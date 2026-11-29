package com.wwaypoints.client.sharing;

import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * When the account socket may run, and what joining, reporting and leaving a place do
 * to it and to the departures still to be heard. Free of game state.
 */
final class SharingWorldPresence {
	private final SharingAccountStream stream;
	private final SharingPresenceWithdrawal withdrawal;
	private final SharingPresenceCache.Request rest;
	private final Supplier<String> token, account;
	private final BooleanSupplier gate, policy;

	SharingWorldPresence(SharingAccountStream stream, SharingPresenceWithdrawal withdrawal, SharingPresenceCache.Request rest,
		Supplier<String> token, Supplier<String> account, BooleanSupplier gate, BooleanSupplier policy) {
		this.stream = stream;
		this.withdrawal = withdrawal;
		this.rest = rest;
		this.token = token;
		this.account = account;
		this.gate = gate;
		this.policy = policy;
	}

	CompletableFuture<Boolean> report(String reportToken, SharingWorldContext context) {
		return withdrawal.report(reportToken, context, () -> {
			CompletableFuture<Boolean> viaSocket = stream.presence(reportToken, context);
			return viaSocket != null ? viaSocket : rest.send(reportToken, context);
		});
	}

	/** {@code departed} when a place was still held: a join that no disconnect came before. */
	void joined(boolean departed) {
		if (departed) stream.leaveWorld(); else stream.worldChanged();
	}

	/** A real world or server exit; a context that is merely invalid never comes here. */
	void left(SharingWorldContext place) {
		String current = token.get();
		if (!current.isBlank() && place != null && place.valid()) withdrawal.leave(current, account.get(), place);
		stream.leaveWorld();
	}

	/** Whether sharing may run this tick in a world. {@code leave} runs once when a server forbids the mod. */
	boolean admitWorld(Runnable leave) { return allowed(leave) && opened(); }

	/** The same for the tick that runs everywhere, which also drives unheard departures. */
	boolean admitAnywhere(Runnable leave) {
		if (!opened()) return false;
		withdrawal.tick(token.get(), account.get());
		return allowed(leave);
	}

	private boolean opened() {
		if (gate.getAsBoolean()) return true;
		// Keeps backoff and pace; only an account change resets them.
		stream.suspend();
		return false;
	}

	private boolean allowed(Runnable leave) {
		if (policy.getAsBoolean()) {
			stream.unblock();
			return true;
		}
		if (stream.block()) leave.run();
		return false;
	}
}
