package com.wwaypoints.client.hoplite;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Reopens a vanished pending invitation only after a newer authoritative membership read. */
final class HopliteOutgoingInvitations {
	private Map<String, Set<String>> snapshots = Map.of();
	private final Map<String, Long> awaitingMembership = new HashMap<>();
	private String partyId = "";

	void selectParty(String nextPartyId) {
		if (partyId.equals(nextPartyId)) return;
		partyId = nextPartyId;
		awaitingMembership.clear();
	}

	boolean snapshot(Map<String, Set<String>> outgoing, Set<String> acceptedMembers, long lastStartedRead) {
		Set<String> previous = snapshots.getOrDefault(partyId, Set.of());
		Set<String> current = outgoing.getOrDefault(partyId, Set.of());
		boolean needsRead = false;
		for (String username : previous) {
			if (current.contains(username) || acceptedMembers.contains(username)) continue;
			awaitingMembership.put(username, lastStartedRead);
			needsRead = true;
		}
		awaitingMembership.keySet().removeAll(current);
		awaitingMembership.keySet().removeAll(acceptedMembers);
		Map<String, Set<String>> immutable = new HashMap<>();
		outgoing.forEach((id, recipients) -> immutable.put(id, Set.copyOf(recipients)));
		snapshots = Map.copyOf(immutable);
		return needsRead;
	}

	Set<String> membershipObserved(String observedPartyId, Set<String> acceptedMembers, long readRequest) {
		if (!partyId.equals(observedPartyId)) return Set.of();
		Set<String> missing = new HashSet<>();
		awaitingMembership.entrySet().removeIf(entry -> {
			if (readRequest <= entry.getValue()) return false;
			if (!acceptedMembers.contains(entry.getKey())) missing.add(entry.getKey());
			return true;
		});
		return Set.copyOf(missing);
	}

	Set<String> pendingRecipients() {
		Set<String> result = new HashSet<>(snapshots.getOrDefault(partyId, Set.of()));
		result.addAll(awaitingMembership.keySet());
		return Set.copyOf(result);
	}

	void clear() { partyId = ""; snapshots = Map.of(); awaitingMembership.clear(); }
}
