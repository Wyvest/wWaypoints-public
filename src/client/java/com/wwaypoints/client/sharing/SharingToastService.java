package com.wwaypoints.client.sharing;

import com.wwaypoints.client.screen.UiToast;

import java.util.List;

final class SharingToastService {
	private SharingToastService() {
	}

	static void acceptedWaypointsArrived(String sender) {
		show("accepted-waypoints", UiToast.Icon.INVITATION, UiToast.Level.GOOD, "Waypoints added",
			"The waypoints you accepted from " + (sender == null || sender.isBlank() ? "a player" : sender) + " are here now.");
	}

	static void folderInvited(String owner) {
		show("invitations", UiToast.Icon.INVITATION, UiToast.Level.GOOD, "Shared folder invitation", owner + " has invited you to a shared folder.");
	}

	static void folderLimitReached() {
		show("folder-sync", UiToast.Icon.FOLDER, UiToast.Level.WARN, "Shared folder not synced", SharedFolderItemLimits.ERROR);
	}

	static void folderSyncPaused() {
		show("folder-sync", UiToast.Icon.FOLDER, UiToast.Level.WARN, "Shared folder sync paused", "Local edits were kept. Export a copy before rejoining this folder.");
	}

	static void folderCopyKept(String name) {
		show("folder-sync", UiToast.Icon.FOLDER, UiToast.Level.GOOD, "Your own copy was kept", "It is now called \"" + name + "\".");
	}

	static void partyDisbanded(String owner) {
		show("party", UiToast.Icon.PARTY, UiToast.Level.WARN, "Party disbanded", owner + " has disbanded the party.");
	}

	static void invitationsReceived(List<WaypointSharingService.Invitation> invitations) {
		if (invitations == null || invitations.isEmpty()) return;
		if (invitations.size() > 1) {
			show("invitations", UiToast.Icon.INVITATION, UiToast.Level.GOOD, "New sharing invitations", invitations.size() + " requests are waiting in Waypoints.");
			return;
		}
		WaypointSharingService.Invitation invitation = invitations.get(0);
		String sender = invitation.sender() == null || invitation.sender().isBlank() ? "Someone" : invitation.sender();
		String message = switch (invitation.type()) {
			case WAYPOINTS -> sender + " sent you waypoints.";
			case SHARED_FOLDER -> sender + " invited you to a shared folder.";
			case PARTY -> sender + " invited you to a Waypoints party.";
		};
		show("invitations", UiToast.Icon.INVITATION, UiToast.Level.GOOD, "New sharing invitation", message);
	}

	private static void show(String topic, UiToast.Icon icon, UiToast.Level level, String title, String message) {
		UiToast.post(topic, title, message, level, icon, System.currentTimeMillis());
	}
}
