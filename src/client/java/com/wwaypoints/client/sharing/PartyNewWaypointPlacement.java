package com.wwaypoints.client.sharing;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;

/** Places ordinary user-created waypoints in the current editable Party Folder. */
public final class PartyNewWaypointPlacement {
	private PartyNewWaypointPlacement() {
	}

	public static boolean placeCurrent(WaypointManager manager, ModConfig config, Waypoint waypoint) {
		PartySyncService service = PartySyncService.get();
		PartySyncService.Info party = service.snapshot();
		return service.onCurrentNetwork() && party.active() && place(
			manager, config, waypoint, party.localFolderId(), party.canEdit()
		);
	}

	static boolean place(
		WaypointManager manager,
		ModConfig config,
		Waypoint waypoint,
		String partyFolderId,
		boolean canEdit
	) {
		if (manager == null || config == null || waypoint == null || !canEdit
			|| !config.hopliteEnabled || !config.hoplitePartyManagement || !config.hopliteNewWaypointsToParty
			|| !isOrdinaryUserWaypoint(waypoint) || partyFolderId == null || partyFolderId.isBlank()) {
			return false;
		}
		Waypoint folder = manager.getById(partyFolderId);
		if (folder == null || folder.getType() != Waypoint.Type.FOLDER) {
			return false;
		}
		if (isAlreadyWithinFolder(manager, waypoint, partyFolderId)) {
			return true;
		}
		return manager.addMemberToFolder(folder, waypoint);
	}

	private static boolean isOrdinaryUserWaypoint(Waypoint waypoint) {
		return (waypoint.getType() == Waypoint.Type.NORMAL || waypoint.getType() == Waypoint.Type.CLUMP)
			&& !waypoint.isDeathWaypoint() && !waypoint.isAutoSupplyDrop()
			&& !waypoint.isAutoPickWaypoint() && !WaypointsClient.isAutoPickWaypoint(waypoint);
	}

	private static boolean isAlreadyWithinFolder(WaypointManager manager, Waypoint waypoint, String folderId) {
		return manager.getFolderPathForWaypoint(waypoint.getId()).contains(folderId);
	}
}
