package com.wwaypoints.client.screen;

import com.wwaypoints.client.hoplite.HoplitePartyIntegration;
import com.wwaypoints.client.sharing.WaypointSharingService;

import java.util.List;
import java.util.function.Consumer;

/** Discovery scope follows the operation's delivery boundary, not just the current server. */
final class ShareRecipientDiscovery {
	private ShareRecipientDiscovery() { }
	enum Scope {
		WORLD, PARTY;
		boolean network(boolean onHoplite) { return this == PARTY && onHoplite; }
	}

	static void load(WaypointSharingService sharing, Scope scope, boolean refresh,
		Consumer<WaypointSharingService.Result<List<WaypointSharingService.Player>>> callback) {
		if (scope.network(HoplitePartyIntegration.active())) {
			if (refresh) sharing.reloadNetworkPlayers(callback);
			else sharing.loadNetworkPlayers(callback);
		} else {
			if (refresh) sharing.reloadPlayers(callback);
			else sharing.loadPlayers(callback);
		}
	}
}
