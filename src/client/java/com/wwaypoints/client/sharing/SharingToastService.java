package com.wwaypoints.client.sharing;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

final class SharingToastService {
	private static final SystemToast.SystemToastId WAYPOINT_RECEIVED = new SystemToast.SystemToastId();
	private static final SystemToast.SystemToastId FOLDER_INVITATION = new SystemToast.SystemToastId();

	private SharingToastService() {
	}

	static void waypointReceived(String sender) {
		show(WAYPOINT_RECEIVED, "Waypoint received", sender + " has sent you a waypoint.");
	}

	static void folderInvited(String owner) {
		show(FOLDER_INVITATION, "Shared folder invitation", owner + " has invited you to a shared folder.");
	}

	private static void show(SystemToast.SystemToastId id, String title, String message) {
		Minecraft client = Minecraft.getInstance();
		if (client == null) return;
		SystemToast.add(client.getToastManager(), id, Component.literal(title), Component.literal(message));
	}
}
