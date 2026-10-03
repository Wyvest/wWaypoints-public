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
		long revision = sharing.discoveryRevision();
		Consumer<WaypointSharingService.Result<List<WaypointSharingService.Player>>> current =
			result -> callback.accept(currentResult(result, revision, sharing.discoveryRevision()));
		if (scope.network(HoplitePartyIntegration.active())) {
			if (refresh) sharing.reloadNetworkPlayers(current);
			else sharing.loadNetworkPlayers(current);
		} else {
			if (refresh) sharing.reloadPlayers(current);
			else sharing.loadPlayers(current);
		}
	}

	static <T> WaypointSharingService.Result<T> currentResult(WaypointSharingService.Result<T> result,
		long requestedRevision, long currentRevision) {
		// Presence/TAB changes supersede even successful reads. The existing revision
		// schedule requests the current list; an obsolete completion is not an outage.
		return requestedRevision == currentRevision ? result
			: WaypointSharingService.Result.failure("", "discovery_superseded");
	}

	static boolean superseded(WaypointSharingService.Result<?> result) {
		return "discovery_superseded".equals(result.errorCode());
	}
}
