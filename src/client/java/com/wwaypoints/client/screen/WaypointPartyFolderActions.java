package com.wwaypoints.client.screen;


import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Routes shared-folder and party removal through their owner/member lifecycles. */
final class WaypointPartyFolderActions {
	static final Identifier DISBAND_ICON = CompatId.of("wwaypoints", "textures/gui/icons/disband16.png");
	private static String pendingPartyId;
	private static String pendingSharedFolderId;

	private WaypointPartyFolderActions() { }

	static boolean isPartyFolder(Waypoint folder, PartySyncService.Info party) {
		return folder != null && folder.getType() == Waypoint.Type.FOLDER && party.present()
			&& folder.getId().equals(party.localFolderId());
	}

	static String actionLabel(Waypoint folder, PartySyncService.Info party) {
		return isPartyFolder(folder, party) ? (party.owned() ? "Disband" : "Leave") : "Delete";
	}

	static String sharedActionLabel(WaypointSharingService.SharedFolderInfo shared) {
		return shared == null ? "Delete" : shared.owned() ? "Stop Sharing" : "Leave";
	}

	/** Only the shared folder itself is stopped or left. A waypoint or subfolder inside it is deleted. */
	static WaypointSharingService.SharedFolderInfo sharedFolderToEnd(
		List<Waypoint> targets, Function<Waypoint, WaypointSharingService.SharedFolderInfo> lookup) {
		return targets.size() == 1 && targets.get(0).getType() == Waypoint.Type.FOLDER ? lookup.apply(targets.get(0)) : null;
	}

	static void updateButton(WaypointListScreen screen) {
		if (!(screen.deleteButton instanceof UiButton button)) return;
		var party = PartySyncService.get().snapshot();
		List<Waypoint> targets = WaypointListScreenActions.deleteTargets(screen);
		var shared = sharedFolderToEnd(targets, WaypointSharingService.get()::sharedFolderFor);
		boolean sharedFolder = shared != null;
		boolean partyFolder = targets.size() == 1 && isPartyFolder(targets.get(0), party);
		button.withSharingGate(sharedFolder || partyFolder);
		button.setMessage(Component.literal(partyFolder ? actionLabel(targets.get(0), party) : sharedActionLabel(shared)));
		button.withLeadingIcon((partyFolder || sharedFolder) ? DISBAND_ICON : PresetLibraryScreen.DELETE_ICON);
		if (sharedFolder) button.active = !shared.remoteId().equals(pendingSharedFolderId);
		if (partyFolder) button.active = !party.partyId().equals(pendingPartyId);
		if ((sharedFolder || partyFolder) && com.wwaypoints.client.sharing.SharingAvailability.blocked()) button.active = false;
	}

	static boolean handleDeletion(WaypointListScreen screen, List<Waypoint> selection) {
		if (handleSharedFolderLifecycle(screen, selection)) return true;
		var party = PartySyncService.get().snapshot();
		if (!party.present() || selection == null || selection.isEmpty()) return false;
		var expanded = WaypointListDeleteActions.expandSelectionForDeletion(selection);
		if (expanded.stream().noneMatch(folder -> isPartyFolder(folder, party))) return false;
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) {
			screen.showStatusToast(com.wwaypoints.client.sharing.SharingAvailability.hint());
			return true;
		}
		if (selection.size() != 1 || !isPartyFolder(selection.get(0), party)) {
			screen.showStatusToast("Select the party folder by itself to " + (party.owned() ? "disband" : "leave") + " it.");
			return true;
		}
		if (party.partyId().equals(pendingPartyId)) return true;
		String action = party.owned() ? "Disband" : "Leave";
		ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen,
			Component.literal(action + " Party?"),
			Component.literal(party.owned()
				? "This removes the party and its temporary waypoints for everyone. Members will be notified."
				: "You will leave the party and lose its temporary waypoints."),
			confirmed -> {
				if (!confirmed || com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
				var service = PartySyncService.get();
				if (!party.partyId().equals(service.snapshot().partyId())) {
					screen.showStatusToast("The party changed. Reopen its folder to try again.");
					return;
				}
				pendingPartyId = party.partyId();
				screen.updateActionButtons();
				Consumer<WaypointSharingService.Result<String>> done = result -> {
					pendingPartyId = null;
					screen.showStatusToast(result.successful() ? result.value() : result.error());
					if (result.successful()) leaveEditor(screen, party.localFolderId());
					screen.requestRefresh();
					screen.updateActionButtons();
				};
				if (party.owned()) service.disband(done);
				else service.leave(done);
			}, Component.literal(action + " Party"), Component.literal("Cancel")));
		return true;
	}

	/** The reply can arrive after the player has moved on, so only a folder still being shown is closed. */
	private static void leaveEditor(WaypointListScreen screen, String folderId) {
		if (showsFolder(screen.selected, folderId)) screen.enterCreateMode(true);
	}

	static boolean showsFolder(Waypoint selected, String folderId) {
		return selected != null && selected.getId().equals(folderId);
	}

	private static boolean handleSharedFolderLifecycle(WaypointListScreen screen, List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) return false;
		var sharing = WaypointSharingService.get();
		var sharedFolder = selection.stream()
			.filter(waypoint -> waypoint != null && waypoint.getType() == Waypoint.Type.FOLDER)
			.map(sharing::sharedFolderFor)
			.filter(java.util.Objects::nonNull)
			.findFirst().orElse(null);
		if (sharedFolder == null) return false;
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) {
			screen.showStatusToast(com.wwaypoints.client.sharing.SharingAvailability.hint());
			return true;
		}
		if (sharedFolder.remoteId().equals(pendingSharedFolderId)) return true;
		String action = sharedFolder.owned() ? "stop sharing" : "leave it";
		if (selection.size() != 1 || !selection.get(0).getId().equals(sharedFolder.localFolderId())) {
			screen.showStatusToast("Select the shared folder by itself to " + action + ".");
			return true;
		}
		if (sharedFolder.owned()) {
			WaypointShareScreen.confirmStopSharing(screen, selection.get(0), () -> {
				leaveEditor(screen, sharedFolder.localFolderId());
				screen.requestRefresh();
				screen.updateActionButtons();
			});
			return true;
		}
		ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen, Component.literal("Leave Shared Folder?"),
			Component.literal("You will stop receiving updates. Your current copy will become a local folder."), confirmed -> {
				if (!confirmed || com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
				pendingSharedFolderId = sharedFolder.remoteId();
				screen.updateActionButtons();
				sharing.leaveFolder(sharedFolder, result -> {
					pendingSharedFolderId = null;
					screen.showStatusToast(result.successful() ? result.value() : result.error());
					if (result.successful()) leaveEditor(screen, sharedFolder.localFolderId());
					screen.requestRefresh();
				});
			}, Component.literal("Leave"), Component.literal("Cancel")));
		return true;
	}

}
