package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;

import java.util.List;

final class BulkEditProfile {
	private boolean hasNormal;
	private boolean hasClump;
	private boolean hasGroup;
	private boolean hasFolder;

	static BulkEditProfile from(List<Waypoint> selection) {
		BulkEditProfile profile = new BulkEditProfile();
		if (selection != null) {
			for (Waypoint waypoint : selection) {
				if (waypoint == null) {
					continue;
				}
				switch (waypoint.getType()) {
					case CLUMP -> profile.hasClump = true;
					case GROUP -> profile.hasGroup = true;
					case FOLDER -> profile.hasFolder = true;
					default -> profile.hasNormal = true;
				}
			}
		}
		return profile;
	}

	boolean supportsLabels() {
		return !hasFolder && (hasNormal || hasClump || hasGroup);
	}

	boolean supportsBlocks() {
		return !hasFolder && !hasGroup && (hasNormal || hasClump);
	}
}
