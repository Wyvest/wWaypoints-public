package com.wwaypoints.client.screen;

final class MultiDropTarget {
	final String groupId;
	final String folderId;
	final String topId;
	final boolean forceRoot;

	MultiDropTarget(String groupId, String folderId, String topId, boolean forceRoot) {
		this.groupId = groupId;
		this.folderId = folderId;
		this.topId = topId;
		this.forceRoot = forceRoot;
	}
}
