package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;

final class SingleDropContext {
	final ListEntry dragged;
	final ListEntry target;
	final Waypoint draggedWaypoint;
	final Waypoint targetWaypoint;
	final String draggedGroupId;
	final String draggedFolderId;
	final String targetGroupId;
	final String targetFolderId;
	final String targetTopId;
	final boolean forceRoot;
	final boolean moveInto;

	SingleDropContext(
		ListEntry dragged,
		ListEntry target,
		Waypoint draggedWaypoint,
		Waypoint targetWaypoint,
		String draggedGroupId,
		String draggedFolderId,
		String targetGroupId,
		String targetFolderId,
		String targetTopId,
		boolean forceRoot,
		boolean moveInto
	) {
		this.dragged = dragged;
		this.target = target;
		this.draggedWaypoint = draggedWaypoint;
		this.targetWaypoint = targetWaypoint;
		this.draggedGroupId = draggedGroupId;
		this.draggedFolderId = draggedFolderId;
		this.targetGroupId = targetGroupId;
		this.targetFolderId = targetFolderId;
		this.targetTopId = targetTopId;
		this.forceRoot = forceRoot;
		this.moveInto = moveInto;
	}
}
