package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.WaypointSharingService.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** Accepted members take precedence over outstanding invitations for the same folder. */
final class SharedFolderPeopleRoster {
	private SharedFolderPeopleRoster() { }
	record Person(String username, Invitation invitation) {
		boolean pending() { return invitation != null; }
	}
	static List<Person> people(SharedFolderInfo folder, String owner, List<String> members,
		List<Invitation> invitations, long now) {
		if (folder == null) return List.of();
		var rows = new LinkedHashMap<String, Person>();
		for (String member : members) rows.put(member.toLowerCase(Locale.ROOT), new Person(member, null));
		if (folder.owned()) for (Invitation invite : invitations) {
			if (invite.type() != InvitationType.SHARED_FOLDER || invite.incoming() || invite.expired(now)
				|| !folder.remoteId().equals(invite.id()) || invite.recipient().isBlank()
				|| invite.recipient().equalsIgnoreCase(owner)) continue;
			rows.putIfAbsent(invite.recipient().toLowerCase(Locale.ROOT), new Person(invite.recipient(), invite));
		}
		return List.copyOf(rows.values());
	}
}
