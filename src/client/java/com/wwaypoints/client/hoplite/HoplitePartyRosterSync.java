package com.wwaypoints.client.hoplite;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Pure roster-diff rules shared by the live Hoplite coordinator and regression tests. */
final class HoplitePartyRosterSync {
	private HoplitePartyRosterSync() { }

	/** Resolve account-facing controls back to one confirmed native command target. */
	static Optional<String> nativeMember(String username, Set<String> nativeMembers,
		java.util.function.UnaryOperator<String> accountName) {
		String requested = username == null ? "" : username.trim();
		if (!requested.matches("[A-Za-z0-9_]{3,16}")) return Optional.empty();
		var matches = nativeMembers.stream().filter(name -> name.equalsIgnoreCase(requested)
			|| requested.equalsIgnoreCase(accountName.apply(name))).toList();
		return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
	}

	static String confirmedInvitationOwner(String leader, String acceptedInviter) {
		return leader == null || leader.isBlank() ? acceptedInviter : leader;
	}

	static boolean canCreateParty(String leader, Set<String> roster, String self, boolean paid) {
		return paid && leader != null && !leader.isBlank() && self != null
			&& roster.contains(leader.toLowerCase(Locale.ROOT)) && roster.contains(self.toLowerCase(Locale.ROOT));
	}

	static boolean containsFolderMembers(Set<String> canonicalRoster, List<String> folderMembers) {
		return folderMembers.stream().allMatch(name -> canonicalRoster.contains(name.toLowerCase(Locale.ROOT)));
	}

	static boolean hasUnresolvedAliases(Set<String> roster, String owner, List<String> members) {
		return !containsFolderMembers(roster, members) && roster.stream().anyMatch(name ->
			!name.equalsIgnoreCase(owner) && members.stream().noneMatch(name::equalsIgnoreCase));
	}

	/** Alias hints may retain accepted accounts, but cannot add an account or grant leadership. */
	static Set<String> reconcileAcceptedAliases(Set<String> nativeRoster, String owner, List<String> members,
		java.util.function.UnaryOperator<String> displayName) {
		Set<String> accepted = new java.util.HashSet<>();
		members.forEach(name -> accepted.add(name.toLowerCase(Locale.ROOT)));
		accepted.add(owner.toLowerCase(Locale.ROOT));
		Set<String> result = new java.util.LinkedHashSet<>();
		for (String name : nativeRoster) {
			String account = displayName.apply(name).toLowerCase(Locale.ROOT);
			result.add(accepted.contains(account) ? account : name);
		}
		return Set.copyOf(result);
	}

	static boolean canAdoptParty(String linkedId, String currentId, boolean authoritativeRoster) {
		return linkedId.isBlank() || !linkedId.equals(currentId) && authoritativeRoster;
	}

	static long invitationRetryDelay(int attempt) {
		return Math.min(60_000L, 10_000L << Math.min(3, Math.max(0, attempt - 1)));
	}

	static boolean hasRecentInvite(Map<String, Long> invited, long now, long windowMs) {
		return invited.values().stream().anyMatch(at -> now - at < windowMs);
	}

	static Set<String> canonicalRoster(Set<String> partyMembers, Set<String> selfAliases, String authenticatedSelf) {
		Set<String> result = new java.util.LinkedHashSet<>(partyMembers);
		String selfKey = authenticatedSelf == null ? "" : authenticatedSelf.toLowerCase(Locale.ROOT);
		boolean replacedSelfAlias = selfAliases != null && result.removeIf(selfAliases::contains);
		if (replacedSelfAlias && !selfKey.isBlank()) result.add(selfKey);
		return Set.copyOf(result);
	}

	static boolean canRecoverPausedParty(boolean localOnly, boolean present, String status,
		boolean authoritativeRoster, String nativeLeader, String folderLeader) {
		return !localOnly && present && "access_paused".equals(status) && authoritativeRoster
			&& nativeLeader != null && !nativeLeader.isBlank() && !nativeLeader.equalsIgnoreCase(folderLeader);
	}

	static boolean confirmedTransferAway(String partyLeader, String self, String promotedLeader) {
		return partyLeader != null && promotedLeader != null && !partyLeader.isBlank()
			&& partyLeader.equalsIgnoreCase(promotedLeader) && !partyLeader.equalsIgnoreCase(self);
	}

