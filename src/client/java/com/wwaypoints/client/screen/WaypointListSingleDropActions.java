package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointMenuNavigation;

final class WaypointListSingleDropActions {
	private WaypointListSingleDropActions() {
	}

	static boolean handleDrop(WaypointListScreen screen, ListEntry dragged, ListEntry target, boolean dropAfter, double mouseX, boolean allowMoveInto) {
		if (dragged == null || target == null) {
			return false;
		}
		String permissionReason = WaypointListDropController.sharedFolderPermissionReason(screen, target);
		if (permissionReason != null) {
			screen.showStatusToast(permissionReason);
			return false;
		}
		if (dragged.waypoint.getId().equals(target.waypoint.getId())) {
			return false;
		}
		SingleDropContext context = resolveSingleDropContext(screen, dragged, target, mouseX, allowMoveInto);
		if (!validateDeathFolderDrop(screen, context)) {
			return false;
		}
		UndoState before = screen.captureUndoState();
		boolean changed = applySingleDrop(screen, context, dropAfter);
		if (changed) {
			finishSuccessfulDrop(screen, before);
		}
		return changed;
	}

	static SingleDropContext resolveSingleDropContext(
		WaypointListScreen screen,
		ListEntry dragged,
		ListEntry target,
		double mouseX,
		boolean allowMoveInto
	) {
		Waypoint draggedWaypoint = dragged.waypoint;
		Waypoint targetWaypoint = target.waypoint;
		String draggedGroupId = WaypointsClient.waypointManager.getGroupIdForWaypoint(draggedWaypoint.getId());
		String draggedFolderId = WaypointsClient.waypointManager.getFolderIdForWaypoint(draggedWaypoint.getId());
		String targetGroupId = target.groupId;
		String targetFolderId = target.folderId;
		if (!allowMoveInto) {
			WaypointMenuNavigation.State n = screen.nav();
			String activeGroupId = n != null && n.activeType() == WaypointMenuNavigation.ScopeType.GROUP ? n.activeId() : null;
			String activeFolderId = n != null && n.activeType() == WaypointMenuNavigation.ScopeType.FOLDER ? n.activeId() : null;
			targetGroupId = dropTargetContainerId(target.groupHeader, targetWaypoint.getId(), targetGroupId, activeGroupId);
			targetFolderId = target.folderHeader && targetWaypoint.getType() == Waypoint.Type.FOLDER
				? WaypointsClient.waypointManager.getFolderIdForWaypoint(targetWaypoint.getId())
				: dropTargetContainerId(false, targetWaypoint.getId(), targetFolderId, activeFolderId);
		}
		boolean forceRoot = screen.isDragOutOfContainer(mouseX, dragged.indent, draggedGroupId != null || draggedFolderId != null);
		String targetTopId = targetFolderId != null ? targetFolderId : (targetGroupId != null ? targetGroupId : targetWaypoint.getId());
		if (forceRoot) {
			targetGroupId = null;
			targetFolderId = null;
		}
		return new SingleDropContext(
			dragged,
			target,
			draggedWaypoint,
			targetWaypoint,
			draggedGroupId,
			draggedFolderId,
			targetGroupId,
			targetFolderId,
			targetTopId,
			forceRoot,
			allowMoveInto && target.folderHeader
		);
	}

	static String dropTargetContainerId(boolean header, String targetId, String containerId, String activeId) {
		String candidate = header ? targetId : containerId;
		return candidate != null && candidate.equals(activeId) ? candidate : null;
	}

	static boolean validateDeathFolderDrop(WaypointListScreen screen, SingleDropContext context) {
		boolean draggedInDeathsFolder = context.draggedFolderId != null && screen.isDeathsFolderId(context.draggedFolderId);
		boolean targetIsDeathsFolder = context.targetFolderId != null && screen.isDeathsFolderId(context.targetFolderId);
		if (context.draggedWaypoint.isDeathWaypoint()) {
			if (!draggedInDeathsFolder || !targetIsDeathsFolder || context.targetGroupId != null) {
				screen.showStatusToast("Death waypoints stay in the Deaths folder.");
				return false;
			}
		} else if (targetIsDeathsFolder) {
			screen.showStatusToast("The Deaths folder is separate.");
			return false;
		}
		return true;
	}

