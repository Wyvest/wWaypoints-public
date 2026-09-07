package com.wwaypoints.client.hoplite;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Pure roster-diff rules shared by the live Hoplite coordinator and regression tests. */
final class HoplitePartyRosterSync {
	private HoplitePartyRosterSync() { }

	static String confirmedInvitationOwner(String leader, String acceptedInviter) {
		return leader == null || leader.isBlank() ? acceptedInviter : leader;
	}

	static boolean shouldEnd(boolean rosterEmpty, boolean partyWasConfirmed, boolean invitePending) {
		return rosterEmpty && (partyWasConfirmed || !invitePending);
	}

	static boolean hasRecentInvite(Map<String, Long> invited, long now, long windowMs) {
		return invited.values().stream().anyMatch(at -> now - at < windowMs);
	}

	static Set<String> canonicalRoster(Set<String> partyMembers, String partyLeader,
		String owner, boolean owned, boolean confirmedTransfer, Set<String> selfAliases, String authenticatedSelf) {
		Set<String> result = new java.util.LinkedHashSet<>(partyMembers);
		String leaderKey = partyLeader == null ? "" : partyLeader.toLowerCase(Locale.ROOT);
		String ownerKey = owner == null ? "" : owner.toLowerCase(Locale.ROOT);
		String selfKey = authenticatedSelf == null ? "" : authenticatedSelf.toLowerCase(Locale.ROOT);
		boolean replacedSelfAlias = selfAliases != null && result.removeIf(selfAliases::contains);
		if (replacedSelfAlias && !selfKey.isBlank()) result.add(selfKey);
		if (owned && !confirmedTransfer && !leaderKey.isBlank() && !ownerKey.isBlank() && !leaderKey.equals(ownerKey)) {
			result.remove(leaderKey);
			result.add(ownerKey);
		}
		return Set.copyOf(result);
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

	static boolean invitationOwnerMatches(String sender, String confirmedOwner,
		int candidateCount, boolean localMemberConfirmed) {
		return sender != null && (sender.equalsIgnoreCase(confirmedOwner)
			|| candidateCount == 1 && localMemberConfirmed);
	}

	static Optional<String> staleFolderMember(Set<String> partyMembers, String owner,
		List<String> folderMembers, boolean authoritative) {
		if (!authoritative) return Optional.empty();
		return folderMembers.stream()
			.filter(name -> !name.equalsIgnoreCase(owner))
			.filter(name -> !partyMembers.contains(name.toLowerCase(Locale.ROOT)))
			.findFirst();
	}

	static Optional<String> missingFolderMember(Set<String> partyMembers, String self,
		List<String> folderMembers, Map<String, Long> invited, long now, long retryMs) {
		return partyMembers.stream()
			.filter(name -> !name.equalsIgnoreCase(self))
			.filter(name -> folderMembers.stream().noneMatch(name::equalsIgnoreCase))
			.filter(name -> now - invited.getOrDefault(name.toLowerCase(Locale.ROOT), 0L) >= retryMs)
			.findFirst();
	}
}
