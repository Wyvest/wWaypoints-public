package com.wwaypoints.client.sharing;

import com.wwaypoints.client.hoplite.HoplitePartyIntegration;
import com.wwaypoints.client.util.LocalPlayerIdentity;
import net.minecraft.client.Minecraft;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/** Native roster identity hints; cloud permissions always remain backend-owned. */
final class PartyLocalPresence {
	static final long REFRESH_MS = 30_000L;
	private static final long PRESENCE_TTL_MS = 45_000L;
	private String contextKey = "";
	private long generation, nextReadAt, lastReadAt;
	private boolean pending;
	private String resolvedRoster = "";
	private Map<String, Member> members = Map.of();
	private Map<String, String> displayNames = Map.of();

	void reset() {
		generation++;
		contextKey = "";
		nextReadAt = 0L;
		lastReadAt = 0L;
		pending = false;
		resolvedRoster = "";
		members = Map.of();
		displayNames = Map.of();
	}

	void request() { nextReadAt = Math.min(nextReadAt, lastReadAt + 2_000L); }

	/**
	 * Reads the party roster's presence.
	 *
	 * streamAlive widens the fallback interval. This read is not the mechanism for
	 * learning that the roster changed: a party-scope hint on the event stream
	 * already reaches requestImmediateSync, which calls request() below and forces
	 * a read within two seconds. The interval exists only for clients with no
	 * stream, and at thirty seconds ungated it was the largest remaining periodic
	 * load in the client, asking once per party member per half minute for
	 * something the stream reports the moment it changes.
	 *
	 * The folder and party syncs already made this distinction; this one was
	 * missed.
	 */
	void tick(Minecraft client, SharingApiClient api, SharingWorldContext context, String token,
		PartySyncService.Info party, long now, boolean streamAlive) {
		if (!party.present()) {
			if (!contextKey.isEmpty()) reset();
			return;
		}
		List<String> roster = requestedRoster(party);
		String rosterKey = party.partyId() + "\0" + String.join(",", roster);
		select(context.presenceKey() + "\0" + token + "\0" + rosterKey);
		if (pending || now < nextReadAt) return;
		pending = true;
		lastReadAt = now;
		nextReadAt = now + (streamAlive ? SharingLiveConnection.SAFETY_REFRESH_MS : REFRESH_MS);
		long expected = generation;
		Set<String> requestedNames = Set.copyOf(roster);
		api.partyPlayers(token, context, roster).whenComplete((presence, error) -> client.execute(() -> {
			if (expected != generation) return;
			pending = false;
			if (error != null) return;
			Set<String> reserved = new HashSet<>(LocalPlayerIdentity.keys(client));
			if (!party.localOnly()) {
				reserved.add(party.owner().toLowerCase(Locale.ROOT));
				party.members().forEach(name -> reserved.add(name.toLowerCase(Locale.ROOT)));
			}
			accept(expected, presence, reserved, requestedNames);
			resolvedRoster = rosterKey;
			nextReadAt = Math.min(nextReadAt, refreshAt(presence, System.currentTimeMillis()));
			presence.players().forEach(player -> SharingPlayerIdentities.remember(player.username(), player.uuid()));
			HoplitePartyIntegration.observeConnected(observations());
		}));
	}

	private static List<String> requestedRoster(PartySyncService.Info party) {
		List<String> roster = new ArrayList<>(party.members());
		roster.add(party.owner());
		roster.addAll(HoplitePartyIntegration.partyMembers());
		return roster.stream().map(name -> name.toLowerCase(Locale.ROOT)).distinct().sorted().toList();
	}

	boolean rosterResolved(PartySyncService.Info party) {
		return resolvedRoster.equals(party.partyId() + "\0" + String.join(",", requestedRoster(party)));
	}

	static long refreshAt(SharingApiClient.PlayerPresence presence, long now) {
		long next = now + REFRESH_MS;
		for (long observed : presence.observedAt().values()) {
			if (observed > 0L) next = Math.min(next, Math.max(now + 2_000L, observed + PRESENCE_TTL_MS - 1_000L));
		}
		// Refresh before evidence expires: a poll just before the peer's heartbeat
		// must not produce an artificial offline gap until our next periodic read.
		return next;
	}

	long select(String key) {
		if (!contextKey.equals(key)) { reset(); contextKey = key; }
		return generation;
	}

