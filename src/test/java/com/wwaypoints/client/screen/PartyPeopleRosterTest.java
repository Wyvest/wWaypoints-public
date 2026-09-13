package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PartyPeopleRosterTest {
	@Test void remoteNicknameMergesAcceptedAndPendingRowsButKeepsNativeCommandTarget() {
		java.util.function.UnaryOperator<String> canonical = name -> name.equalsIgnoreCase("ServerNick") ? "Guest" : name;
		var party = party(true, List.of("Guest"));
		var rows = PartyPeopleRoster.people(party, List.of("Owner", "ServerNick"),
			List.of(invite("party", "ServerNick", 200), invite("party", "Guest", 200)), 100, canonical);
		assertEquals(1, rows.size());
		assertEquals("ServerNick", rows.get(0).username());
		assertFalse(rows.get(0).pending());
		assertTrue(rows.get(0).wwaypointsUser());
		assertEquals("ServerNick", PartyPeopleRoster.nativeName("Guest", List.of("Owner", "ServerNick"), canonical));
	}

	@Test void remoteLeaderNicknameDoesNotBecomeAnExtraMemberOrInvitation() {
		java.util.function.UnaryOperator<String> canonical = name -> name.equalsIgnoreCase("LeaderNick") ? "Owner" : name;
		var rows = PartyPeopleRoster.people(party(true, List.of("Guest")), List.of("LeaderNick", "Guest"),
			List.of(invite("party", "LeaderNick", 200)), 100, canonical);
		assertEquals(List.of("Guest"), rows.stream().map(PartyPeopleRoster.Person::username).toList());
	}

	@Test void localNicknameDoesNotDuplicateOwnerOrMember() {
		java.util.function.UnaryOperator<String> canonical = name ->
			com.wwaypoints.client.util.LocalPlayerIdentity.canonicalSelf(name, "Account", java.util.Set.of("Account", "ServerNick"));
		var owned = new PartySyncService.Info("party", "Account", true, List.of("Guest"), "active", 0,
			"folder", true, false, true, java.util.Map.of(), java.util.Map.of());
		assertEquals("ServerNick", PartyPeopleRoster.nativeName("Account", List.of("ServerNick", "Guest"), canonical));
		assertEquals(List.of("Guest"), PartyPeopleRoster.people(owned, List.of("ServerNick", "Guest"), List.of(), 100, canonical)
			.stream().map(PartyPeopleRoster.Person::username).toList());
		var member = new PartySyncService.Info("party", "Host", false, List.of("Account"), "active", 0,
			"folder", true, false, true, java.util.Map.of(), java.util.Map.of("Account", true));
		var rows = PartyPeopleRoster.people(member, List.of("Host", "ServerNick"), List.of(), 100, canonical);
		assertEquals(List.of("ServerNick"), rows.stream().map(PartyPeopleRoster.Person::username).toList());
		assertTrue(rows.get(0).connected());
	}
	@Test
	void pendingPlayersAppearWithMembersAndUseRosterPagination() {
		var people = PartyPeopleRoster.people(party(true, List.of("Joined")), List.of(), List.of(invite("party", "Waiting", 200)), 100, java.util.function.UnaryOperator.identity());
		assertEquals(List.of("Joined", "Waiting"), people.stream().map(PartyPeopleRoster.Person::username).toList());
		assertNull(people.get(0).invitation());
		assertNotNull(people.get(1).invitation());
		var layout = PartyPeopleLayout.create(440, 282, people.size(), true, 1);
		assertEquals(1, layout.from());
		assertEquals(2, layout.to());
	}

	@Test
	void acceptedMembersReplacePendingRowsWithoutDuplicates() {
		var invitations = List.of(invite("party", "joined", 200), invite("party", "Waiting", 200), invite("party", "WAITING", 200));
		assertEquals(List.of("Joined", "Waiting"), PartyPeopleRoster.people(party(true, List.of("Joined")), List.of(), invitations, 100, java.util.function.UnaryOperator.identity())
			.stream().map(PartyPeopleRoster.Person::username).toList());
	}

	@Test
	void onlyLiveOutgoingInvitationsForOwnedPartyAreVisible() {
		var incoming = new Invitation("party", InvitationType.PARTY, InvitationDirection.INCOMING,
			"Other", "Incoming", "", "", "", 200, null);
		var normal = new Invitation("party", InvitationType.SHARED_FOLDER, InvitationDirection.OUTGOING,
			"Owner", "Normal", "", "", "", 200, null);
		var invitations = List.of(invite("other-party", "Wrong", 200), invite("party", "Expired", 100), incoming, normal);
		assertTrue(PartyPeopleRoster.people(party(true, List.of()), List.of(), invitations, 100, java.util.function.UnaryOperator.identity()).isEmpty());
		assertTrue(PartyPeopleRoster.people(party(false, List.of()), List.of(), List.of(invite("party", "Waiting", 200)), 100, java.util.function.UnaryOperator.identity()).isEmpty());
		assertTrue(PartyPeopleRoster.people(party(true, List.of()), List.of(), List.of(), 100, java.util.function.UnaryOperator.identity()).isEmpty());
	}

	@Test
	void mergesEveryHopliteMemberAndMarksBackendConnections() {
		var party = new PartySyncService.Info("party", "Owner", true, List.of("Connected"), "active", 0,
			"folder", true, true, true, java.util.Map.of("Connected", true),
			java.util.Map.of("Connected", true));
		var people = PartyPeopleRoster.people(party, List.of("Owner", "Connected", "VanillaPlayer"),
			List.of(invite("party", "VanillaPlayer", 200)), 100, java.util.function.UnaryOperator.identity());
		assertEquals(List.of("Connected", "VanillaPlayer"), people.stream().map(PartyPeopleRoster.Person::username).toList());
		assertTrue(people.get(0).connected());
		assertTrue(people.get(0).wwaypointsUser());
		assertTrue(people.get(0).paid());
		assertFalse(people.get(1).connected());
		assertFalse(people.get(1).wwaypointsUser());
		assertFalse(people.get(1).pending());
	}

	@Test
	void backendPresenceIsSeparateFromPartyMembership() {
		var party = new PartySyncService.Info("party", "Owner", true, List.of("OfflineMember"), "active", 0,
			"folder", true, true, true, java.util.Map.of("OfflineMember", false),
			java.util.Map.of("OfflineMember", false));
		var member = PartyPeopleRoster.people(party, List.of("Owner", "OfflineMember"), List.of(), 100, java.util.function.UnaryOperator.identity()).get(0);
		assertTrue(member.wwaypointsUser());
		assertFalse(member.connected());
		assertFalse(member.paid());
	}

	@Test
	void localShellMarksOnlyTheAuthenticatedClientAsAServiceUser() {
		var party = new PartySyncService.Info("local", "VanillaLeader", false,
			List.of("PaidMember", "VanillaMember"), "access_paused", 0, "folder",
			false, false, false, false, java.util.Map.of("PaidMember", true),
			java.util.Map.of("PaidMember", true), false, true);

		var people = PartyPeopleRoster.people(party,
			List.of("VanillaLeader", "PaidMember", "VanillaMember"), List.of(), 100, java.util.function.UnaryOperator.identity());
		assertTrue(people.get(0).wwaypointsUser());
		assertTrue(people.get(0).connected());
		assertFalse(people.get(1).wwaypointsUser());
		assertFalse(people.get(1).connected());
	}

	@Test
	void confirmedRosterRestoresDisplayCasingWithoutLosingBackendMemberStatus() {
		var party = new PartySyncService.Info("party", "Owner", true, List.of("memberone"), "active", 0,
			"folder", true, true, true, java.util.Map.of("memberone", true),
			java.util.Map.of("memberone", true));
		var people = PartyPeopleRoster.people(party, List.of("Owner", "MemberOne"), List.of(), 100, java.util.function.UnaryOperator.identity());
		assertEquals(1, people.size());
		assertEquals("MemberOne", people.get(0).username());
		assertTrue(people.get(0).connected());
		assertTrue(people.get(0).paid());
		assertEquals("MemberOne", PartyPeopleRoster.nativeName("memberone", List.of("MemberOne"), java.util.function.UnaryOperator.identity()));
		assertEquals("UnknownPlayer", PartyPeopleRoster.nativeName("UnknownPlayer", List.of("MemberOne"), java.util.function.UnaryOperator.identity()));
	}

	private static PartySyncService.Info party(boolean owned, List<String> members) {
		return new PartySyncService.Info("party", "Owner", owned, members, "active", 0, "folder",
			true, true, true, java.util.Map.of(), java.util.Map.of());
	}

	private static Invitation invite(String id, String recipient, long expires) {
		return new Invitation(id, InvitationType.PARTY, InvitationDirection.OUTGOING, "Owner", recipient,
			"", "", "overworld", expires, null);
	}
}
