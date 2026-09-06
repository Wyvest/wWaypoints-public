package com.wwaypoints.client.screen;

import com.wwaypoints.client.hoplite.HoplitePartyIntegration;
import com.wwaypoints.client.sharing.WaypointSharingService;

import java.util.List;
import java.util.function.Consumer;

/** Hoplite's invite filters share a verified network roster, then narrow it locally. */
final class ShareRecipientDiscovery {
	private ShareRecipientDiscovery() { }

	static void load(WaypointSharingService sharing, boolean refresh,
		Consumer<WaypointSharingService.Result<List<WaypointSharingService.Player>>> callback) {
		if (HoplitePartyIntegration.active()) {
			if (refresh) sharing.reloadNetworkPlayers(callback);
			else sharing.loadNetworkPlayers(callback);
		} else {
			if (refresh) sharing.reloadPlayers(callback);
			else sharing.loadPlayers(callback);
		}
	}
}
