package com.wwaypoints.client.hoplite;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Client-thread coordinator for automatically generated Hoplite Party Folders. */
public final class HoplitePartyIntegration {
	private static final HoplitePartyState STATE = new HoplitePartyState();
	private static final Set<String> FRIENDS = new HashSet<>();
	private static final Map<String, Long> hopliteInvited = new HashMap<>();
	private static final Map<String, Long> folderInvited = new HashMap<>();
	private static final Map<String, Integer> folderInviteAttempts = new HashMap<>();
	private static final Map<String, Removal> removals = new HashMap<>();
	private static final Set<String> verifiedPartyInvitations = new HashSet<>();
	private static final HoplitePartyRosterAuthority ROSTER_AUTHORITY = new HoplitePartyRosterAuthority();
	private static List<WaypointSharingService.Invitation> hiddenPartyInvitations = List.of();
	private static LeaveRequest leaveRequest;
	private static DisbandRequest disbandRequest;
	private static TransferRequest transferRequest;
	private static boolean transferInFlight;
	private static Object connection, level;
	private static long nextAction, partyCheckAt, generation, partyUiRevision;
	private static int partyScanFailures, creationFailures, acceptedPartyLookups;
	private static boolean pending, accepting, wasEnabled, linkedPartyConfirmed, partyCheckQueued;
	private static String acceptedLeader = "", confirmedPromotedLeader = "";
	private static Runnable queuedFriends;
	private HoplitePartyIntegration() { }

