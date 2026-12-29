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
import java.util.function.BiConsumer;

/** Native roster identity hints; cloud permissions always remain backend-owned. */
final class PartyLocalPresence {
	private String contextKey = "";
	private long generation;
	private final PushRefreshSchedule refreshes = new PushRefreshSchedule(SharingPlayerDiscovery.REFRESH_INTERVAL_MS);
	private boolean pending;
	private String resolvedRoster = "";
	private Map<String, Member> members = Map.of();
	private Map<String, String> displayNames = Map.of();

	private final BiConsumer<String, List<String>> watcher;

	PartyLocalPresence() { this((token, names) -> WaypointSharingService.get().watchParty(token, names)); }

	PartyLocalPresence(BiConsumer<String, List<String>> watcher) { this.watcher = watcher; }

	void reset() {
		generation++;
		// The connection may have dropped the names with the account, so the next tick says them again.
		watchKey = "";
		contextKey = "";
		refreshes.reset();
		refreshes.request(1);
		pending = false;
		resolvedRoster = "";
		members = Map.of();
		displayNames = Map.of();
	}

	private String watchKey = "";
	private String watchToken = "";

	void request() { refreshes.request(1); }

	void tick(Minecraft client, SharingApiClient api, SharingWorldContext context, String token,
		PartySyncService.Info party, long now) {
		if (!party.present()) {
			if (!contextKey.isEmpty()) reset();
			return;
		}
		List<String> roster = requestedRoster(party);
		watch(token, watchedNames(LocalPlayerIdentity.keys(client), party));
		String rosterKey = party.partyId() + "\0" + String.join(",", roster);
		select(context.presenceKey() + "\0" + token + "\0" + rosterKey);
		PushRefreshSchedule.Ticket read = pending ? null : refreshes.begin(now, SharingStreamPace.current().discoveryMillis());
		if (read == null) return;
		pending = true;
		long expected = generation;
		Set<String> requestedNames = Set.copyOf(roster);
		api.partyPlayers(token, context, roster).whenComplete((presence, error) -> client.execute(() -> {
			if (expected != generation) return;
			pending = false;
			refreshes.complete(read, error != null, System.currentTimeMillis(), SharingRetryBackoff.retryAfterMillis(error));
			if (error != null) return;
			Set<String> reserved = new HashSet<>(LocalPlayerIdentity.keys(client));
			if (!party.localOnly()) {
				reserved.add(party.owner().toLowerCase(Locale.ROOT));
				party.members().forEach(name -> reserved.add(name.toLowerCase(Locale.ROOT)));
			}
			accept(expected, presence, reserved, requestedNames);
			resolvedRoster = rosterKey;
			presence.players().forEach(player -> SharingPlayerIdentities.remember(player.username(), player.uuid()));
			HoplitePartyIntegration.observeConnected(observations());
		}));
	}

	/**
	 * Tells the backend which members to send a hint about, when the account or the members changed.
	 * An empty list clears it, so leaving a party stops the hints.
	 */
	void watch(String token, List<String> names) {
		String key = token + "\0" + String.join(",", names);
		if (key.equals(watchKey)) return;
		watchKey = key;
		watchToken = token;
		watcher.accept(token, names);
	}

	/** The party is over for this player: its members are no longer worth a hint, on this connection or the next. */
	void partyLeft() {
		if (!watchToken.isEmpty()) watch(watchToken, List.of());
	}

	/** The party members worth a hint: everyone in the party except this player's own names. */
	static List<String> watchedNames(Set<String> own, PartySyncService.Info party) {
		return requestedRoster(party).stream().filter(name -> !own.contains(name)).toList();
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
		boolean connected(long now) { return observedAt > 0L; }
	}
}
