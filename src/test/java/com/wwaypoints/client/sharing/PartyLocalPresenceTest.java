package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class PartyLocalPresenceTest {
	@Test void leavingThePartyStopsTheWatchOnce() {
		var sent = new java.util.ArrayList<String>();
		var presence = new PartyLocalPresence((token, names) -> sent.add(token + names));
		presence.partyLeft();
		assertEquals(List.of(), sent, "nobody was watched yet");
		presence.watch("t", List.of("bob"));
		presence.partyLeft();
		presence.partyLeft();
		assertEquals(List.of("t[bob]", "t[]"), sent);
	}

	@Test void aWorldChangeKeepsTheWatchAndSaysTheNamesAgain() {
		var sent = new java.util.ArrayList<String>();
		var presence = new PartyLocalPresence((token, names) -> sent.add(token + names));
		presence.watch("t", List.of("bob"));
		presence.watch("t", List.of("bob"));
		assertEquals(List.of("t[bob]"), sent);
		presence.reset();
		assertEquals(List.of("t[bob]"), sent, "a reset is not a departure");
		presence.watch("t", List.of("bob"));
		assertEquals(List.of("t[bob]", "t[bob]"), sent);
	}

	@Test void transferGuardMatchesResolvedAccountAgainstNativeNickname() {
		var presence = new PartyLocalPresence();
		long generation = presence.select("cloud/party");
		presence.accept(generation, aliases(new SharingApiClient.Player("wSmoothie", "uuid", true, false,
			List.of("MemberTwo"))), java.util.Set.of("memberone", "wsmoothie"), java.util.Set.of("membertwo"));
		assertTrue(presence.containsMember(List.of("MemberOne", "MemberTwo"), "wSmoothie"));
		assertTrue(presence.containsMember(List.of("MemberOne", "MemberTwo"), "MEMBERONE"));
		assertFalse(presence.containsMember(List.of("MemberOne"), "wSmoothie"));
		assertFalse(presence.containsMember(List.of("MemberOne", "MemberTwo"), "Stranger"));
		presence.select("other-network");
		assertFalse(presence.containsMember(List.of("MemberOne", "MemberTwo"), "wSmoothie"));
	}

	@Test void offlineCanonicalMembersReserveTheirNamesAgainstNicknameClaims() {
		var presence = new PartyLocalPresence();
		long generation = presence.select("cloud/party");
		presence.accept(generation, aliases(new SharingApiClient.Player("Other", "uuid", true, false,
			List.of("Accepted", "ServerNick"))), java.util.Set.of("accepted"), java.util.Set.of("accepted", "servernick"));
		assertEquals("Accepted", presence.displayUsername("Accepted"));
		assertEquals("Other", presence.displayUsername("ServerNick"));
	}

	@Test void nicknamePresenceUsesCanonicalEvidenceWithoutChangingOwnershipOrPermissions() {
		var presence = new PartyLocalPresence();
		long generation = presence.select("network");
		var response = aliases(new SharingApiClient.Player("Account", "uuid", true, false, List.of("ServerNick")));
		presence.accept(generation, response, java.util.Set.of("guest"), java.util.Set.of("servernick"));
		var shell = PartySyncService.Info.localShell("ServerNick", false, List.of("ServerNick", "Guest"), "folder", "Guest", false);
		var result = presence.apply(shell, 2_000L);
		assertTrue(result.ownerConnected());
		assertTrue(result.ownerPaid());
		assertEquals("ServerNick", result.owner());
		assertEquals(shell.members(), result.members());
		assertFalse(result.canEdit());
		assertFalse(result.canCoordinate());
		assertEquals(1_000L, presence.observations().get("servernick"));
		assertEquals("Account", presence.displayUsername("ServerNick"));
		presence.accept(generation, new SharingApiClient.PlayerPresence(List.of(), Map.of()));
		assertEquals("Account", presence.displayUsername("ServerNick"));
		assertFalse(presence.apply(shell, 2_000L).ownerConnected());
		presence.select("other-network");
		assertEquals("ServerNick", presence.displayUsername("ServerNick"));
	}

	@Test void realNameDisplayDropsAnEarlierAliasWhenItBecomesAmbiguous() {
		var presence = new PartyLocalPresence();
		long generation = presence.select("network");
		var first = new SharingApiClient.Player("First", "uuid1", false, false, List.of("SharedNick"));
		var second = new SharingApiClient.Player("Second", "uuid2", false, false, List.of("SharedNick"));
		presence.accept(generation, aliases(first), java.util.Set.of(), java.util.Set.of("sharednick"));
		assertEquals("First", presence.displayUsername("SharedNick"));
		presence.accept(generation, aliases(first, second), java.util.Set.of(), java.util.Set.of("sharednick"));
		assertEquals("SharedNick", presence.displayUsername("SharedNick"));
		presence.accept(generation, aliases(first), java.util.Set.of(), java.util.Set.of("sharednick"));
		presence.accept(generation, aliases(new SharingApiClient.Player("First", "uuid1", false, false)),
			java.util.Set.of(), java.util.Set.of("sharednick"));
		assertEquals("SharedNick", presence.displayUsername("SharedNick"));
	}

	@Test void ambiguousUnrequestedAndLocalAliasClaimsAreIgnored() {
		var presence = new PartyLocalPresence();
		long generation = presence.select("network");
		presence.accept(generation, aliases(
			new SharingApiClient.Player("First", "uuid1", true, false, List.of("SharedNick", "LocalNick", "Unrequested", "Second")),
			new SharingApiClient.Player("Second", "uuid2", false, false, List.of("SharedNick"))),
			java.util.Set.of("localnick"), java.util.Set.of("sharednick", "localnick", "second"));
		assertEquals(java.util.Set.of("first", "second"), presence.observations().keySet());
	}

	@Test void parsesOptionalNicknameMetadataWithoutReplacingCanonicalIdentity() {
		var json = com.google.gson.JsonParser.parseString("""
			{"players":[{"username":"Account","uuid":"uuid","aliases":["Nick",null,{},"bad name"]},{"username":"Other"}]}
			""").getAsJsonObject();
		var players = SharingApiClient.parsePlayers(json);
		assertEquals("Account", players.get(0).username());
		assertEquals(List.of("Nick"), players.get(0).aliases());
		assertTrue(players.get(1).aliases().isEmpty());
	}

	private static SharingApiClient.PlayerPresence aliases(SharingApiClient.Player... players) {
		var times = new java.util.HashMap<String, Long>();
		for (var player : players) times.put(player.username(), 1_000L);
		return new SharingApiClient.PlayerPresence(List.of(players), times);
	}
	@Test void freeMemberSeesAuthenticatedLeaderWithoutCloudPartyOrEditPermission() {
		var presence = new PartyLocalPresence();
		long generation = presence.select("network/party");
		presence.accept(generation, response("Host", false, 1_000L));
		var shell = PartySyncService.Info.localShell("Host", false, List.of("Host", "Guest"), "folder", "Guest", false);
		var result = presence.apply(shell, 2_000L);
		assertTrue(result.ownerConnected());
		assertTrue(result.ownerWwaypointsUser());
		assertFalse(result.ownerPaid());
		assertTrue(result.localOnly());
		assertFalse(result.canEdit());
		assertFalse(result.canCoordinate());
		assertEquals(shell.members(), result.members());
		assertEquals(Boolean.TRUE, result.memberConnectedStatus("Guest"));
	}

	@Test void leaderSeesMemberPresenceAndEntitlementAcrossLobbies() {
		var presence = new PartyLocalPresence();
		long generation = presence.select("network/other-lobby");
		presence.accept(generation, response("gUeSt", true, 1_000L));
		var shell = PartySyncService.Info.localShell("Host", true, List.of("Host", "Guest", "Vanilla"), "folder", "Host", false);
		var result = presence.apply(shell, 2_000L);
		assertTrue(result.ownerConnected());
		assertEquals(Boolean.TRUE, result.memberConnectedStatus("Guest"));
		assertEquals(Boolean.TRUE, result.memberPaidStatus("Guest"));
		assertNull(result.memberConnectedStatus("Vanilla"));
		assertFalse(result.canEdit());
	}

	@Test void positivePresenceRemainsUntilTheBackendReportsAbsence() {
		var presence = new PartyLocalPresence();
		long generation = presence.select("network/party");
		var shell = PartySyncService.Info.localShell("Host", false, List.of("Host", "Guest"), "folder", "Guest", false);
		presence.accept(generation, response("Host", false, 1_000L));
		assertTrue(presence.apply(shell, 45_999L).ownerConnected());
		assertTrue(presence.apply(shell, 46_000L).ownerConnected());
		assertTrue(presence.apply(shell, 86_400_000L).ownerConnected(), "idle time is not evidence of a disconnect");
		presence.accept(generation, new SharingApiClient.PlayerPresence(List.of(), Map.of()));
		assertFalse(presence.apply(shell, 47_000L).ownerConnected());
		presence.accept(generation, response("Host", false, 0L));
		assertFalse(presence.apply(shell, 47_000L).ownerConnected());
	}

	@Test void backendPresenceChangesReplaceConnectionAndEntitlementForTheSameRoster() {
		var presence = new PartyLocalPresence();
		long generation = presence.select("network/party");
		var shell = PartySyncService.Info.localShell("Host", true, List.of("Host", "Guest"), "folder", "Host", false);
		presence.accept(generation, response("Guest", false, 1_000L));
		assertEquals(Boolean.TRUE, presence.apply(shell, 86_400_000L).memberConnectedStatus("Guest"));
		assertEquals(Boolean.FALSE, presence.apply(shell, 86_400_000L).memberPaidStatus("Guest"));
		presence.accept(generation, response("Guest", true, 2_000L));
		assertEquals(Boolean.TRUE, presence.apply(shell, 86_400_000L).memberPaidStatus("Guest"));
		presence.accept(generation, new SharingApiClient.PlayerPresence(List.of(), Map.of()));
		assertNull(presence.apply(shell, 86_400_000L).memberConnectedStatus("Guest"));
	}

	@Test void lateResponseCannotCrossAccountNetworkOrRosterReset() {
		var presence = new PartyLocalPresence();
		long old = presence.select("accountA/networkA/partyA");
		presence.select("accountB/networkB/partyB");
		presence.accept(old, response("Host", false, 1_000L));
		var shell = PartySyncService.Info.localShell("Host", false, List.of("Host", "Guest"), "folder", "Guest", false);
		assertFalse(presence.apply(shell, 2_000L).ownerConnected());
	}

	@Test void localDiscoveryCannotReplaceCloudPartyMetadataOrAddMembers() {
		var presence = new PartyLocalPresence();
		long generation = presence.select("network/party");
		presence.accept(generation, response("Stranger", true, 1_000L));
		var shell = PartySyncService.Info.localShell("Host", false, List.of("Host", "Guest"), "folder", "Guest", false);
		assertEquals(shell, presence.apply(shell, 2_000L));
		var cloud = new PartySyncService.Info("cloud", "Host", false, List.of("Guest"), "active", 0L, "folder",
			true, true, true, Map.of(), Map.of());
		assertSame(cloud, presence.apply(cloud, 2_000L));
	}

	private static SharingApiClient.PlayerPresence response(String username, boolean paid, long observedAt) {
		return new SharingApiClient.PlayerPresence(List.of(new SharingApiClient.Player(username, "verified-uuid", paid, false)),
			Map.of(username, observedAt));
	}
}