	public static boolean active() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getCurrentServer() == null || mc.level == null) return false;
		String host = mc.getCurrentServer().ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
		return host.equals("hoplite.gg") || host.endsWith(".hoplite.gg");
	}
	private static boolean enabled() {
		var cfg = WaypointsClient.getConfig();
		return active() && cfg != null && cfg.hopliteEnabled && cfg.hoplitePartyManagement;
	}
	private static String self() { return Minecraft.getInstance().getUser().getName().toLowerCase(Locale.ROOT); }
	private static Set<String> selfAliases() {
		Set<String> names = new HashSet<>();
		names.add(self());
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			//? if >=1.21.9 {
			names.add(mc.player.getGameProfile().name().toLowerCase(Locale.ROOT));
			//?} else {
			/*names.add(mc.player.getGameProfile().getName().toLowerCase(Locale.ROOT));
			*///?}
			String displayed = HoplitePartyState.username(mc.player.getName().getString());
			if (!displayed.isEmpty()) names.add(displayed.toLowerCase(Locale.ROOT));
		}
		return Set.copyOf(names);
	}
	public static Set<String> friends() { return Set.copyOf(FRIENDS); }
	public static List<String> partyMembers() { return enabled() && STATE.known() ? STATE.memberNames() : List.of(); }
	public static long partyUiRevision() { return partyUiRevision; }
	public static long offlineUntil(String username) { return enabled() ? STATE.offlineUntil(username) : 0L; }
	public static boolean disconnectConfirmed(String username) {
		return enabled() && STATE.disconnectConfirmed(username);
	}
	public static boolean suppressScanSound() { return HopliteMenuScan.suppressSound(); }
	public static Set<String> lobbyPlayers() {
		Set<String> names = new HashSet<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() != null) for (var player : mc.getConnection().getOnlinePlayers()) {
			//? if >=1.21.9 {
			names.add(player.getProfile().name().toLowerCase(Locale.ROOT));
			//?} else {
			/*names.add(player.getProfile().getName().toLowerCase(Locale.ROOT));
			*///?}
		}
		return Set.copyOf(names);
	}
	public static void refreshFriends(Runnable callback) {
		if (!active()) {
			if (callback != null) Minecraft.getInstance().execute(callback);
		} else if (!HopliteChatListScan.startFriends(callback)) {
			queuedFriends = callback != null ? callback : () -> {};
		}
	}
	static void observeFriends(Set<String> friends, boolean complete) {
		if (complete) FRIENDS.clear();
		FRIENDS.addAll(friends);
	}
	static void roster(List<HoplitePartyState.Member> members) {
		if (!enabled()) return;
		Set<String> beforeMembers = STATE.members();
		long beforeOffline = STATE.offlineRevision();
		STATE.acceptPartyRoster(members);
		if (!beforeMembers.equals(STATE.members())) {
			folderInviteAttempts.keySet().retainAll(STATE.members());
			for (String member : STATE.members()) if (!beforeMembers.contains(member)) folderInviteAttempts.remove(member);
		}
		HoplitePartyDiagnostics.roster("party list", STATE, selfAliases());
		if (!beforeMembers.equals(STATE.members()) || beforeOffline != STATE.offlineRevision()) partyUiRevision++;
		ROSTER_AUTHORITY.observed(System.currentTimeMillis());
		if (!STATE.leader().isEmpty() && !STATE.members().isEmpty()) linkedPartyConfirmed = true;
		if (disbandRequest != null && STATE.known() && STATE.members().isEmpty()) confirmLinkedDisband();
		requestReconciliation();
	}
	static void partyScanFinished(boolean successful) {
		if (successful) {
			partyScanFailures = 0;
			for (var invite : hiddenPartyInvitations) verifiedPartyInvitations.add(invite.id());
			return;
		}
		if (++partyScanFailures <= 3) requestPartyCheck(switch (partyScanFailures) {
			case 1 -> 1_500L;
			case 2 -> 5_000L;
			default -> 15_000L;
		});
	}
	public static void menuContent(int id) { HopliteMenuScan.content(id); }
	public static void outgoingCommand(String command) {
		if (!enabled()) return;
		String value = command.toLowerCase(Locale.ROOT);
		String[] parts = value.trim().split("\\s+");
		if (parts.length == 3 && (parts[0].equals("party") || parts[0].equals("p"))
			&& parts[1].equals("invite") && parts[2].matches("[a-z0-9_]{3,16}")) {
			hopliteInvited.put(parts[2], System.currentTimeMillis());
		}
		if (HoplitePartyState.requiresRosterVerification(value)) {
			if (leaveRequest == null && disbandRequest == null && removals.isEmpty()) ROSTER_AUTHORITY.invalidate();
			requestPartyCheck(750);
		}
	}
	public static boolean openMenu(ClientboundOpenScreenPacket packet) { return HopliteMenuScan.open(packet); }
	public static boolean closeMenu(int id) { return HopliteMenuScan.closed(id); }
	public static boolean systemMessage(Component message) {
		if (!active()) return false;
		String text = HoplitePartyState.normalize(message.getString());
		if (enabled()) {
			Set<String> before = STATE.members();
			String beforeLeader = STATE.leader();
			String beforeAcceptedInviter = STATE.acceptedInviter();
			boolean beforeAllInvite = STATE.allInviteEnabled();
			long beforeOffline = STATE.offlineRevision();
			long eventAt = System.currentTimeMillis();
			String invitedPlayer = HoplitePartyState.invitedPlayer(text);
			if (!invitedPlayer.isEmpty()) hopliteInvited.put(invitedPlayer, eventAt);
			String removedMember = HoplitePartyState.removedMember(text);
			STATE.acceptSystemMessage(text, self());
			String joinedMember = HoplitePartyState.joinedMember(text);
			if (!joinedMember.isEmpty()) STATE.confirmLocalLeadership(joinedMember, selfAliases(), self());
			String promotedLeader = HoplitePartyState.promotedLeader(text);
			if (!promotedLeader.isEmpty()) {
				confirmedPromotedLeader = promotedLeader;
				confirmLinkedTransfer(promotedLeader);
			}
			if (!STATE.leader().isEmpty() && !STATE.members().isEmpty()) linkedPartyConfirmed = true;
			if (STATE.known() && STATE.members().isEmpty()) HopliteMenuScan.cancelPartyScan();
			if (text.equals("You have left the party!") || text.equals("You are not in a party!")) confirmLinkedLeave();
			if (disbandRequest != null && HoplitePartyState.confirmsPartyEnded(text)) confirmLinkedDisband();
			if (!before.equals(STATE.members())) {
				// A chat event happened after the last complete /party list response. That
				// older roster can no longer prove that an unmentioned folder member left.
				ROSTER_AUTHORITY.invalidate();
				requestReconciliation();
			}
			Removal confirmedRemoval = removals.get(removedMember);
			if (confirmedRemoval != null && !confirmedRemoval.backendMember()) {
				removals.remove(removedMember);
				confirmedRemoval.callback().accept(WaypointSharingService.Result.success(
					removedMember + " was removed from the Hoplite party."));
			}
			boolean partyStateChanged = !before.equals(STATE.members())
				|| !beforeLeader.equals(STATE.leader())
				|| !beforeAcceptedInviter.equals(STATE.acceptedInviter())
				|| beforeAllInvite != STATE.allInviteEnabled()
				|| beforeOffline != STATE.offlineRevision();
			if (partyStateChanged) {
				partyUiRevision++;
				HoplitePartyDiagnostics.roster("chat", STATE, selfAliases());
			}
			if (partyStateChanged || !invitedPlayer.isEmpty() || !promotedLeader.isEmpty()
				|| !removedMember.isEmpty()) nextAction = 0;
		}
		return HopliteChatListScan.system(text) || HopliteMenuScan.system(text);
	}

	public static void tick(Minecraft mc) {
		Object current = active() ? mc.getConnection() : null;
		Object currentLevel = active() ? mc.level : null;
		boolean on = enabled();
		if (current != connection || on != wasEnabled) {
			connection = current; level = currentLevel; wasEnabled = on; generation++;
			STATE.reset(); FRIENDS.clear(); hopliteInvited.clear(); folderInvited.clear(); folderInviteAttempts.clear(); partyUiRevision++;
			verifiedPartyInvitations.clear();
			HoplitePartyDiagnostics.reset();
			hiddenPartyInvitations = List.of(); ROSTER_AUTHORITY.invalidate();
			pending = false; accepting = false; acceptedLeader = ""; acceptedPartyLookups = 0; linkedPartyConfirmed = false;
			confirmedPromotedLeader = "";
			partyScanFailures = 0; creationFailures = 0;
			nextAction = 0; partyCheckAt = 0; partyCheckQueued = false;
			HopliteChatListScan.cancel();
			failRemovals("Party connection changed. Please try again.");
			failLinkedLeave("Party connection changed. Please try again.");
			failLinkedDisband("Party connection changed. Please try again.");
			failLinkedTransfer("Party connection changed. Please try again.");
			if (on) requestPartyCheck(1_500);
		} else if (on && currentLevel != level) {
			level = currentLevel;
			requestPartyCheck(750);
		}
		HopliteMenuScan.tick(mc);
		HopliteChatListScan.tick(mc);
		if (queuedFriends != null) {
			Runnable callback = queuedFriends;
			if (!active()) { queuedFriends = null; mc.execute(callback); }
			else if (HopliteChatListScan.startFriends(callback)) queuedFriends = null;
		}
		if (!on) return;
		long now = System.currentTimeMillis();
		if (partyCheckQueued && now >= partyCheckAt && HopliteChatListScan.startParty()) partyCheckQueued = false;
		for (String name : List.copyOf(removals.keySet())) {
			if (now >= removals.get(name).deadline) {
				Removal removal = removals.remove(name);
				removal.callback.accept(WaypointSharingService.Result.failure("Hoplite did not confirm the kick. No folder member was removed."));
			}
		}
		if (leaveRequest != null && now >= leaveRequest.deadline) {
			LeaveRequest request = leaveRequest;
			leaveRequest = null;
			request.callback.accept(WaypointSharingService.Result.failure(request.confirmed
				? "Hoplite confirmed that you left, but the Party Folder could not be updated."
				: "Hoplite did not confirm leaving. You remain in the Party Folder."));
		}
		if (disbandRequest != null && now >= disbandRequest.deadline) {
			DisbandRequest request = disbandRequest;
			disbandRequest = null;
			request.callback.accept(WaypointSharingService.Result.failure(request.confirmed
				? "Hoplite confirmed the disband, but the Party Folder could not be updated."
				: "Hoplite did not confirm the disband. The Party Folder was kept."));
		}
		if (transferRequest != null && !transferInFlight && now >= transferRequest.deadline) {
			TransferRequest request = transferRequest;
			transferRequest = null;
			request.callback.accept(WaypointSharingService.Result.failure(
				"Hoplite did not confirm the ownership transfer. The Party Folder was not transferred."));
		}
		if (disbandRequest != null) return;
		if (pending || leaveRequest != null || now < nextAction) return;
		if (!STATE.known()) return;
		var party = PartySyncService.get();
		var info = party.snapshot();
		var cfg = WaypointsClient.getConfig();
		String linked = linkedPartyId();
		if (!acceptedLeader.isEmpty() && info.present() && !info.localOnly()) {
			link(info.partyId()); acceptedLeader = ""; acceptedPartyLookups = 0; linked = info.partyId();
		}
		boolean confirmedTransfer = HoplitePartyRosterSync.confirmedTransferAway(
			STATE.leader(), self(), confirmedPromotedLeader);
		Set<String> localNames = selfAliases();
		hopliteInvited.entrySet().removeIf(entry -> now - entry.getValue() >= 60_000);
		folderInvited.entrySet().removeIf(entry -> entry.getValue() != Long.MAX_VALUE && now - entry.getValue() >= 300_000);
		Set<String> observedMembers = new HashSet<>(STATE.members());
		if (localNames.contains(STATE.leader())) observedMembers.addAll(hopliteInvited.keySet());
		Set<String> canonicalRoster = HoplitePartyRosterSync.canonicalRoster(observedMembers, STATE.leader(),
			info.owner(), info.owned(), confirmedTransfer, localNames, self());
		boolean leader = localNames.contains(STATE.leader()) || info.owned() && !confirmedTransfer
			&& canonicalRoster.contains(self());
		if (canonicalRoster.contains(self()) && !STATE.leader().isBlank()) {
			party.ensureLocalShell(STATE.leader(), List.copyOf(canonicalRoster), leader);
			info = party.snapshot();
		} else if (STATE.members().isEmpty()) {
			party.clearLocalShell();
			info = party.snapshot();
		}
		if (linked.isBlank() && info.present() && !info.localOnly() && party.onCurrentNetwork()
			&& info.owner().equalsIgnoreCase(STATE.leader()) && canonicalRoster.containsAll(info.members())) {
			link(info.partyId());
			linked = info.partyId();
		}
		boolean tracked = info.present() && !info.localOnly() && info.partyId().equals(linked) && party.onCurrentNetwork();
		if (!info.localOnly() && info.present()) creationFailures = 0;
		boolean authoritativeRoster = ROSTER_AUTHORITY.fresh(now);
		if (info.present() && !info.localOnly() && party.onCurrentNetwork()
			&& (linked.isBlank() || tracked)
			&& HoplitePartyRosterSync.shouldClaimCoordinatedParty(STATE.leader(), localNames,
				info.owner(), info.members(), canonicalRoster, info.canCoordinate(), authoritativeRoster)) {
			if (linked.isBlank()) link(info.partyId());
			confirmLinkedTransfer(STATE.leader());
			return;
		}
		if (tracked && !transferInFlight && (confirmedTransfer
			|| HoplitePartyRosterSync.shouldRepairFolderLeadership(STATE.leader(), localNames,
				info.owner(), info.members(), info.owned(), authoritativeRoster))) {
			confirmLinkedTransfer(STATE.leader());
			return;
		}
		// Unknown leadership is never a reason to destroy a folder.
		boolean forming = HoplitePartyRosterSync.hasRecentInvite(hopliteInvited, now, 60_000);
		boolean ended = HoplitePartyRosterSync.shouldEnd(STATE.members().isEmpty(), linkedPartyConfirmed, forming);
		if (tracked && info.owned() && ended) {
			pending = true; long epoch = generation;
			party.disbandFolderOnly(result -> { if (epoch != generation) return; pending = false; nextAction = now + 3000; if (result.successful()) link(""); });
			return;
		}
		if (tracked && !info.owned() && ended) {
			pending = true; long epoch = generation;
			party.leaveFolderOnly(result -> { if (epoch != generation) return; pending = false; nextAction = now + 1500; if (result.successful()) link(""); });
			return;
		}
		if (info.localOnly() && !acceptedLeader.isEmpty()) {
			if (!HoplitePartyRosterSync.shouldRetryAcceptedParty(acceptedLeader, acceptedPartyLookups, true)) {
				HoplitePartyDiagnostics.decision("stopped accepted folder recovery after three backend lookups");
				acceptedLeader = "";
			} else {
				acceptedPartyLookups++;
				party.requestImmediateSync();
				nextAction = now + 3_000;
				return;
			}
		}
		if ((info.localOnly() || !info.present()) && !accepting && canonicalRoster.contains(self())) acceptInvitation();
		if (accepting) return;
		if ((info.localOnly() || !info.present())
			&& com.wwaypoints.client.sharing.SharingAuthService.get().snapshot().paid()) {
			// Authentication and stale backend membership can resolve after the initial
			// roster observation. A confirmed leader must keep retrying while Hoplite
			// still reports the party instead of permanently missing its folder shell.
			if (WaypointsClient.waypointManager == null) return;
			pending = true; long epoch = generation;
			party.create(null, List.of(), STATE.leader(), result -> {
				if (epoch != generation) return;
				pending = false;
				if (result.successful()) {
					var activated = party.snapshot();
					if (!activated.localOnly() && activated.owner().equalsIgnoreCase(STATE.leader())) {
						creationFailures = 0;
						nextAction = System.currentTimeMillis() + 1000;
						link(activated.partyId());
						HoplitePartyDiagnostics.decision("Sponsored Party Folder activated for " + STATE.leader());
					} else {
						creationFailures++;
						nextAction = System.currentTimeMillis() + creationRetryDelay();
						HoplitePartyDiagnostics.decision("Existing Party Folder belongs to a different Hoplite party");
					}
				} else {
					creationFailures++;
					nextAction = System.currentTimeMillis() + creationRetryDelay();
					HoplitePartyDiagnostics.decision("Party Folder creation delayed: " + result.error());
					party.requestImmediateSync();
				}
			});
			return;
		}
		if (!info.canCoordinate() || !party.onCurrentNetwork()) return;
		// An unlinked legacy Party Folder is not silently adopted as an integration-owned folder.
		if (!tracked) return;
		var staleMember = HoplitePartyRosterSync.staleFolderMember(canonicalRoster, info.owner(), info.members(),
			ROSTER_AUTHORITY.fresh(now));
		if (staleMember.isPresent()) {
			String name = staleMember.get();
			pending = true; long epoch = generation;
			party.removeMemberFromFolder(name, result -> {
				if (epoch != generation) return;
				pending = false; nextAction = System.currentTimeMillis() + 1000;
				Removal removal = removals.remove(name.toLowerCase(Locale.ROOT));
				if (removal != null) removal.callback.accept(result);
			});
			return;
		}
		var missingMember = HoplitePartyRosterSync.missingFolderMember(canonicalRoster, self(), info.members(),
			folderInvited, now, 300_000);
		if (missingMember.isPresent()) {
			String name = missingMember.get();
			int attempt = folderInviteAttempts.merge(name, 1, Integer::sum);
			folderInvited.put(name, attempt >= 3 ? Long.MAX_VALUE : now);
			pending = true; long epoch = generation;
			party.inviteFolderOnly(name, result -> {
				if (epoch != generation) return;
				pending = false;
				nextAction = System.currentTimeMillis() + (result.successful() ? 1000 : 10_000);
				if (result.successful()) requestReconciliation();
			});
			return;
		}
	}
	private static void acceptInvitation() {
		var sharing = WaypointSharingService.get();
		String confirmedOwner = HoplitePartyRosterSync.confirmedInvitationOwner(STATE.leader(), STATE.acceptedInviter());
		Set<String> localNames = selfAliases();
		boolean localMemberConfirmed = STATE.members().stream().anyMatch(localNames::contains);
		if (confirmedOwner.isEmpty()) {
			HoplitePartyDiagnostics.decision("waiting to accept folder invitation: Hoplite leader is unknown");
			return;
		}
		if (!STATE.members().contains(confirmedOwner.toLowerCase(Locale.ROOT))) {
			HoplitePartyDiagnostics.decision("waiting to accept folder invitation: confirmed owner is absent from roster");
			return;
		}
		List<WaypointSharingService.Invitation> candidates = hiddenPartyInvitations.stream()
			.filter(invite -> invite.incoming() && invite.type() == WaypointSharingService.InvitationType.PARTY)
			.toList();
		if (candidates.isEmpty()) {
			HoplitePartyDiagnostics.decision("waiting to accept folder invitation: backend invitation is absent");
			return;
		}
		for (var invite : candidates) {
			if (!HoplitePartyRosterSync.invitationOwnerMatches(
				invite.sender(), confirmedOwner, candidates.size(), localMemberConfirmed)) continue;
			HoplitePartyDiagnostics.decision("accepting folder invitation from " + invite.sender());
			accepting = true; long epoch = generation; String leader = invite.sender();
			sharing.respondToInvitation(invite, true, result -> {
				if (epoch != generation) return;
				accepting = false; nextAction = System.currentTimeMillis() + 3000;
				if (result.successful()) {
					HoplitePartyDiagnostics.decision("folder invitation accepted from " + leader);
					acceptedLeader = leader;
					acceptedPartyLookups = 1;
					hiddenPartyInvitations = hiddenPartyInvitations.stream().filter(value -> !value.id().equals(invite.id())).toList();
					requestReconciliation();
				} else HoplitePartyDiagnostics.decision("folder invitation failed: " + result.error());
			});
			break;
		}
	}
	public static List<WaypointSharingService.Invitation> hideManagedInvitations(List<WaypointSharingService.Invitation> invitations) {
		if (!enabled()) {
			hiddenPartyInvitations = List.of();
			return invitations;
		}
		hiddenPartyInvitations = invitations.stream()
			.filter(invite -> invite.incoming() && invite.type() == WaypointSharingService.InvitationType.PARTY)
			.toList();
		HoplitePartyDiagnostics.invitations(hiddenPartyInvitations);
		Set<String> currentIds = hiddenPartyInvitations.stream()
			.map(WaypointSharingService.Invitation::id).collect(java.util.stream.Collectors.toSet());
		verifiedPartyInvitations.retainAll(currentIds);
		boolean localMemberConfirmed = STATE.members().stream().anyMatch(selfAliases()::contains);
		boolean readyToAccept = localMemberConfirmed
			&& !HoplitePartyRosterSync.confirmedInvitationOwner(STATE.leader(), STATE.acceptedInviter()).isEmpty();
		if (!readyToAccept && hiddenPartyInvitations.stream()
			.anyMatch(invite -> !verifiedPartyInvitations.contains(invite.id()))) requestPartyCheck(0);
		return invitations.stream().filter(invite -> !hiddenPartyInvitations.contains(invite)).toList();
	}
	public static boolean managesLinkedParty() {
		var info = PartySyncService.get().snapshot();
		return enabled() && info.present() && (info.localOnly() || info.partyId().equals(linkedPartyId()));
	}
	public static boolean canInviteLinkedParty() {
		if (!managesLinkedParty()) return false;
		return STATE.canInvite(selfAliases());
	}
	static boolean canManageInvites(String leader, Set<String> localAliases) {
		return leader != null && !leader.isBlank() && localAliases != null && localAliases.contains(leader);
	}
	public static void inviteLinkedPlayer(String partyId, String username) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return;
		mc.execute(() -> {
			var info = PartySyncService.get().snapshot();
			if (!managesLinkedParty() || !info.owned() || !info.partyId().equals(partyId)
				|| !STATE.canInvite(selfAliases())
				|| mc.getConnection() == null || username == null || !username.matches("[A-Za-z0-9_]{3,16}")) return;
			long now = System.currentTimeMillis();
			String target = username.toLowerCase(Locale.ROOT);
			// PartySyncService has already created this backend invitation. Remember it
			// so roster reconciliation does not immediately submit a duplicate.
			folderInvited.put(target, now);
			hopliteInvited.put(target, now);
			mc.getConnection().sendCommand("party invite " + username);
		});
	}
	public static boolean inviteLinkedMember(String partyId, String username,
		Consumer<WaypointSharingService.Result<String>> callback) {
		var info = PartySyncService.get().snapshot();
		if (!managesLinkedParty() || !info.partyId().equals(partyId)) return false;
		// A sponsored coordinator creates the backend invitation before issuing the
		// Hoplite command. Without sponsored backend access, the native Hoplite
		// invitation remains available and must not attempt a Party API call.
		if (selfAliases().contains(STATE.leader()) && backendPartyCallsAvailable(info)) return false;
		if (!canInviteLinkedParty()) {
			callback.accept(WaypointSharingService.Result.failure(
				"The Hoplite party host must enable /p allinvite before members can invite players."));
			return true;
		}
		String target = username == null ? "" : username.trim();
		if (!target.matches("[A-Za-z0-9_]{3,16}") || WaypointSharingService.isLocalUsername(target)) {
			callback.accept(WaypointSharingService.Result.failure("That player cannot be invited."));
			return true;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() == null) {
			callback.accept(WaypointSharingService.Result.failure("Connect to Hoplite before inviting players."));
			return true;
		}
		hopliteInvited.put(target.toLowerCase(Locale.ROOT), System.currentTimeMillis());
		mc.getConnection().sendCommand("party invite " + target);
		callback.accept(WaypointSharingService.Result.success(target + " was invited to the Hoplite party."));
		return true;
	}
	public static boolean removeLinkedMember(String username, Consumer<WaypointSharingService.Result<String>> callback) {
		var info = PartySyncService.get().snapshot();
		if (!enabled() || !managesLinkedParty()) return false;
		if (!selfAliases().contains(STATE.leader())) {
			callback.accept(WaypointSharingService.Result.failure("Only the confirmed Hoplite party leader can remove members.")); return true;
		}
		String name = username.toLowerCase(Locale.ROOT);
		if (!STATE.members().contains(name)) return false;
		if (!username.matches("[A-Za-z0-9_]{3,16}") || name.equals(self()) || removals.containsKey(name)) {
			callback.accept(WaypointSharingService.Result.failure("That member cannot be removed right now.")); return true;
		}
		boolean backendMember = backendPartyCallsAvailable(info)
			&& info.members().stream().anyMatch(member -> member.equalsIgnoreCase(username));
		removals.put(name, new Removal(System.currentTimeMillis() + 10_000, backendMember, callback));
		Minecraft.getInstance().getConnection().sendCommand("party kick " + username);
		return true;
	}
	public static boolean transferLinkedOwnership(String username,
		Consumer<WaypointSharingService.Result<String>> callback) {
		var info = PartySyncService.get().snapshot();
		if (!managesLinkedParty()) return false;
		if (!selfAliases().contains(STATE.leader())) {
			callback.accept(WaypointSharingService.Result.failure(
				"Only the confirmed Hoplite party leader can transfer ownership."));
			return true;
		}
		String target = username == null ? "" : username.trim();
		String key = target.toLowerCase(Locale.ROOT);
		if (!target.matches("[A-Za-z0-9_]{3,16}") || selfAliases().contains(key)
			|| !STATE.members().contains(key) || transferRequest != null || transferInFlight
			|| Minecraft.getInstance().getConnection() == null) {
			callback.accept(WaypointSharingService.Result.failure("That member cannot receive ownership right now."));
			return true;
		}
		transferRequest = new TransferRequest(key, System.currentTimeMillis() + 10_000, callback);
		Minecraft.getInstance().getConnection().sendCommand("p promote " + target);
		return true;
	}
	public static boolean leaveLinkedParty(Consumer<WaypointSharingService.Result<String>> callback) {
		var info = PartySyncService.get().snapshot();
		if (!enabled() || !info.present() || info.owned() || !managesLinkedParty()) return false;
		if (leaveRequest != null) {
			callback.accept(WaypointSharingService.Result.failure("Leaving the Hoplite party is already in progress."));
			return true;
		}
		leaveRequest = new LeaveRequest(System.currentTimeMillis() + 10_000, callback);
		Minecraft.getInstance().getConnection().sendCommand("party leave");
		return true;
	}
	public static boolean disbandLinkedParty(Consumer<WaypointSharingService.Result<String>> callback) {
		var info = PartySyncService.get().snapshot();
		if (!enabled() || !info.present() || !managesLinkedParty()) return false;
		if (!selfAliases().contains(STATE.leader())) {
			callback.accept(WaypointSharingService.Result.failure("Only the confirmed Hoplite party leader can disband the party."));
			return true;
		}
		if (disbandRequest != null) {
			callback.accept(WaypointSharingService.Result.failure("Disbanding the Hoplite party is already in progress."));
			return true;
		}
		long now = System.currentTimeMillis();
		disbandRequest = new DisbandRequest(now + 10_000, callback);
		Minecraft.getInstance().getConnection().sendCommand("party disband");
		return true;
	}
	private static void confirmLinkedLeave() {
		LeaveRequest request = leaveRequest;
		if (request == null || request.confirmed) return;
		request.confirmed = true;
		request.deadline = System.currentTimeMillis() + 30_000;
		var party = PartySyncService.get();
		Consumer<WaypointSharingService.Result<String>> completed = result -> {
			if (leaveRequest != request) return;
			leaveRequest = null;
			if (result.successful()) link("");
			request.callback.accept(result);
		};
		if (backendPartyCallsAvailable(party.snapshot())) party.leaveFolderOnly(completed);
		else party.clearAfterNativePartyEnded("You left the party.", completed);
	}
	private static void confirmLinkedDisband() {
		DisbandRequest request = disbandRequest;
		if (request == null || request.confirmed) return;
		request.confirmed = true;
		request.deadline = System.currentTimeMillis() + 30_000;
		var party = PartySyncService.get();
		Consumer<WaypointSharingService.Result<String>> completed = result -> {
			if (disbandRequest != request) return;
			disbandRequest = null;
			if (result.successful()) link("");
			request.callback.accept(result);
		};
		if (backendPartyCallsAvailable(party.snapshot())) party.disbandFolderOnly(completed);
		else party.clearAfterNativePartyEnded("Party disbanded.", completed);
	}
	private static void confirmLinkedTransfer(String promotedLeader) {
		if (transferInFlight || promotedLeader == null || promotedLeader.isBlank()) return;
		var info = PartySyncService.get().snapshot();
		if (!managesLinkedParty()
			|| STATE.members().stream().noneMatch(member -> member.equalsIgnoreCase(promotedLeader))) return;
		TransferRequest request = transferRequest;
		if (request != null && !request.username.equalsIgnoreCase(promotedLeader)) {
			transferRequest = null;
			request.callback.accept(WaypointSharingService.Result.failure(
				"Hoplite promoted a different member. Refreshing Party Folder ownership."));
			request = null;
		}
		if (!backendPartyCallsAvailable(info)) {
			if (request != null && transferRequest == request) {
				transferRequest = null;
				request.callback.accept(WaypointSharingService.Result.success(
					promotedLeader + " now leads the Hoplite party."));
			}
			nextAction = 0;
			requestReconciliation();
			return;
		}
		transferInFlight = true;
		TransferRequest matched = request;
		PartySyncService.get().transferFolderOwnership(promotedLeader, result -> {
			transferInFlight = false;
			nextAction = System.currentTimeMillis() + (result.successful() ? 1_000 : 10_000);
			if (result.successful()) confirmedPromotedLeader = "";
			HoplitePartyDiagnostics.decision(result.successful()
				? "Party Folder leadership transferred to " + promotedLeader
				: "Party Folder leadership transfer failed for " + promotedLeader + ": " + result.error());
			if (matched != null && transferRequest == matched) {
				transferRequest = null;
				matched.callback.accept(result);
			} else if (!result.successful()) {
				Minecraft mc = Minecraft.getInstance();
				com.wwaypoints.client.compat.ClientMessageCompat.chat(mc, Component.literal(result.error()));
			}
			requestReconciliation();
		});
	}
	static boolean backendPartyCallsAvailable(PartySyncService.Info info) {
		return info != null && !info.localOnly() && info.active() && info.canCoordinate();
	}
	private static void link(String id) {
		var cfg = WaypointsClient.getConfig();
		if (cfg == null) return;
		cfg.hopliteLinkedPartyIds.put(self(), id == null ? "" : id);
		cfg.hopliteLinkedPartyId = id == null ? "" : id;
		WaypointsClient.saveConfig();
	}
	private static String linkedPartyId() {
		var cfg = WaypointsClient.getConfig();
		if (cfg == null || cfg.hopliteLinkedPartyIds == null) return "";
		return cfg.hopliteLinkedPartyIds.getOrDefault(self(), "");
	}
	private static void requestReconciliation() {
		PartySyncService.get().requestImmediateSync();
	}
	public static boolean awaitingAcceptedParty() {
		return !acceptedLeader.isEmpty() && acceptedPartyLookups <= 3;
	}
	private static void requestPartyCheck(long delayMs) {
		if (!enabled()) return;
		long requestedAt = System.currentTimeMillis() + Math.max(0, delayMs);
		if (!partyCheckQueued || requestedAt < partyCheckAt) partyCheckAt = requestedAt;
		partyCheckQueued = true;
	}
	private static long creationRetryDelay() {
		return creationFailures <= 1 ? 60_000L : 5 * 60_000L;
	}
	private static void failRemovals(String message) {
		var callbacks = List.copyOf(removals.values()); removals.clear();
		callbacks.forEach(value -> value.callback.accept(WaypointSharingService.Result.failure(message)));
	}
	private static void failLinkedLeave(String message) {
		LeaveRequest request = leaveRequest;
		leaveRequest = null;
		if (request != null) request.callback.accept(WaypointSharingService.Result.failure(message));
	}
	private static void failLinkedDisband(String message) {
		DisbandRequest request = disbandRequest;
		disbandRequest = null;
		if (request != null) request.callback.accept(WaypointSharingService.Result.failure(message));
	}
	private static void failLinkedTransfer(String message) {
		TransferRequest request = transferRequest;
		transferRequest = null;
		transferInFlight = false;
		if (request != null) request.callback.accept(WaypointSharingService.Result.failure(message));
	}
	private static final class LeaveRequest {
		private long deadline;
		private final Consumer<WaypointSharingService.Result<String>> callback;
		private boolean confirmed;
		private LeaveRequest(long deadline, Consumer<WaypointSharingService.Result<String>> callback) {
			this.deadline = deadline;
			this.callback = callback;
		}
	}
	private static final class DisbandRequest {
		private long deadline;
		private final Consumer<WaypointSharingService.Result<String>> callback;
		private boolean confirmed;
		private DisbandRequest(long deadline, Consumer<WaypointSharingService.Result<String>> callback) {
			this.deadline = deadline;
			this.callback = callback;
		}
	}
	private static final class TransferRequest {
		private final String username;
		private final long deadline;
		private final Consumer<WaypointSharingService.Result<String>> callback;
		private TransferRequest(String username, long deadline,
			Consumer<WaypointSharingService.Result<String>> callback) {
			this.username = username;
			this.deadline = deadline;
			this.callback = callback;
		}
	}
	private record Removal(long deadline, boolean backendMember,
		Consumer<WaypointSharingService.Result<String>> callback) { }
}
