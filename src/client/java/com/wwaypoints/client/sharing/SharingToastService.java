package com.wwaypoints.client.sharing;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

import java.util.List;

final class SharingToastService {
	//? if >=1.20.3 {
	private static final SystemToast.SystemToastId WAYPOINT_RECEIVED = new SystemToast.SystemToastId();
	private static final SystemToast.SystemToastId FOLDER_INVITATION = new SystemToast.SystemToastId();
	private static final SystemToast.SystemToastId SHARING_INVITATION = new SystemToast.SystemToastId();
	private static final SystemToast.SystemToastId PARTY_DISBANDED = new SystemToast.SystemToastId();
	//?} else {
	/*private static final SystemToast.SystemToastIds WAYPOINT_RECEIVED = SystemToast.SystemToastIds.TUTORIAL_HINT;
	private static final SystemToast.SystemToastIds FOLDER_INVITATION = SystemToast.SystemToastIds.PERIODIC_NOTIFICATION;
	private static final SystemToast.SystemToastIds SHARING_INVITATION = SystemToast.SystemToastIds.PERIODIC_NOTIFICATION;
	private static final SystemToast.SystemToastIds PARTY_DISBANDED = SystemToast.SystemToastIds.PERIODIC_NOTIFICATION;
	*///?}

	private SharingToastService() {
	}

	static void waypointReceived(String sender) {
		show(WAYPOINT_RECEIVED, "Waypoint received", sender + " has sent you a waypoint.");
	}

	static void folderInvited(String owner) {
		show(FOLDER_INVITATION, "Shared folder invitation", owner + " has invited you to a shared folder.");
	}

	static void folderLimitReached() {
		show(FOLDER_INVITATION, "Shared folder not synced", SharedFolderItemLimits.ERROR);
	}

	static void folderSyncPaused() {
		show(FOLDER_INVITATION, "Shared folder sync paused", "Local edits were kept. Export a copy before rejoining this folder.");
	}

	static void partyDisbanded(String owner) {
		show(PARTY_DISBANDED, "Party disbanded", owner + " has disbanded the party.");
	}

	static void invitationsReceived(List<WaypointSharingService.Invitation> invitations) {
		if (invitations == null || invitations.isEmpty()) return;
		if (invitations.size() > 1) {
			show(SHARING_INVITATION, "New sharing invitations", invitations.size() + " requests are waiting in Waypoints.");
			return;
		}
		WaypointSharingService.Invitation invitation = invitations.get(0);
		String sender = invitation.sender() == null || invitation.sender().isBlank() ? "Someone" : invitation.sender();
		String message = switch (invitation.type()) {
			case WAYPOINTS -> sender + " sent you waypoints.";
			case SHARED_FOLDER -> sender + " invited you to a shared folder.";
			case PARTY -> sender + " invited you to a Waypoints party.";
		};
		show(SHARING_INVITATION, "New sharing invitation", message);
	}

	private static void show(
		//? if >=1.20.3
		SystemToast.SystemToastId id,
		//? if <1.20.3
		//SystemToast.SystemToastIds id,
		String title,
		String message
	) {
		Minecraft client = Minecraft.getInstance();
		if (client == null) return;
		//? if >=1.21.2
		SystemToast.add(client.getToastManager(), id, Component.literal(title), Component.literal(message));
		//? if <1.21.2
		//SystemToast.add(client.getToasts(), id, Component.literal(title), Component.literal(message));
	}
}
