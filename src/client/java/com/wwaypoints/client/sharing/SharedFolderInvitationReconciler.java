package com.wwaypoints.client.sharing;

import java.util.List;
import java.util.Map;

/** Keeps accepted shared-folder membership authoritative over independently refreshed invitations. */
final class SharedFolderInvitationReconciler {
	private SharedFolderInvitationReconciler() { }

	static List<WaypointSharingService.Invitation> withoutAcceptedMembers(
		List<WaypointSharingService.Invitation> candidates,
		Map<String, WaypointSharingService.FolderPeople> peopleByFolder
	) {
		if (candidates == null || candidates.isEmpty() || peopleByFolder == null || peopleByFolder.isEmpty()) {
			return candidates == null ? List.of() : List.copyOf(candidates);
		}
		return candidates.stream().filter(invitation -> {
			if (invitation.type() != WaypointSharingService.InvitationType.SHARED_FOLDER || invitation.incoming()) return true;
			WaypointSharingService.FolderPeople people = peopleByFolder.get(invitation.id());
			return people == null || people.members().stream()
				.noneMatch(member -> member.equalsIgnoreCase(invitation.recipient()));
		}).toList();
	}
}
