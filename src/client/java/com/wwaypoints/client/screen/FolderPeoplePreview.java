package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import com.wwaypoints.client.sharing.WaypointSharingService.Invitation;
import com.wwaypoints.client.sharing.SharedFolderModeService;
import java.util.ArrayList;
import java.util.List;

/** Read-only folder preview uses existing sync snapshots, never another poll. */
final class FolderPeoplePreview {
	private FolderPeoplePreview() { }
	record Row(String username, String role, boolean owner, boolean pending, Invitation invitation,
		boolean wwaypointsUser, Boolean connected, boolean paid, long offlineUntilMs) { }
	static List<Row> rows(Waypoint folder) {
		var sharing = WaypointSharingService.get();
		var rows = new ArrayList<Row>();
		if (SharedFolderModeService.mode(folder) == SharedFolderModeService.Mode.PARTY) {
			var party = PartySyncService.get().snapshot();
			if (!party.present()) return List.of();
			long now = System.currentTimeMillis();
			long ownerOfflineUntil = PartyMemberPresence.visibleOfflineUntil(party.owner(), party.ownerConnected());
			rows.add(new Row(party.owner(), "Leader", true, false, null, party.ownerWwaypointsUser(),
				party.ownerConnected(), party.ownerPaid(), ownerOfflineUntil));
			for (var person : PartyPeopleRoster.people(party,
				com.wwaypoints.client.hoplite.HoplitePartyIntegration.partyMembers(),
				sharing.invitations(), now).stream()
				.filter(person -> !com.wwaypoints.client.hoplite.HoplitePartyIntegration.partyMemberDeparted(person.username())).toList())
				rows.add(new Row(person.username(), person.pending() ? "Invited" : "Member", false,
					person.pending(), person.invitation(), person.wwaypointsUser(), person.connected(), person.paid(),
					PartyMemberPresence.visibleOfflineUntil(person.username(), person.connected())));
		} else {
			var info = sharing.sharedFolderFor(folder);
			var people = sharing.folderPeopleSnapshot(info);
			if (people == null) return List.of();
			rows.add(new Row(people.owner(), "Owner", true, false, null, false, null, true, 0L));
			for (var person : SharedFolderPeopleRoster.people(info, people.owner(), people.members(), sharing.invitations(), System.currentTimeMillis()))
				rows.add(new Row(person.username(), person.pending() ? "Invited" : people.memberPermissions().entrySet().stream().filter(entry -> entry.getKey().equalsIgnoreCase(person.username())).map(java.util.Map.Entry::getValue).findFirst().orElse(true) ? "Editor" : "Viewer", false, person.pending(), person.invitation(), false, null, true, 0L));
		}
		return List.copyOf(rows);
	}
}
