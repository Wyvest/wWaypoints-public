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

	static String displayName(String username, List<String> hopliteMembers) {
		return PartySyncService.get().displayUsername(nativeName(username, hopliteMembers, PartySyncService.get()::displayUsername));
	}

	static String nativeName(String username, List<String> hopliteMembers, java.util.function.UnaryOperator<String> canonical) {
		if (hopliteMembers != null) for (String member : hopliteMembers) {
			if (member != null && canonical.apply(member).equalsIgnoreCase(canonical.apply(username))) return member;
		}
		return username;
	}

	record Person(String username, boolean pending, boolean wwaypointsUser, boolean connected,
		boolean paid, Invitation invitation) { }

	static List<Person> people(PartySyncService.Info party, List<String> hopliteMembers,
		List<Invitation> invitations, long now) {
		return people(party, hopliteMembers, invitations, now, PartySyncService.get()::displayUsername);
	}

	static List<Person> people(PartySyncService.Info party, List<String> hopliteMembers,
		List<Invitation> invitations, long now, java.util.function.UnaryOperator<String> canonical) {
		if (!party.present()) return List.of();
		var people = new LinkedHashMap<String, Person>();
		for (String username : party.members()) {
			Boolean paid = party.memberPaidStatus(username);
			Boolean connected = party.memberConnectedStatus(username);
			boolean wwaypointsUser = !party.localOnly() || connected != null || paid != null;
			people.put(canonical.apply(username).toLowerCase(Locale.ROOT),
				new Person(nativeName(username, hopliteMembers, canonical), false, wwaypointsUser, Boolean.TRUE.equals(connected),
					Boolean.TRUE.equals(paid), null));
		}
		if (hopliteMembers != null) for (String username : hopliteMembers) {
			if (username == null || username.isBlank() || canonical.apply(username).equalsIgnoreCase(canonical.apply(party.owner()))) continue;
			String key = canonical.apply(username).toLowerCase(Locale.ROOT);
			people.putIfAbsent(key, new Person(username, false, false, false, false, null));
		}
		if (party.owned()) {
			for (Invitation invitation : invitations) {
				if (invitation.type() != InvitationType.PARTY || invitation.incoming()
					|| !party.partyId().equals(invitation.id()) || invitation.expired(now)
					|| invitation.recipient().isBlank() || canonical.apply(invitation.recipient()).equalsIgnoreCase(canonical.apply(party.owner()))) continue;
				String key = canonical.apply(invitation.recipient()).toLowerCase(Locale.ROOT);
				Person current = people.get(key);
				if (current == null) {
					people.put(key, new Person(invitation.recipient(), true, true, true, false, invitation));
				}
			}
		}
		return List.copyOf(people.values());
	}
}
