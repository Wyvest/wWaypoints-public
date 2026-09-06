package com.wwaypoints.client.sharing;

import java.util.HashMap;
import java.util.Map;

/** Applies immediate client-side roster updates after acknowledged owner actions. */
final class SharedFolderPeopleUpdates {
	private SharedFolderPeopleUpdates() { }

	static WaypointSharingService.FolderPeople withoutMember(
		WaypointSharingService.FolderPeople current,
		String username
	) {
		Map<String, Boolean> permissions = new HashMap<>(current.memberPermissions());
		permissions.keySet().removeIf(member -> member.equalsIgnoreCase(username));
		return new WaypointSharingService.FolderPeople(current.owner(), current.members().stream()
			.filter(member -> !member.equalsIgnoreCase(username)).toList(), current.owned(), current.canEdit(),
			Map.copyOf(permissions));
	}

	static WaypointSharingService.FolderPeople withPermission(
		WaypointSharingService.FolderPeople current,
		String username,
		boolean canEdit
	) {
		Map<String, Boolean> permissions = new HashMap<>(current.memberPermissions());
		permissions.keySet().removeIf(member -> member.equalsIgnoreCase(username));
		permissions.put(username, canEdit);
		return new WaypointSharingService.FolderPeople(current.owner(), current.members(), current.owned(),
			current.canEdit(), Map.copyOf(permissions));
	}
}
