package com.wwaypoints.client.hoplite;

import com.wwaypoints.client.sharing.PartySyncService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Bounded completion of native-party changes, with no timer-created reconciliation demand. */
final class HopliteBackendActions {
	static final int MAX_ATTEMPTS = 3;
	private final Map<String, Attempt> attempts = new HashMap<>();
	private Object context;
	private long availabilityRevision;
	private long requestSequence;

	void select(Object nextContext, long nextAvailabilityRevision) {
		if (!Objects.equals(context, nextContext)) {
			context = nextContext;
			attempts.clear();
		} else if (availabilityRevision != nextAvailabilityRevision) {
			// A peer becoming available can unblock failed work. Successful invites
			// stay settled so unrelated presence changes cannot keep resending them.
			attempts.entrySet().removeIf(entry -> !entry.getValue().successful && !entry.getValue().pending);
			attempts.values().stream().filter(attempt -> attempt.pending).forEach(attempt -> attempt.availabilityChanged = true);
		}
		availabilityRevision = nextAvailabilityRevision;
	}

	boolean begin(String key, long now) {
		Attempt attempt = attempts.computeIfAbsent(key, ignored -> new Attempt());
		if (!ready(attempt, now)) return false;
		attempt.count++;
		attempt.pending = true;
		attempt.ticket = ++requestSequence;
		return true;
	}

	long ticket(String key) {
		Attempt attempt = attempts.get(key);
		return attempt == null ? 0L : attempt.ticket;
	}

	boolean finished(String key, long ticket, boolean successful, boolean retryable, long now, long retryDelay) {
		Attempt attempt = attempts.get(key);
		if (attempt == null || !attempt.pending || ticket == 0L || attempt.ticket != ticket) return false;
		attempt.pending = false;
		attempt.successful = successful;
		attempt.settled = successful || !retryable;
		if (!successful && attempt.availabilityChanged) {
			attempt.count = 0;
			attempt.settled = false;
		}
		attempt.availabilityChanged = false;
		attempt.retryAt = now + Math.max(0L, retryDelay);
		return true;
	}

	void settled(String key) {
		Attempt attempt = attempts.computeIfAbsent(key, ignored -> new Attempt());
		attempt.pending = false;
		attempt.settled = true;
		attempt.successful = true;
		attempt.ticket = ++requestSequence;
	}

	int count(String key) {
		Attempt attempt = attempts.get(key);
		return attempt == null ? 0 : attempt.count;
	}

	Set<String> unavailableInvitees(long now) {
		return attempts.entrySet().stream().filter(entry -> entry.getKey().startsWith("invite:"))
			.filter(entry -> !ready(entry.getValue(), now))
			.map(entry -> entry.getKey().substring("invite:".length())).collect(java.util.stream.Collectors.toSet());
	}

	void forgetInvite(String username) { attempts.remove(inviteKey(username)); }
	static String inviteKey(String username) { return "invite:" + username.toLowerCase(java.util.Locale.ROOT); }
	void clear() { attempts.clear(); context = null; }

	private static boolean ready(Attempt attempt, long now) {
		return !attempt.pending && !attempt.settled && attempt.count < MAX_ATTEMPTS && now >= attempt.retryAt;
	}

	static Object context(PartySyncService.Info party, String leader, Set<String> nativeMembers,
		String token, boolean paid) {
		return new Context(party.partyId(), party.owner(), List.copyOf(party.members()), party.status(), party.localOnly(),
			party.canCoordinate(), Map.copyOf(party.memberPaid()), Map.copyOf(party.memberConnected()),
			leader, Set.copyOf(nativeMembers), token, paid);
	}

	// Excludes grace/countdowns, waypoint revisions, and UI messages: none of
	// those constitutes a new membership operation or authorizes retrying one.
	private record Context(String partyId, String owner, List<String> members, String status, boolean localOnly,
		boolean canCoordinate, Map<String, Boolean> paidMembers, Map<String, Boolean> connectedMembers,
		String leader, Set<String> nativeMembers, String token, boolean paid) { }

	private static final class Attempt {
		int count;
		long retryAt, ticket;
		boolean pending, settled, successful, availabilityChanged;
	}
}
