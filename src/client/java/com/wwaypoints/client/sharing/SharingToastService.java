package com.wwaypoints.client.sharing;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

final class SharingToastService {
	//? if >=1.20.3 {
	private static final SystemToast.SystemToastId WAYPOINT_RECEIVED = new SystemToast.SystemToastId();
	private static final SystemToast.SystemToastId FOLDER_INVITATION = new SystemToast.SystemToastId();
	//?} else {
	/*private static final SystemToast.SystemToastIds WAYPOINT_RECEIVED = SystemToast.SystemToastIds.TUTORIAL_HINT;
	private static final SystemToast.SystemToastIds FOLDER_INVITATION = SystemToast.SystemToastIds.PERIODIC_NOTIFICATION;
	*///?}

	private SharingToastService() {
	}

	static void waypointReceived(String sender) {
		show(WAYPOINT_RECEIVED, "Waypoint received", sender + " has sent you a waypoint.");
	}

	static void folderInvited(String owner) {
		show(FOLDER_INVITATION, "Shared folder invitation", owner + " has invited you to a shared folder.");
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
		//SystemToast.add(client.getToastManager(), id, Component.literal(title), Component.literal(message));
		//? if <1.21.2
		SystemToast.add(client.getToasts(), id, Component.literal(title), Component.literal(message));
	}
}
