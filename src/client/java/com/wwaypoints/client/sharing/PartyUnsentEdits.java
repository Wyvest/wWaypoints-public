package com.wwaypoints.client.sharing;

import com.wwaypoints.client.hoplite.HopliteNetwork;
import java.util.Map;

/**
 * Party edits a disconnect cut off before the backend confirmed them. They stay in memory only,
 * and return only once the backend has shown the same account the same Party with edit access.
 */
final class PartyUnsentEdits {
	private String account = "";
	private String partyId = "";
	private String serverKey = "";
	private Map<String, PartyDimensionSnapshots.View> views = Map.of();

	void clear() {
		account = partyId = serverKey = "";
		views = Map.of();
	}

	/** Replaces what an earlier disconnect left behind; {@code account} is the verified player. */
	void keep(String account, SharingApiClient.WaypointParty party, PartyDimensionSnapshots snapshots) {
		clear();
		if (account.isBlank() || party == null || party.partyId().isBlank()) return;
		this.account = account;
		partyId = party.partyId();
		serverKey = party.serverKey();
		views = snapshots.unsent(partyId);
	}

	/**
	 * Puts the edits back where a dimension switch would have left them, so the ordinary merge
	 * with the backend's folder applies, and returns those of {@code dimension}, or null. A different
	 * account, Party, network or Party context, or lost edit access, discards them instead.
	 */
	PartyDimensionSnapshots.View restore(String account, SharingApiClient.WaypointParty party, String dimension,
		PartyDimensionSnapshots snapshots) {
		if (views.isEmpty()) return null;
		boolean same = this.account.equals(account) && partyId.equals(party.partyId()) && party.canEdit()
			&& HopliteNetwork.sameNetwork(serverKey, party.serverKey());
		PartyDimensionSnapshots.View shown = null;
		if (same) for (var entry : views.entrySet()) {
			if (entry.getValue().contextEpoch() != party.contextEpoch()) continue;
			snapshots.put(entry.getKey(), entry.getValue());
			if (entry.getKey().equals(dimension)) shown = entry.getValue();
		}
		clear();
		return shown;
	}
}