	void accept(long expected, SharingApiClient.PlayerPresence presence) {
		accept(expected, presence, Set.of(), Set.of());
	}

	void accept(long expected, SharingApiClient.PlayerPresence presence, Set<String> localNames, Set<String> requestedNames) {
		if (expected != generation) return;
		Map<String, Member> snapshot = new HashMap<>();
		Map<String, String> names = new HashMap<>(displayNames);
		Set<String> reserved = new HashSet<>(localNames);
		Set<String> returned = new HashSet<>();
		presence.players().forEach(player -> returned.add(player.username().toLowerCase(Locale.ROOT)));
		reserved.addAll(returned);
		names.entrySet().removeIf(entry -> reserved.contains(entry.getKey())
			|| returned.contains(entry.getValue().toLowerCase(Locale.ROOT)));
		Map<String, String> aliasOwners = new HashMap<>();
		Set<String> ambiguous = new HashSet<>();
		for (var player : presence.players()) for (String alias : player.aliases()) {
			String key = alias.toLowerCase(Locale.ROOT);
			if (!key.matches("[a-z0-9_]{3,16}") || reserved.contains(key) || !requestedNames.contains(key)) continue;
			String owner = player.username().toLowerCase(Locale.ROOT);
			String previous = aliasOwners.putIfAbsent(key, owner);
			if (previous != null && !previous.equals(owner)) ambiguous.add(key);
		}
		for (var player : presence.players()) {
			names.put(player.username().toLowerCase(Locale.ROOT), player.username());
			long observed = presence.observedAt().entrySet().stream()
				.filter(entry -> entry.getKey().equalsIgnoreCase(player.username()))
				.mapToLong(Map.Entry::getValue).findFirst().orElse(0L);
			if (observed > 0L) snapshot.put(player.username().toLowerCase(Locale.ROOT), new Member(player.paid(), observed));
		}
		// Alias claims describe roster rows only; they never enter account lookup or authorization.
		aliasOwners.forEach((alias, owner) -> {
			if (ambiguous.contains(alias)) names.remove(alias);
			else if (snapshot.containsKey(owner)) {
				snapshot.put(alias, snapshot.get(owner));
				names.put(alias, names.get(owner));
			}
		});
		members = Map.copyOf(snapshot);
		displayNames = Map.copyOf(names);
	}

	// Keep the last known account label during disconnects, only within this account/network/roster.
	String displayUsername(String username) {
		return username == null ? null : displayNames.getOrDefault(username.toLowerCase(Locale.ROOT), username);
	}

	/** Transfer callers use account names, while Hoplite keeps native nickname targets. */
	boolean containsMember(List<String> nativeMembers, String username) {
		return username != null && nativeMembers.stream().anyMatch(name ->
			displayUsername(LocalPlayerIdentity.canonicalSelf(name)).equalsIgnoreCase(username));
	}

	Map<String, Long> observations() {
		Map<String, Long> result = new HashMap<>();
		members.forEach((name, member) -> result.put(name, member.observedAt()));
		return Map.copyOf(result);
	}

	PartySyncService.Info apply(PartySyncService.Info party, long now) {
		if (!party.localOnly() || members.isEmpty()) return party;
		Member owner = members.get(party.owner().toLowerCase(Locale.ROOT));
		Map<String, Boolean> paid = new HashMap<>(party.memberPaid());
		Map<String, Boolean> connected = new HashMap<>(party.memberConnected());
		for (String name : party.members()) {
			Member member = members.get(name.toLowerCase(Locale.ROOT));
			if (member == null) continue;
			paid.put(name, member.paid());
			connected.put(name, member.connected(now));
		}
		return new PartySyncService.Info(party.partyId(), party.owner(), party.owned(), party.members(), party.status(),
			party.graceSeconds(), party.localFolderId(), party.ownerWwaypointsUser() || owner != null,
			owner == null ? party.ownerPaid() : owner.paid(), owner == null ? party.ownerConnected() : owner.connected(now),
			party.canEdit(), Map.copyOf(paid), Map.copyOf(connected), party.canCoordinate(), true);
	}

	private record Member(boolean paid, long observedAt) {
		boolean connected(long now) { return now < observedAt + PRESENCE_TTL_MS; }
	}
}
