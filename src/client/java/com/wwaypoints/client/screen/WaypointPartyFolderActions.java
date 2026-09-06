package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Consumer;

/** Routes shared-folder and party removal through their owner/member lifecycles. */
final class WaypointPartyFolderActions {
	static final ResourceLocation DISBAND_ICON = CompatId.of("wwaypoints", "textures/gui/icons/disband16.png");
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

	static void updateButton(WaypointListScreen screen) {
		if (!(screen.deleteButton instanceof UiButton button)) return;
		var party = PartySyncService.get().snapshot();
		var shared = WaypointSharingService.get().sharedFolderFor(screen.selected);
		boolean sharedMember = !screen.isBulkEditActive() && shared != null && !shared.owned();
		boolean partyFolder = !screen.isBulkEditActive() && isPartyFolder(screen.selected, party);
		button.setMessage(Component.literal(partyFolder ? actionLabel(screen.selected, party) : sharedMember ? "Leave" : "Delete"));
		button.withLeadingIcon((partyFolder || sharedMember) ? DISBAND_ICON : PresetLibraryScreen.DELETE_ICON);
		if (sharedMember) button.active = !shared.remoteId().equals(pendingSharedFolderId);
		if (partyFolder) button.active = !party.partyId().equals(pendingPartyId);
	}

	static boolean handleDeletion(WaypointListScreen screen, List<Waypoint> selection) {
		if (handleSharedLeave(screen, selection)) return true;
		var party = PartySyncService.get().snapshot();
		if (!party.present() || selection == null || selection.isEmpty()) return false;
		var expanded = WaypointListDeleteActions.expandSelectionForDeletion(selection);
		if (expanded.stream().noneMatch(folder -> isPartyFolder(folder, party))) return false;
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
				if (!confirmed) return;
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
					if (result.successful()) screen.enterCreateMode(true);
					screen.requestRefresh();
					screen.updateActionButtons();
				};
				if (party.owned()) service.disband(done);
				else service.leave(done);
			}, Component.literal(action + " Party"), Component.literal("Cancel")));
		return true;
	}
	private static boolean handleSharedLeave(WaypointListScreen screen, List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) return false;
		var sharing = WaypointSharingService.get();
		var memberFolder = WaypointListDeleteActions.expandSelectionForDeletion(selection).stream()
			.map(sharing::sharedFolderFor).filter(info -> info != null && !info.owned()).findFirst().orElse(null);
		if (memberFolder == null) return false;
		if (memberFolder.remoteId().equals(pendingSharedFolderId)) return true;
		if (selection.size() != 1 || !selection.get(0).getId().equals(memberFolder.localFolderId())) {
			screen.showStatusToast("Select the shared folder by itself to leave it.");
			return true;
		}
		ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen, Component.literal("Leave Shared Folder?"),
			Component.literal("You will stop receiving updates. Your current copy will become a local folder."), confirmed -> {
				if (!confirmed) return;
				pendingSharedFolderId = memberFolder.remoteId();
				screen.updateActionButtons();
				sharing.leaveFolder(memberFolder, result -> {
					pendingSharedFolderId = null;
					screen.showStatusToast(result.successful() ? result.value() : result.error());
					if (result.successful()) screen.enterCreateMode(true);
					screen.requestRefresh();
				});
			}, Component.literal("Leave"), Component.literal("Cancel")));
		return true;
	}

}