	static boolean applySingleDrop(WaypointListScreen screen, SingleDropContext context, boolean dropAfter) {
		if (context.draggedWaypoint.getType() == Waypoint.Type.FOLDER) {
			if (context.moveInto && context.targetFolderId != null) return dropIntoFolder(screen, context, dropAfter);
			return reorderDroppedFolder(context, dropAfter);
		}
		if (context.targetFolderId != null && context.draggedWaypoint.getType() == Waypoint.Type.GROUP) {
			return dropGroupIntoFolder(screen, context, dropAfter);
		}
		if (context.targetGroupId != null) {
			return dropIntoGroup(context, dropAfter);
		}
		if (context.targetFolderId != null) {
			return dropIntoFolder(screen, context, dropAfter);
		}
		return dropAtRoot(context, dropAfter);
	}

	static boolean reorderDroppedFolder(SingleDropContext context, boolean dropAfter) {
		String anchorId = context.targetWaypoint.getId();
		if (context.draggedWaypoint.getId().equals(anchorId)) {
			return false;
		}
		if (context.targetFolderId != null) {
			boolean changed = false;
			if (!context.targetFolderId.equals(context.draggedFolderId)) {
				Waypoint parent = WaypointsClient.waypointManager.getById(context.targetFolderId);
				if (parent == null || !WaypointsClient.waypointManager.addMemberToFolder(parent, context.draggedWaypoint)) return false;
				changed = true;
			}
			return (dropAfter
				? WaypointsClient.waypointManager.moveFolderMemberAfter(context.targetFolderId, context.draggedWaypoint.getId(), anchorId)
				: WaypointsClient.waypointManager.moveFolderMemberBefore(context.targetFolderId, context.draggedWaypoint.getId(), anchorId)) || changed;
		}
		if (context.draggedFolderId != null) WaypointsClient.waypointManager.removeWaypointFromFolder(context.draggedWaypoint.getId());
		return dropAfter
			? WaypointsClient.waypointManager.moveWaypointAfter(context.draggedWaypoint.getId(), anchorId)
			: WaypointsClient.waypointManager.moveWaypointBefore(context.draggedWaypoint.getId(), anchorId);
	}

	static boolean dropGroupIntoFolder(WaypointListScreen screen, SingleDropContext context, boolean dropAfter) {
		Waypoint targetFolder = WaypointsClient.waypointManager.getById(context.targetFolderId);
			if (targetFolder == null || targetFolder.getType() != Waypoint.Type.FOLDER) {
				return false;
			}
		String anchorId = context.targetGroupId != null
			? context.targetGroupId
			: (context.target.folderHeader ? null : context.targetWaypoint.getId());
		if (context.draggedFolderId != null && context.draggedFolderId.equals(context.targetFolderId)) {
				if (anchorId != null) {
				return dropAfter
					? WaypointsClient.waypointManager.moveFolderMemberAfter(context.targetFolderId, context.draggedWaypoint.getId(), anchorId)
					: WaypointsClient.waypointManager.moveFolderMemberBefore(context.targetFolderId, context.draggedWaypoint.getId(), anchorId);
				}
			return false;
		}
		boolean changed = detachDroppedWaypoint(context);
		boolean added = WaypointsClient.waypointManager.addMemberToFolder(targetFolder, context.draggedWaypoint);
		changed |= added;
		if (added && anchorId != null) {
			if (dropAfter) {
				WaypointsClient.waypointManager.moveFolderMemberAfter(context.targetFolderId, context.draggedWaypoint.getId(), anchorId);
			} else {
				WaypointsClient.waypointManager.moveFolderMemberBefore(context.targetFolderId, context.draggedWaypoint.getId(), anchorId);
			}
		}
		return changed;
	}

