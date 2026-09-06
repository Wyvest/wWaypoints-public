package com.wwaypoints.client.hoplite;

import com.wwaypoints.WaypointsMod;
import com.wwaypoints.client.sharing.WaypointSharingService;

import java.util.List;
import java.util.Set;

/** Launch-only diagnostics for the Hoplite-to-Party-Folder membership handoff. */
final class HoplitePartyDiagnostics {
	private static final boolean ENABLED = Boolean.getBoolean("wwaypoints.partyTiming");
	private static String lastSnapshot = "";
	private static String lastDecision = "";

	private HoplitePartyDiagnostics() { }

	static void roster(String source, HoplitePartyState state, Set<String> localAliases) {
		if (!ENABLED) return;
		WaypointsMod.LOGGER.info("[Hoplite party] {} roster: leader={}, acceptedInviter={}, members={}, local={}",
			source, state.leader(), state.acceptedInviter(), state.members(), localAliases);
	}

	static void invitations(List<WaypointSharingService.Invitation> invitations) {
		if (!ENABLED) return;
		String snapshot = invitations.stream()
			.map(invite -> invite.type() + ":" + invite.direction() + ":" + invite.sender())
			.sorted().toList().toString();
		if (snapshot.equals(lastSnapshot)) return;
		lastSnapshot = snapshot;
		WaypointsMod.LOGGER.info("[Hoplite party] managed invitation snapshot: {}", snapshot);
	}

	static void decision(String message) {
		if (!ENABLED || message.equals(lastDecision)) return;
		lastDecision = message;
		WaypointsMod.LOGGER.info("[Hoplite party] {}", message);
	}

	static void reset() {
		lastSnapshot = "";
		lastDecision = "";
	}
}
