package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.WaypointSharingService.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
	/** Whether a member may edit: a choice still being sent wins over the last known role. */
	static boolean canEdit(Map<String, Boolean> pending, Map<String, Boolean> permissions, String username) {
		Boolean sending = pending.get(username.toLowerCase(Locale.ROOT));
		return sending != null ? sending : permissions.entrySet().stream().filter(entry -> entry.getKey().equalsIgnoreCase(username))
			.map(Map.Entry::getValue).findFirst().orElse(true);
	}
	/** Whether any listed member's known role differs. */
	static boolean rolesChanged(List<String> members, Map<String, Boolean> shown, Map<String, Boolean> latest) {
		return members.stream().anyMatch(name -> canEdit(Map.of(), shown, name) != canEdit(Map.of(), latest, name));
	}
}
