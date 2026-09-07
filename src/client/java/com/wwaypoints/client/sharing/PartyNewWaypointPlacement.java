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
			manager, config, waypoint, party.localFolderId(), party.canEdit(),
			SharingAuthService.get().snapshot().minecraftUsername()
		);
	}

	static boolean place(
		WaypointManager manager,
		ModConfig config,
		Waypoint waypoint,
		String partyFolderId,
		boolean canEdit,
		String username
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
		String groupId = manager.getGroupIdForWaypoint(waypoint.getId());
		Waypoint placementTarget = groupId != null ? manager.getById(groupId) : waypoint;
		if (placementTarget == null) {
			return false;
		}
		// Auto-placement must not pull an existing local group and all of its
		// members into Party merely because a new waypoint was created inside it.
		if (groupId != null && !isAlreadyWithinFolder(manager, placementTarget, partyFolderId)) {
			return false;
		}
		Waypoint personalFolder = PartyPersonalFolderService.findOrCreate(manager, config, folder, username);
		if (personalFolder == null) {
			return false;
		}
		if (isAlreadyWithinFolder(manager, placementTarget, personalFolder.getId())) {
			return true;
		}
		return manager.addMemberToFolder(personalFolder, placementTarget);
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