	static boolean dropIntoGroup(SingleDropContext context, boolean dropAfter) {
		Waypoint targetGroup = WaypointsClient.waypointManager.getById(context.targetGroupId);
			if (targetGroup == null || targetGroup.getType() != Waypoint.Type.GROUP) {
				return false;
			}
		if (context.draggedWaypoint.getType() == Waypoint.Type.GROUP) {
			boolean changed = false;
			if (context.targetFolderId == null && context.draggedFolderId != null) {
				WaypointsClient.waypointManager.removeWaypointFromFolder(context.draggedWaypoint.getId());
				changed = true;
			}
			String anchorId = context.targetFolderId != null
				? context.targetFolderId
				: (context.target.groupHeader ? context.targetWaypoint.getId() : context.targetGroupId);
			if (!context.draggedWaypoint.getId().equals(anchorId)) {
				changed |= dropAfter
					? WaypointsClient.waypointManager.moveWaypointAfter(context.draggedWaypoint.getId(), anchorId)
					: WaypointsClient.waypointManager.moveWaypointBefore(context.draggedWaypoint.getId(), anchorId);
			}
			return changed;
		}
		if (context.draggedGroupId != null && context.draggedGroupId.equals(context.targetGroupId)) {
			if (context.target.groupHeader) {
				return false;
			}
			return dropAfter
				? WaypointsClient.waypointManager.moveGroupMemberAfter(context.targetGroupId, context.draggedWaypoint.getId(), context.targetWaypoint.getId())
				: WaypointsClient.waypointManager.moveGroupMemberBefore(context.targetGroupId, context.draggedWaypoint.getId(), context.targetWaypoint.getId());
		}
		boolean changed = WaypointsClient.waypointManager.addMemberToGroup(targetGroup, context.draggedWaypoint);
		if (changed && !context.target.groupHeader) {
			if (dropAfter) {
				WaypointsClient.waypointManager.moveGroupMemberAfter(context.targetGroupId, context.draggedWaypoint.getId(), context.targetWaypoint.getId());
			} else {
				WaypointsClient.waypointManager.moveGroupMemberBefore(context.targetGroupId, context.draggedWaypoint.getId(), context.targetWaypoint.getId());
			}
		}
		return changed;
	}

	static boolean dropIntoFolder(WaypointListScreen screen, SingleDropContext context, boolean dropAfter) {
		Waypoint targetFolder = WaypointsClient.waypointManager.getById(context.targetFolderId);
		if (targetFolder == null || targetFolder.getType() != Waypoint.Type.FOLDER) {
			return false;
		}
		if (context.draggedFolderId != null && context.draggedFolderId.equals(context.targetFolderId)) {
			if (context.target.folderHeader) {
				return false;
			}
			return dropAfter
				? WaypointsClient.waypointManager.moveFolderMemberAfter(context.targetFolderId, context.draggedWaypoint.getId(), context.targetWaypoint.getId())
				: WaypointsClient.waypointManager.moveFolderMemberBefore(context.targetFolderId, context.draggedWaypoint.getId(), context.targetWaypoint.getId());
		}
		boolean changed = context.draggedWaypoint.getType() == Waypoint.Type.FOLDER ? false : detachDroppedWaypoint(context);
		boolean added = WaypointsClient.waypointManager.addMemberToFolder(targetFolder, context.draggedWaypoint);
		changed |= added;
		if (added && !context.target.folderHeader) {
			if (dropAfter) {
				WaypointsClient.waypointManager.moveFolderMemberAfter(context.targetFolderId, context.draggedWaypoint.getId(), context.targetWaypoint.getId());
			} else {
				WaypointsClient.waypointManager.moveFolderMemberBefore(context.targetFolderId, context.draggedWaypoint.getId(), context.targetWaypoint.getId());
			}
		}
		return changed;
	}

	static boolean dropAtRoot(SingleDropContext context, boolean dropAfter) {
		boolean changed = detachDroppedWaypoint(context);
		String anchorId = context.forceRoot ? context.targetTopId : context.targetWaypoint.getId();
		changed |= dropAfter
			? WaypointsClient.waypointManager.moveWaypointAfter(context.draggedWaypoint.getId(), anchorId)
			: WaypointsClient.waypointManager.moveWaypointBefore(context.draggedWaypoint.getId(), anchorId);
		return changed;
	}

	static boolean detachDroppedWaypoint(SingleDropContext context) {
		boolean changed = false;
		if (context.draggedGroupId != null) {
			WaypointsClient.waypointManager.removeWaypointFromGroup(context.draggedWaypoint.getId());
			changed = true;
		}
		if (context.draggedFolderId != null) {
			WaypointsClient.waypointManager.removeWaypointFromFolder(context.draggedWaypoint.getId());
			changed = true;
		}
		return changed;
	}

	static void finishSuccessfulDrop(WaypointListScreen screen, UndoState before) {
		screen.pushUndoState(before);
		if (!screen.isCustomSortOrder() && screen.minecraftClient() != null && screen.minecraftClient().player != null) {
			WaypointsClient.waypointManager.applyWaypointMenuGroupMemberSortNow(screen.minecraftClient().player.blockPosition());
		}
		WaypointsClient.saveWaypoints();
		screen.applySearchFilter();
		screen.rebuildList();
		screen.updateActionButtons();
	}
}