	static boolean shouldRepairFolderLeadership(String partyLeader, Set<String> selfAliases,
		String folderLeader, List<String> folderMembers, boolean folderOwned, boolean authoritativeRoster) {
		if (!folderOwned || !authoritativeRoster || partyLeader == null || partyLeader.isBlank()
			|| selfAliases == null || selfAliases.contains(partyLeader.toLowerCase(Locale.ROOT))
			|| partyLeader.equalsIgnoreCase(folderLeader)) return false;
		return folderMembers != null && folderMembers.stream().anyMatch(partyLeader::equalsIgnoreCase);
	}

	static boolean shouldClaimCoordinatedParty(String partyLeader, Set<String> selfAliases,
		String folderLeader, List<String> folderMembers, Set<String> partyMembers,
		boolean canCoordinate, boolean authoritativeRoster) {
		if (!canCoordinate || !authoritativeRoster || partyLeader == null || partyLeader.isBlank()
			|| selfAliases == null || !selfAliases.contains(partyLeader.toLowerCase(Locale.ROOT))
			|| partyLeader.equalsIgnoreCase(folderLeader) || folderMembers == null || partyMembers == null)
			return false;
		Set<String> backendMembers = folderMembers.stream()
			.map(value -> value.toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.toSet());
		return backendMembers.contains(partyLeader.toLowerCase(Locale.ROOT))
			&& partyMembers.containsAll(backendMembers);
	}

	static boolean shouldRetryAcceptedParty(String acceptedLeader, int scheduledLookups, boolean localOnly) {
		return localOnly && acceptedLeader != null && !acceptedLeader.isBlank() && scheduledLookups < 3;
	}

	/**
	 * Whether an invitation is for the folder of the native party this player is in. A folder can
	 * still be hosted by a member after the leadership moved to somebody without the mod, so the
	 * only invitation waiting may come from any confirmed member, but never from outside the party.
	 */
	static boolean invitationOwnerMatches(String sender, String confirmedOwner,
		int candidateCount, Set<String> partyNames) {
		return sender != null && (sender.equalsIgnoreCase(confirmedOwner)
			|| candidateCount == 1 && partyNames.contains(sender.toLowerCase(Locale.ROOT)));
	}

	/** Every native member under the name Hoplite shows and, once proven, the account behind a nickname. */
	static Set<String> partyNames(Set<String> nativeRoster, java.util.function.UnaryOperator<String> accountName) {
		Set<String> result = new java.util.HashSet<>();
		for (String name : nativeRoster) {
			result.add(name.toLowerCase(Locale.ROOT));
			result.add(accountName.apply(name).toLowerCase(Locale.ROOT));
		}
		return result;
	}

	static Optional<String> staleFolderMember(Set<String> partyMembers, String owner,
		List<String> folderMembers, boolean authoritative) {
		return staleFolderMember(partyMembers, owner, folderMembers, authoritative, Set.of());
	}

	static Optional<String> staleFolderMember(Set<String> partyMembers, String owner,
		List<String> folderMembers, boolean authoritative, Set<String> confirmedDepartures) {
		return folderMembers.stream()
			.filter(name -> !name.equalsIgnoreCase(owner))
			.filter(name -> !partyMembers.contains(name.toLowerCase(Locale.ROOT)))
			.filter(name -> authoritative || confirmedDepartures.contains(name.toLowerCase(Locale.ROOT)))
			.findFirst();
	}

	static Optional<String> missingFolderMember(Set<String> partyMembers, String self,
		List<String> folderMembers, Map<String, Long> invited, long now, long retryMs) {
		return missingFolderMember(partyMembers, self, folderMembers, invited, now, retryMs, Set.of());
	}

	/**
	 * The next party member who should be invited to the folder.
	 *
	 * blocked names are skipped rather than ending the search. They belong to a
	 * different Party Folder, so inviting them cannot succeed until they leave
	 * it, but the rest of the roster still needs inviting: filtering them here
	 * rather than after the fact is what stops one blocked member starving
	 * everybody behind them.
	 */
	static Optional<String> missingFolderMember(Set<String> partyMembers, String self,
		List<String> folderMembers, Map<String, Long> invited, long now, long retryMs,
		Set<String> blocked) {
		return partyMembers.stream()
			.filter(name -> !name.equalsIgnoreCase(self))
			.filter(name -> folderMembers.stream().noneMatch(name::equalsIgnoreCase))
			.filter(name -> !blocked.contains(name.toLowerCase(Locale.ROOT)))
			.filter(name -> now - invited.getOrDefault(name.toLowerCase(Locale.ROOT), 0L) >= retryMs)
			.findFirst();
	}
}
