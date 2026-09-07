package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService.Invitation;
import com.wwaypoints.client.sharing.WaypointSharingService.InvitationType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** Combines accepted members with the owner's live invitations for this party only. */
final class PartyPeopleRoster {
	private PartyPeopleRoster() { }

	record Person(String username, boolean pending, boolean wwaypointsUser, boolean connected,
		boolean paid, Invitation invitation) { }

	static List<Person> people(PartySyncService.Info party, List<String> hopliteMembers,
		List<Invitation> invitations, long now) {
		if (!party.present()) return List.of();
		var people = new LinkedHashMap<String, Person>();
		for (String username : party.members()) {
			Boolean paid = party.memberPaidStatus(username);
			Boolean connected = party.memberConnectedStatus(username);
			boolean wwaypointsUser = !party.localOnly() || connected != null || paid != null;
			people.put(username.toLowerCase(Locale.ROOT),
				new Person(username, false, wwaypointsUser, Boolean.TRUE.equals(connected),
					Boolean.TRUE.equals(paid), null));
		}
		if (hopliteMembers != null) for (String username : hopliteMembers) {
			if (username == null || username.isBlank() || username.equalsIgnoreCase(party.owner())) continue;
			String key = username.toLowerCase(Locale.ROOT);
			people.putIfAbsent(key, new Person(username, false, false, false, false, null));
		}
		if (party.owned()) {
			for (Invitation invitation : invitations) {
				if (invitation.type() != InvitationType.PARTY || invitation.incoming()
					|| !party.partyId().equals(invitation.id()) || invitation.expired(now)
					|| invitation.recipient().isBlank() || invitation.recipient().equalsIgnoreCase(party.owner())) continue;
				String key = invitation.recipient().toLowerCase(Locale.ROOT);
				Person current = people.get(key);
				if (current == null) {
					people.put(key, new Person(invitation.recipient(), true, true, true, false, invitation));
				}
			}
		}
		return List.copyOf(people.values());
	}
}
