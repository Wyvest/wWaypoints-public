package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;

final class ListEntry {
	final Waypoint waypoint;
	final String groupId;
	final String folderId;
	final int indent;
	final boolean groupHeader;
	final boolean folderHeader;

	ListEntry(Waypoint waypoint, String groupId, String folderId, int indent, boolean groupHeader, boolean folderHeader) {
		this.waypoint = waypoint;
		this.groupId = groupId;
		this.folderId = folderId;
		this.indent = indent;
		this.groupHeader = groupHeader;
		this.folderHeader = folderHeader;
	}
}
