package com.wwaypoints.client.hoplite;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import com.wwaypoints.client.util.LocalPlayerIdentity;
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
	private static final HopliteBackendActions BACKEND_ACTIONS = new HopliteBackendActions();
	private static final HopliteHeldInvitation HELD_INVITATION = new HopliteHeldInvitation();
	private static final HopliteOutgoingInvitations OUTGOING_INVITATIONS = new HopliteOutgoingInvitations();
	private static final Map<String, Removal> removals = new HashMap<>();
	private static final Set<String> confirmedDepartedMembers = new HashSet<>();
	private static final Set<String> verifiedPartyInvitations = new HashSet<>();
	private static final HoplitePartyRosterAuthority ROSTER_AUTHORITY = new HoplitePartyRosterAuthority();
	private static List<WaypointSharingService.Invitation> hiddenPartyInvitations = List.of();
	private static LeaveRequest leaveRequest;
	private static DisbandRequest disbandRequest;
	private static HopliteTransferRequest transferRequest;
	private static boolean transferInFlight;
	private static Object connection, level;
	private static long nextAction, partyCheckAt, generation, partyUiRevision;
	private static int partyScanFailures, acceptedPartyLookups;
	private static boolean pending, accepting, wasEnabled, linkedPartyConfirmed, partyCheckQueued;
	private static boolean nativeDepartureConfirmed;
	private static boolean awaitingFolderRoster;
	private static String acceptedLeader = "", acceptedPartyId = "", confirmedPromotedLeader = "";
	private static Runnable queuedFriends;
	private HoplitePartyIntegration() { }

	public static boolean active() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getCurrentServer() == null || mc.level == null) return false;
		return HopliteNetwork.isAddress(mc.getCurrentServer().ip);
	}
	private static boolean enabled() {
		var cfg = WaypointsClient.getConfig();
		return active() && cfg != null && cfg.hopliteEnabled && cfg.hoplitePartyManagement;
	}
	private static String self() { return Minecraft.getInstance().getUser().getName().toLowerCase(Locale.ROOT); }
	private static String selfDisplayName() { return Minecraft.getInstance().getUser().getName(); }
	private static Set<String> selfAliases() {
		return LocalPlayerIdentity.keys(Minecraft.getInstance());
	}
	public static Set<String> friends() { return Set.copyOf(FRIENDS); }
	public static List<String> partyMembers() { return enabled() && STATE.known() ? STATE.memberNames() : List.of(); }
	public static boolean partyMemberDeparted(String username) {
		return enabled() && username != null && confirmedDepartedMembers.contains(username.toLowerCase(Locale.ROOT));
	}
	public static long partyUiRevision() { return partyUiRevision; }
	public static long offlineUntil(String username) { return enabled() ? STATE.offlineUntil(username) : 0L; }
	public static boolean disconnectConfirmed(String username) {
		return enabled() && STATE.disconnectConfirmed(username);
	}
	public static void observeConnected(Map<String, Long> observations) {
		if (!enabled()) return;
		long before = STATE.offlineRevision();
		observations.forEach(STATE::observeConnected);
		if (before != STATE.offlineRevision()) partyUiRevision++;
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
		List<String> beforeNames = STATE.memberNames();
		String beforeLeader = STATE.leader();
		long beforeOffline = STATE.offlineRevision();
		STATE.acceptPartyRoster(members);
		awaitingFolderRoster = false;
		confirmedDepartedMembers.removeAll(STATE.members());
		if (STATE.members().stream().anyMatch(selfAliases()::contains)) nativeDepartureConfirmed = false;
		if (!beforeMembers.equals(STATE.members())) {
			for (String member : STATE.members()) if (!beforeMembers.contains(member)) BACKEND_ACTIONS.forgetInvite(member);
		}
		HoplitePartyDiagnostics.roster("party list", STATE, selfAliases());
		if (!beforeMembers.equals(STATE.members()) || !beforeNames.equals(STATE.memberNames())
			|| !beforeLeader.equals(STATE.leader()) || beforeOffline != STATE.offlineRevision()) partyUiRevision++;
		ROSTER_AUTHORITY.observed(System.currentTimeMillis());
		if (!STATE.leader().isEmpty() && !STATE.members().isEmpty()) linkedPartyConfirmed = true;
		if (STATE.members().isEmpty() && (linkedPartyConfirmed
			|| !HoplitePartyRosterSync.hasRecentInvite(hopliteInvited, System.currentTimeMillis(), 60_000))) {
			confirmNativeDeparture(disbandRequest != null || PartySyncService.get().snapshot().owned());
		}
		requestReconciliation();
	}
	static void partyScanFinished(boolean successful) {
		if (successful) {
			partyScanFailures = 0;
			for (var invite : hiddenPartyInvitations) verifiedPartyInvitations.add(invite.id());
			return;
		}
		if (++partyScanFailures <= 3) queuePartyCheck(switch (partyScanFailures) {
			case 1 -> 1_500L;
			case 2 -> 5_000L;
			default -> 15_000L;
		});
		else HoplitePartyDiagnostics.decision("Party roster verification stopped after three retries; waiting for a new event");
	}
	public static void menuContent(int id) { HopliteMenuScan.content(id); }
	public static void outgoingCommand(String command) {
		HopliteChatListScan.outgoingCommand();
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
		// Consume a correlated list result before a departure invalidates its scan.
		boolean listResponse = HopliteChatListScan.system(message);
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
			String eventSelf = selfAliases().contains(removedMember) ? removedMember : selfDisplayName();
			STATE.acceptSystemMessage(text, eventSelf);
			if (HoplitePartyState.confirmsLocalIdentityChange(text)) {
				confirmedPromotedLeader = "";
				awaitingFolderRoster = true;
				ROSTER_AUTHORITY.invalidate();
				HopliteChatListScan.cancelParty();
				HopliteMenuScan.cancelPartyScan();
				requestPartyCheck(750);
				partyUiRevision++;
			}
			String joinedMember = HoplitePartyState.joinedMember(text);
			if (!joinedMember.isEmpty()) {
				confirmedDepartedMembers.remove(joinedMember);
				BACKEND_ACTIONS.forgetInvite(joinedMember);
				STATE.confirmLocalLeadership(STATE.displayName(joinedMember), selfAliases(), selfDisplayName());
			}
			if (!removedMember.isEmpty()) {
				confirmedDepartedMembers.add(removedMember);
				confirmedDepartedMembers.add(PartySyncService.get().displayUsername(removedMember).toLowerCase(Locale.ROOT));
				hopliteInvited.remove(removedMember);
				BACKEND_ACTIONS.forgetInvite(removedMember);
			}
			if (STATE.members().stream().anyMatch(selfAliases()::contains)) nativeDepartureConfirmed = false;
			String promotedLeader = HoplitePartyState.promotedLeader(text);
			if (!promotedLeader.isEmpty()) {
				confirmedPromotedLeader = promotedLeader;
				confirmLinkedTransfer(promotedLeader);
			}
			if (!STATE.leader().isEmpty() && !STATE.members().isEmpty()) linkedPartyConfirmed = true;
			if (STATE.known() && STATE.members().isEmpty()) HopliteMenuScan.cancelPartyScan();
			if (STATE.known() && STATE.members().isEmpty()
				&& (HoplitePartyState.confirmsPartyEnded(text) || selfAliases().contains(removedMember))) {
				confirmNativeDeparture(disbandRequest != null || HoplitePartyState.confirmsDisband(text));
			}
			if (!before.equals(STATE.members()) || !beforeLeader.equals(STATE.leader())
				|| !beforeAcceptedInviter.equals(STATE.acceptedInviter())) {
				// A list already in flight cannot undo a newer join, departure or promotion.
				ROSTER_AUTHORITY.invalidate();
				HopliteChatListScan.cancelParty();
				if (!STATE.members().isEmpty()) requestPartyCheck(750);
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
			if (beforeOffline != STATE.offlineRevision()) PartySyncService.get().requestImmediateSync();
			if (partyStateChanged || !invitedPlayer.isEmpty() || !promotedLeader.isEmpty()
				|| !removedMember.isEmpty()) nextAction = 0;
		}
		return listResponse || HopliteMenuScan.system(text);
	}

	public static void tick(Minecraft mc) {
		Object current = active() ? mc.getConnection() : null;
		Object currentLevel = active() ? mc.level : null;
		boolean on = enabled();
		if (current != connection || on != wasEnabled) {
			connection = current; level = currentLevel; wasEnabled = on; generation++;
			STATE.reset(); FRIENDS.clear(); hopliteInvited.clear(); BACKEND_ACTIONS.clear(); HELD_INVITATION.clear(); OUTGOING_INVITATIONS.clear(); partyUiRevision++;
			confirmedDepartedMembers.clear(); nativeDepartureConfirmed = false; awaitingFolderRoster = false;
			verifiedPartyInvitations.clear();
			HoplitePartyDiagnostics.reset();
			hiddenPartyInvitations = List.of(); ROSTER_AUTHORITY.invalidate();
			pending = false; accepting = false; acceptedLeader = ""; acceptedPartyId = ""; acceptedPartyLookups = 0; linkedPartyConfirmed = false;
			confirmedPromotedLeader = "";
			partyScanFailures = 0;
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
			request.callback.accept(WaypointSharingService.Result.failure(
				"Hoplite did not confirm leaving. You remain in the Party Folder."));
		}
		if (disbandRequest != null && now >= disbandRequest.deadline) {
			DisbandRequest request = disbandRequest;
			disbandRequest = null;
			request.callback.accept(WaypointSharingService.Result.failure(
				"Hoplite did not confirm the disband. The Party Folder was kept."));
		}
		confirmObservedTransfer();
		if (transferRequest != null && !transferInFlight && transferRequest.expired(now)) {
			HopliteTransferRequest request = transferRequest;
			transferRequest = null;
			request.fail("Hoplite did not confirm the ownership transfer. The Party Folder was not transferred.");
		}
		if (disbandRequest != null) return;
		if (pending || leaveRequest != null || now < nextAction) return;
		if (!STATE.known()) return;
		var party = PartySyncService.get();
		var info = party.snapshot();
		if (STATE.members().isEmpty()) {
			if (linkedPartyConfirmed || !HoplitePartyRosterSync.hasRecentInvite(hopliteInvited, now, 60_000)) {
				confirmNativeDeparture(info.owned());
			}
			return;
		}
		if (awaitingFolderRoster || party.nativePartyCleanupPending()) return;
		String linked = linkedPartyId();
		if (!acceptedPartyId.isEmpty() && acceptedPartyId.equals(info.partyId()) && !info.localOnly()) {
			link(info.partyId()); acceptedLeader = ""; acceptedPartyId = ""; acceptedPartyLookups = 0; linked = info.partyId();
		}
		Set<String> localNames = selfAliases();
		String canonicalLeader = LocalPlayerIdentity.canonicalSelf(STATE.displayName(STATE.leader()), selfDisplayName(), localNames);
		if (info.present() && !info.localOnly() && party.onCurrentNetwork()
			&& promotionReconciled(party.displayUsername(LocalPlayerIdentity.canonicalSelf(
				confirmedPromotedLeader, self(), localNames)), party.displayUsername(canonicalLeader), info.owner())) {
			// Another participant may have completed the same transfer while our request was unavailable.
			confirmedPromotedLeader = "";
		}
		boolean confirmedTransfer = HoplitePartyRosterSync.confirmedTransferAway(
			canonicalLeader, self(), LocalPlayerIdentity.canonicalSelf(confirmedPromotedLeader, self(), localNames));
		hopliteInvited.entrySet().removeIf(entry -> now - entry.getValue() >= 60_000);
		Set<String> observedMembers = new HashSet<>(STATE.members());
		if (localNames.contains(STATE.leader())) observedMembers.addAll(hopliteInvited.keySet());
		Set<String> canonicalRoster = HoplitePartyRosterSync.canonicalRoster(observedMembers, localNames, self());
		boolean leader = localNames.contains(STATE.leader());
		if (canonicalRoster.contains(self()) && !STATE.leader().isBlank()) {
			party.ensureLocalShell(canonicalLeader,
				canonicalRoster.stream().map(name -> name.equals(self()) ? selfDisplayName() : STATE.displayName(name)).toList(), leader);
			info = party.snapshot();
		} else if (STATE.members().isEmpty()) {
			party.clearLocalShell();
			info = party.snapshot();
		}
		Set<String> memberRoster = HoplitePartyRosterSync.reconcileAcceptedAliases(canonicalRoster,
			info.owner(), info.members(), party::displayUsername);
		var account = com.wwaypoints.client.sharing.SharingAuthService.get();
		OUTGOING_INVITATIONS.selectParty(info.localOnly() ? "" : info.partyId());
		BACKEND_ACTIONS.select(HopliteBackendActions.context(info, canonicalLeader, STATE.members(),
			account.sessionToken(), account.snapshot().paid()), WaypointSharingService.get().discoveryRevision());
		if (HoplitePartyRosterSync.canAdoptParty(linked, info.partyId(), ROSTER_AUTHORITY.fresh(now))
			&& info.present() && !info.localOnly() && party.onCurrentNetwork()
			&& info.owner().equalsIgnoreCase(party.displayUsername(canonicalLeader))
			&& HoplitePartyRosterSync.containsFolderMembers(memberRoster, info.members())) {
			link(info.partyId());
			linked = info.partyId();
		}
		boolean tracked = info.present() && !info.localOnly() && info.partyId().equals(linked) && party.onCurrentNetwork();
		boolean authoritativeRoster = ROSTER_AUTHORITY.fresh(now);
		boolean recoverPausedParty = party.onCurrentNetwork() && acceptedPartyId.isEmpty()
			&& HoplitePartyRosterSync.canRecoverPausedParty(info.localOnly(), info.present(),
			info.status(), authoritativeRoster, party.displayUsername(canonicalLeader), info.owner());
		if (recoverPausedParty && !accepting && canonicalRoster.contains(self())) acceptInvitation(true);
		if (accepting) return;
		if (acceptedPartyId.isEmpty() && backendPartyCallsAvailable(info) && party.onCurrentNetwork()
			&& (linked.isBlank() || tracked)
			&& HoplitePartyRosterSync.shouldClaimCoordinatedParty(canonicalLeader, localNames,
				info.owner(), info.members(), canonicalRoster, info.canCoordinate(), authoritativeRoster)) {
			if (linked.isBlank()) link(info.partyId());
			confirmLinkedTransfer(STATE.leader());
			return;
		}
		if (acceptedPartyId.isEmpty() && tracked && backendPartyCallsAvailable(info) && !transferInFlight && (confirmedTransfer
			|| HoplitePartyRosterSync.shouldRepairFolderLeadership(party.displayUsername(canonicalLeader), localNames,
				info.owner(), info.members(), info.owned(), authoritativeRoster))) {
			confirmLinkedTransfer(STATE.leader());
			return;
		}
		if (!acceptedPartyId.isEmpty() && !acceptedPartyId.equals(info.partyId())) {
			if (!HoplitePartyRosterSync.shouldRetryAcceptedParty(acceptedLeader, acceptedPartyLookups, true)) {
				HoplitePartyDiagnostics.decision("stopped accepted folder recovery after three backend lookups");
				acceptedLeader = "";
				acceptedPartyId = "";
			} else {
				acceptedPartyLookups++;
				party.requestImmediateSync();
				nextAction = now + 3_000;
				return;
			}
		}
		if ((info.localOnly() || !info.present()) && !accepting && canonicalRoster.contains(self())) acceptInvitation(false);
		if (accepting) return;
		if ((info.localOnly() || !info.present()) && !HELD_INVITATION.holding(now)
			&& HoplitePartyRosterSync.canCreateParty(canonicalLeader, canonicalRoster, self(),
				account.snapshot().paid())) {
			if (WaypointsClient.waypointManager == null) return;
			if (!BACKEND_ACTIONS.begin("create", now)) return;
			long writeTicket = BACKEND_ACTIONS.ticket("create");
			pending = true; long epoch = generation;
			party.createManagedParty(canonicalLeader, false, result -> {
				if (epoch != generation) return;
				pending = false;
				if (result.successful()) {
					var activated = party.snapshot();
					if (!activated.localOnly() && activated.owner().equalsIgnoreCase(canonicalLeader)) {
						if (!BACKEND_ACTIONS.finished("create", writeTicket, true, false, System.currentTimeMillis(), 0)) return;
						nextAction = System.currentTimeMillis() + 1000;
						link(activated.partyId());
						HoplitePartyDiagnostics.decision("Sponsored Party Folder activated for " + STATE.leader());
					} else {
						if (!BACKEND_ACTIONS.finished("create", writeTicket, false, true, System.currentTimeMillis(), creationRetryDelay())) return;
						nextAction = System.currentTimeMillis() + creationRetryDelay();
						HoplitePartyDiagnostics.decision("Existing Party Folder belongs to a different Hoplite party");
					}
				} else {
					if (!BACKEND_ACTIONS.finished("create", writeTicket, false, true, System.currentTimeMillis(), creationRetryDelay())) return;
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
		if (!party.nativeRosterResolved()) return;
		boolean unresolvedAliases = HoplitePartyRosterSync.hasUnresolvedAliases(memberRoster, info.owner(), info.members());
		var staleMember = HoplitePartyRosterSync.staleFolderMember(memberRoster, info.owner(), info.members(),
			ROSTER_AUTHORITY.fresh(now) && !unresolvedAliases, confirmedDepartedMembers);
		String staleAction = staleMember.map(name -> "remove:" + name.toLowerCase(Locale.ROOT)).orElse("");
		if (staleMember.isPresent() && BACKEND_ACTIONS.begin(staleAction, now)) {
			String name = staleMember.get();
			long writeTicket = BACKEND_ACTIONS.ticket(staleAction);
			pending = true; long epoch = generation;
			party.removeMemberFromFolder(name, result -> {
				if (epoch != generation) return;
				pending = false;
				if (!BACKEND_ACTIONS.finished(staleAction, writeTicket, result.successful(), true, System.currentTimeMillis(), 1_000)) return;
				nextAction = System.currentTimeMillis() + 1000;
				String removalKey = removals.entrySet().stream().filter(entry -> entry.getValue().account().equalsIgnoreCase(name))
					.map(Map.Entry::getKey).findFirst().orElse(name.toLowerCase(Locale.ROOT));
				Removal removal = removals.remove(removalKey);
				if (removal != null) removal.callback.accept(result);
			});
			return;
		}
		// An offline nicknamed peer may have no current alias evidence. A name mismatch
		// alone must not replace an accepted account with a new invitation.
		if (unresolvedAliases) return;
		Set<String> unavailableInvitees = new HashSet<>(BACKEND_ACTIONS.unavailableInvitees(now));
		unavailableInvitees.addAll(OUTGOING_INVITATIONS.pendingRecipients());
		// The logical leader may still need an invitation when a paid member sponsors the folder.
		var missingMember = HoplitePartyRosterSync.missingFolderMember(memberRoster, self(), info.members(),
			Map.of(), now, 0L, unavailableInvitees);
		if (missingMember.isPresent()) {
			String name = missingMember.get();
			String action = HopliteBackendActions.inviteKey(name);
			if (!BACKEND_ACTIONS.begin(action, now)) return;
			long writeTicket = BACKEND_ACTIONS.ticket(action);
			int attempt = BACKEND_ACTIONS.count(action);
			pending = true; long epoch = generation;
			party.inviteFolderOnly(name, result -> {
				if (epoch != generation) return;
				pending = false;
				long completedAt = System.currentTimeMillis();
				long retryDelay = HoplitePartyRosterSync.invitationRetryDelay(attempt);
				if (!BACKEND_ACTIONS.finished(action, writeTicket, result.successful(), !"already_in_party".equals(result.errorCode()),
					completedAt, retryDelay)) return;
				if (!result.successful()) {
					// "Already in a party" is not a passing failure. That player
					// belongs to a different Party Folder, and nothing this client
					// does will change that, so retrying only produces load: the
					// backend logged 596 of these conflicts in half an hour, one
					// roughly every three seconds, because the roster churning
					// kept resetting the backoff above.
					//
					// Stop asking, and say why. Without this the player saw the
					// peer simply sitting there as "not connected" with no
					// explanation, while the peer's own client showed the folder
					// working, because the two were never in the same folder.
					if ("already_in_party".equals(result.errorCode())) {
						announceBlockedMember(name);
						nextAction = completedAt + 1000;
						return;
					}
				}
				// Back off this member without blocking invitations for the rest of the roster.
				nextAction = completedAt + 1000;
				if (result.successful()) requestReconciliation();
			});
			return;
		}
	}
	private static void acceptInvitation(boolean replacingCloudParty) {
		var sharing = WaypointSharingService.get();
		String confirmedOwner = HoplitePartyRosterSync.confirmedInvitationOwner(STATE.leader(), STATE.acceptedInviter());
		String ownerAccount = PartySyncService.get().displayUsername(confirmedOwner);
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
			HELD_INVITATION.clear();
			HoplitePartyDiagnostics.decision("waiting to accept folder invitation: backend invitation is absent");
			return;
		}
		Set<String> partyNames = localMemberConfirmed
			? HoplitePartyRosterSync.partyNames(STATE.members(), PartySyncService.get()::displayUsername) : Set.of();
		for (var invite : candidates) {
			if (replacingCloudParty && !invite.sender().equalsIgnoreCase(ownerAccount)) continue;
			if (!HoplitePartyRosterSync.invitationOwnerMatches(invite.sender(), ownerAccount, candidates.size(), partyNames)) {
				// It may be from this party's leader under a nickname not resolved yet. Unless this
				// player leads, give that a moment before starting a second folder for the same party.
				if (candidates.size() == 1 && !localNames.contains(confirmedOwner.toLowerCase(Locale.ROOT)))
					HELD_INVITATION.observe(invite.id(), System.currentTimeMillis());
				HoplitePartyDiagnostics.decision("waiting to accept folder invitation: its sender is not known to be in this party");
				continue;
			}
			HELD_INVITATION.clear();
			String action = "accept:" + invite.id();
			if (!BACKEND_ACTIONS.begin(action, System.currentTimeMillis())) continue;
			long writeTicket = BACKEND_ACTIONS.ticket(action);
			HoplitePartyDiagnostics.decision("accepting folder invitation from " + invite.sender());
			accepting = true; long epoch = generation; String leader = invite.sender();
			sharing.respondToInvitation(invite, true, result -> {
				if (epoch != generation) return;
				accepting = false;
				if (!BACKEND_ACTIONS.finished(action, writeTicket, result.successful(), true, System.currentTimeMillis(), 3_000)) return;
				nextAction = System.currentTimeMillis() + 3000;
				if (result.successful()) {
					HoplitePartyDiagnostics.decision("folder invitation accepted from " + leader);
					acceptedLeader = leader;
					acceptedPartyId = invite.id();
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
			OUTGOING_INVITATIONS.clear();
			return visibleInvitations(invitations);
		}
		observeOutgoingInvitations(invitations);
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
		return visibleInvitations(invitations);
	}
	private static void observeOutgoingInvitations(List<WaypointSharingService.Invitation> invitations) {
		var party = PartySyncService.get();
		var info = party.snapshot();
		OUTGOING_INVITATIONS.selectParty(info.localOnly() ? "" : info.partyId());
		Map<String, Set<String>> outgoing = new HashMap<>();
		for (var invite : invitations) if (!invite.incoming() && invite.type() == WaypointSharingService.InvitationType.PARTY) {
			outgoing.computeIfAbsent(invite.id(), ignored -> new HashSet<>()).add(invite.recipient().toLowerCase(Locale.ROOT));
		}
		if (OUTGOING_INVITATIONS.snapshot(outgoing, acceptedMembers(info), party.lastStartedReadRequest())) party.requestImmediateSync();
	}
	/** Called only when a backend Party read has supplied authoritative membership. */
	public static void backendPartyObserved(PartySyncService.Info info, long readRequest) {
		if (!enabled()) return;
		for (String username : OUTGOING_INVITATIONS.membershipObserved(info.partyId(), acceptedMembers(info), readRequest))
			BACKEND_ACTIONS.forgetInvite(username);
	}
	private static Set<String> acceptedMembers(PartySyncService.Info info) {
		Set<String> members = new HashSet<>();
		info.members().forEach(name -> members.add(name.toLowerCase(Locale.ROOT)));
		members.add(info.owner().toLowerCase(Locale.ROOT));
		return members;
	}
	static List<WaypointSharingService.Invitation> visibleInvitations(
		List<WaypointSharingService.Invitation> invitations) {
		// Party requests belong exclusively to the confirmed native-party reconciliation flow.
		return invitations.stream().filter(invite -> invite.type() != WaypointSharingService.InvitationType.PARTY).toList();
	}
	public static boolean allowsInvitationResponse(WaypointSharingService.Invitation invitation, boolean accept) {
		return allowsInvitationResponse(invitation, accept, enabled());
	}
	static boolean allowsInvitationResponse(WaypointSharingService.Invitation invitation, boolean accept, boolean managed) {
		return invitation != null && (!accept || invitation.type() != WaypointSharingService.InvitationType.PARTY || managed);
	}
	public static boolean managesLinkedParty() {
		var info = PartySyncService.get().snapshot();
		return enabled() && info.present() && (info.localOnly() || info.partyId().equals(linkedPartyId()));
	}
	public static boolean canInviteLinkedParty() {
		if (!managesLinkedParty()) return false;
		return STATE.canInvite(selfAliases());
	}

	/** Remote warp is restricted to the server-confirmed native leader. */
	public static boolean canExecutePartyWarp() {
		return com.wwaypoints.client.ServerFeaturePolicy.allowsMod()
			&& managesLinkedParty() && PartySyncService.get().snapshot().owned()
			&& selfAliases().contains(STATE.leader()) && !nativeDepartureConfirmed
			&& !transferInFlight && transferRequest == null && leaveRequest == null && disbandRequest == null;
	}

	public static void executePartyWarp() {
		var cfg = WaypointsClient.getConfig();
		if (cfg != null && cfg.hopliteAllowPartyWarp) executeOwnPartyWarp();
	}

	/** A leader's own action never enters the teammate relay or consumes its cooldown. */
	public static boolean executeOwnPartyWarp() {
		var mc = Minecraft.getInstance();
		if (canExecutePartyWarp() && mc.getConnection() != null) {
			// Deliberately no command parameter: a backend message cannot choose chat text.
			mc.getConnection().sendCommand("p warp");
			return true;
		}
		return false;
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
			BACKEND_ACTIONS.settled(HopliteBackendActions.inviteKey(target));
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
		var party = PartySyncService.get();
		String target = HoplitePartyRosterSync.nativeMember(username, STATE.members(), party::displayUsername).orElse("");
		String name = target.toLowerCase(Locale.ROOT);
		if (target.isEmpty() || selfAliases().contains(name) || removals.containsKey(name)) {
			callback.accept(WaypointSharingService.Result.failure("That member cannot be removed right now.")); return true;
		}
		String account = party.displayUsername(target);
		boolean backendMember = backendPartyCallsAvailable(info)
			&& info.members().stream().anyMatch(member -> member.equalsIgnoreCase(account));
		removals.put(name, new Removal(System.currentTimeMillis() + 10_000, backendMember, account, callback));
		Minecraft.getInstance().getConnection().sendCommand("party kick " + target);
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
		String target = HoplitePartyRosterSync.nativeMember(username, STATE.members(), PartySyncService.get()::displayUsername).orElse("");
		String key = target.toLowerCase(Locale.ROOT);
		if (!target.matches("[A-Za-z0-9_]{3,16}") || selfAliases().contains(key)
			|| !STATE.members().contains(key) || transferRequest != null || transferInFlight
			|| Minecraft.getInstance().getConnection() == null) {
			callback.accept(WaypointSharingService.Result.failure("That member cannot receive ownership right now."));
			return true;
		}
		transferRequest = new HopliteTransferRequest(key, info.partyId(), self(), generation, PartySyncService.get().leadershipContextEpoch(),
			System.currentTimeMillis() + 10_000, callback);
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
	private static void confirmNativeDeparture(boolean disband) {
		awaitingFolderRoster = false;
		if (nativeDepartureConfirmed) return;
		nativeDepartureConfirmed = true;
		LeaveRequest leaving = leaveRequest;
		DisbandRequest disbanding = disbandRequest;
		leaveRequest = null; disbandRequest = null;
		// A confirmed native departure ends this lifecycle, including queued invites
		// and callbacks which must never attach an old folder to the next party.
		generation++;
		pending = false; accepting = false; acceptedLeader = ""; acceptedPartyId = ""; acceptedPartyLookups = 0;
		linkedPartyConfirmed = false; confirmedPromotedLeader = "";
		nextAction = 0; partyCheckQueued = false;
		hopliteInvited.clear(); BACKEND_ACTIONS.clear(); HELD_INVITATION.clear(); OUTGOING_INVITATIONS.clear();
		confirmedDepartedMembers.clear();
		hiddenPartyInvitations = List.of(); verifiedPartyInvitations.clear();
		HopliteChatListScan.cancelParty();
		HopliteMenuScan.cancelPartyScan();
		failRemovals("The Hoplite party ended.");
		failLinkedTransfer("The Hoplite party ended.");
		if (!linkedPartyId().isBlank()) link("");
		PartySyncService.get().confirmNativePartyEnded(disband, result -> {
			if (leaving != null) leaving.callback.accept(result);
			if (disbanding != null) disbanding.callback.accept(result);
		});
	}
	private static void confirmLinkedTransfer(String promotedLeader) {
		if (awaitingFolderRoster) return;
		if (transferInFlight || promotedLeader == null || promotedLeader.isBlank()) return;
		var info = PartySyncService.get().snapshot();
		if (!managesLinkedParty()
			|| STATE.members().stream().noneMatch(member -> member.equalsIgnoreCase(promotedLeader))) return;
		HopliteTransferRequest request = transferRequest;
		if (request != null && !request.username.equalsIgnoreCase(promotedLeader)) {
			transferRequest = null;
			request.fail("Hoplite promoted a different member. Refreshing Party Folder ownership.");
			request = null;
		}
		if (!backendPartyCallsAvailable(info)) {
			if (request != null && transferRequest == request) {
				transferRequest = null;
				request.succeed(promotedLeader + " now leads the Hoplite party.");
			}
			nextAction = 0;
			requestReconciliation();
			return;
		}
		String action = "transfer:" + promotedLeader.toLowerCase(Locale.ROOT);
		if (!BACKEND_ACTIONS.begin(action, System.currentTimeMillis())) return;
		long writeTicket = BACKEND_ACTIONS.ticket(action);
		transferInFlight = true;
		HopliteTransferRequest matched = request;
		long epoch = generation;
		PartySyncService.get().transferFolderOwnership(PartySyncService.get().displayUsername(
			LocalPlayerIdentity.canonicalSelf(STATE.displayName(promotedLeader))), result -> {
			if (epoch != generation) return;
			transferInFlight = false;
			confirmObservedTransfer();
			boolean succeeded = result.successful() || matched != null && matched.confirmed;
			if (!BACKEND_ACTIONS.finished(action, writeTicket, succeeded, true, System.currentTimeMillis(), 10_000)) return;
			boolean awaitConfirmation = !succeeded && matched != null && transferRequest == matched
				&& "owner_required".equals(result.errorCode());
			nextAction = awaitConfirmation ? 0 : System.currentTimeMillis() + (succeeded ? 1_000 : 10_000);
			if (succeeded) confirmedPromotedLeader = "";
			if (awaitConfirmation) PartySyncService.get().requestImmediateSync();
			HoplitePartyDiagnostics.decision(succeeded
				? "Party Folder leadership transferred to " + promotedLeader
				: awaitConfirmation ? "Awaiting shared Party leadership confirmation for " + promotedLeader
				: "Party Folder leadership transfer failed for " + promotedLeader + ": " + result.error());
			if (matched != null && transferRequest == matched) {
				if (!awaitConfirmation) {
					transferRequest = null;
					if (succeeded) matched.succeed(result.value()); else matched.fail(result.error());
				}
			} else if (!succeeded) {
				Minecraft mc = Minecraft.getInstance();
				com.wwaypoints.client.compat.ClientMessageCompat.chat(mc, Component.literal(result.error()));
			}
			requestReconciliation();
		});
	}
	private static void confirmObservedTransfer() {
		HopliteTransferRequest request = transferRequest;
		if (request == null || !STATE.known() || !managesLinkedParty()) return;
		var party = PartySyncService.get();
		var info = party.snapshot();
		if (info.localOnly() || !info.active() || !party.onCurrentNetwork()) return;
		String target = party.displayUsername(LocalPlayerIdentity.canonicalSelf(STATE.displayName(request.username)));
		if (request.confirm(info.partyId(), self(), generation, party.leadershipContextEpoch(), STATE.leader(), target, info.owner())) {
			transferRequest = null;
			confirmedPromotedLeader = "";
		}
	}
	static boolean backendPartyCallsAvailable(PartySyncService.Info info) {
		return info != null && !info.localOnly() && info.active() && info.canCoordinate();
	}
	static boolean promotionReconciled(String promotedLeader, String nativeLeader, String cloudLeader) {
		return promotedLeader != null && !promotedLeader.isBlank()
			&& promotedLeader.equalsIgnoreCase(nativeLeader) && promotedLeader.equalsIgnoreCase(cloudLeader);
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
	/** Cloud disappearance prompts native verification; it is not itself a native departure. */
	public static void folderUnavailable(String partyId, String owner) {
		if (!enabled() || partyId == null || partyId.isBlank() || awaitingFolderRoster) return;
		var party = PartySyncService.get();
		var info = party.snapshot();
		if (info.present() && !info.localOnly() && !partyId.equals(info.partyId())) return;
		if (!partyId.equals(linkedPartyId()) && !partyId.equals(info.partyId())) return;
		if (!STATE.leader().isBlank() && !LocalPlayerIdentity.canonicalSelf(STATE.leader()).equalsIgnoreCase(owner)) return;
		awaitingFolderRoster = true;
		ROSTER_AUTHORITY.invalidate();
		party.clearLocalShell();
		HopliteChatListScan.cancelParty();
		partyScanFailures = 0;
		requestPartyCheck(0);
		HoplitePartyDiagnostics.decision("Party Folder ended; verifying current Hoplite roster before restoring a folder");
	}

	/**
	 * Tells the player that a party member cannot join the folder.
	 *
	 * Worth interrupting for, quietly. The symptom without it is a peer who looks
	 * online in the Hoplite party but permanently "not connected" in the folder,
	 * with the peer's own client showing everything working, and nothing anywhere
	 * explaining that the two are in different folders.
	 */
	private static void announceBlockedMember(String name) {
		HoplitePartyDiagnostics.decision(name + " is already in another Party Folder; not retrying");
		com.wwaypoints.client.screen.UiToast.post(
			"party", "Party member unavailable", name + " is already in another Party Folder, so they cannot join yours.",
			com.wwaypoints.client.screen.UiToast.Level.WARN,
			com.wwaypoints.client.screen.UiToast.Icon.PARTY, System.currentTimeMillis());
	}

	private static void requestReconciliation() {
		PartySyncService.get().requestImmediateSync();
	}
	public static boolean awaitingAcceptedParty() {
		return !acceptedLeader.isEmpty() && acceptedPartyLookups <= 3;
	}
	private static void requestPartyCheck(long delayMs) {
		partyScanFailures = 0;
		queuePartyCheck(delayMs);
	}
	private static void queuePartyCheck(long delayMs) {
		if (!enabled()) return;
		long requestedAt = System.currentTimeMillis() + Math.max(0, delayMs);
		if (!partyCheckQueued || requestedAt < partyCheckAt) partyCheckAt = requestedAt;
		partyCheckQueued = true;
	}
	private static long creationRetryDelay() {
		return BACKEND_ACTIONS.count("create") <= 1 ? 60_000L : 5 * 60_000L;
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
		HopliteTransferRequest request = transferRequest;
		transferRequest = null;
		transferInFlight = false;
		if (request != null) request.fail(message);
	}
	private static final class LeaveRequest {
		private long deadline;
		private final Consumer<WaypointSharingService.Result<String>> callback;
		private LeaveRequest(long deadline, Consumer<WaypointSharingService.Result<String>> callback) {
			this.deadline = deadline;
			this.callback = callback;
		}
	}
	private static final class DisbandRequest {
		private long deadline;
		private final Consumer<WaypointSharingService.Result<String>> callback;
		private DisbandRequest(long deadline, Consumer<WaypointSharingService.Result<String>> callback) {
			this.deadline = deadline;
			this.callback = callback;
		}
	}
	private record Removal(long deadline, boolean backendMember, String account,
		Consumer<WaypointSharingService.Result<String>> callback) { }
}
