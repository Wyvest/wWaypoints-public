package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;

import java.util.List;

final class WaypointBulkEditModel {
	private WaypointBulkEditModel() {
	}

	static EditCollection classifyCollection(List<Waypoint> selection) {
		if (selection == null || selection.size() <= 1) {
			return null;
		}
		boolean allWaypoints = true;
		boolean allGroups = true;
		boolean allFolders = true;
		for (Waypoint waypoint : selection) {
			if (waypoint == null) {
				return null;
			}
			Waypoint.Type type = waypoint.getType();
			if (type != Waypoint.Type.NORMAL && type != Waypoint.Type.CLUMP) {
				allWaypoints = false;
			}
			if (type != Waypoint.Type.GROUP) {
				allGroups = false;
			}
			if (type != Waypoint.Type.FOLDER) {
				allFolders = false;
			}
		}
		if (allWaypoints) {
			return EditCollection.WAYPOINTS;
		}
		if (allGroups) {
			return EditCollection.GROUPS;
		}
		if (allFolders) {
			return EditCollection.FOLDERS;
		}
		return EditCollection.MIXED;
	}

	static BulkEditProfile profile(List<Waypoint> selection) {
		return selection == null || selection.isEmpty() ? null : BulkEditProfile.from(selection);
	}

	static boolean supportsLabels(BulkEditProfile profile) {
		return profile != null && profile.supportsLabels();
	}

	static boolean supportsBlocks(BulkEditProfile profile) {
		return profile != null && profile.supportsBlocks();
	}

	static boolean wideLabelEditorActive(BulkEditProfile profile) {
		return profile != null && profile.supportsLabels() && !profile.supportsBlocks();
	}

	static boolean commonFieldsEditorActive(BulkEditProfile profile) {
		return profile != null && !profile.supportsLabels() && !profile.supportsBlocks();
	}

	static boolean allType(List<Waypoint> selection, Waypoint.Type type) {
		if (selection == null || selection.isEmpty()) {
			return false;
		}
		for (Waypoint waypoint : selection) {
			if (waypoint == null || waypoint.getType() != type) {
				return false;
			}
		}
		return true;
	}
}







