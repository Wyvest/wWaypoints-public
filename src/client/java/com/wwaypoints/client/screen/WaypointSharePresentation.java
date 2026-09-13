package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;

import java.util.List;

/** Pure labels for one-time waypoint sending and local-folder conversion. */
final class WaypointSharePresentation {
	private WaypointSharePresentation() {
	}

	static boolean singleFolder(List<Waypoint> selection) {
		return selection != null && selection.size() == 1 && selection.get(0) != null
			&& selection.get(0).getType() == Waypoint.Type.FOLDER;
	}

	static String title(List<Waypoint> selection, boolean draftFolder, boolean managingSharedFolder) {
		if (selection == null || selection.size() != 1) return "Send Waypoints";
		Waypoint waypoint = selection.get(0);
		if (waypoint == null) return "Send Waypoint";
		if (managingSharedFolder) {
			String name = waypoint.getName();
			return "Manage " + (name == null || name.isBlank() ? "Shared Folder" : name.trim());
		}
		if (draftFolder) return "Share Folder";
		return waypoint.getType() == Waypoint.Type.FOLDER ? "Send Folder" : "Send Waypoint";
	}

	static String sendButtonLabel(boolean loading, int recipientCount) {
		if (loading) return "Sending…";
		return recipientCount > 1 ? "Send to " + recipientCount : "Send";
	}

	static String sentNotice(boolean folder, int recipientCount) {
		if (recipientCount > 1) return "Sent to " + recipientCount + " players.";
		return folder ? "Folder sent." : "Waypoint sent.";
	}
}
