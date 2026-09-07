package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointMenuNavigation;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;

final class WaypointListNavigationActions {
	private WaypointListNavigationActions() {
	}

	static void onNavigationChanged(WaypointListScreen screen) {
		screen.contextMenuOpen = false;
		screen.draggingActive = false;
		screen.draggingEntry = null;
		screen.marqueeActive = false;
		screen.marqueeDragging = false;
		screen.pendingListBlankClick = false;
		screen.listScroll = 0.0;
		screen.folderAnimProgress.clear();
		screen.folderAnimTargets.clear();
		screen.groupAnimProgress.clear();
		screen.groupAnimTargets.clear();
		screen.lastFoldAnimUpdateMs = 0L;

		WaypointMenuNavigation.State n = screen.nav();
		Waypoint priorSelected = screen.selected;
		boolean clearedSelection = false;
		if (screen.selected != null && (n == null || !n.allowsWaypoint(WaypointsClient.waypointManager, screen.selected.getId()))) {
			screen.clearMultiSelection();
			screen.selected = null;
			screen.selectedSnapshot = null;
			screen.dirty = false;
			clearedSelection = true;
		}
		if (clearedSelection && priorSelected != null && (priorSelected.getType() == Waypoint.Type.FOLDER || priorSelected.getType() == Waypoint.Type.GROUP)) {
			screen.enterCreateMode(true);
		}
		screen.updateBackButtonState();
		screen.updateFolderToggleButtonState();
		screen.applySearchFilter();
		screen.rebuildList();
		WaypointListSelectionController.reconcileVisibleSelection(screen);
		screen.updateActionButtons();
		screen.requestRefresh();
	}

	static void goBack(WaypointListScreen screen) {
		WaypointMenuNavigation.State n = screen.nav();
		if (n == null || !n.canGoBack()) {
			return;
		}
		n.goBack();
		WaypointsClient.saveWaypoints();
		screen.onNavigationChanged();
	}

	static void goForward(WaypointListScreen screen) {
		WaypointMenuNavigation.State n = screen.nav();
		if (n == null || !n.canGoForward()) {
			return;
		}
		n.goForward(WaypointsClient.waypointManager);
		WaypointsClient.saveWaypoints();
		screen.onNavigationChanged();
	}

	static boolean handleMouseNavigationButton(WaypointListScreen screen, int button) {
		if (button == GLFW.GLFW_MOUSE_BUTTON_4) {
			goBack(screen);
			return true;
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_5) {
			goForward(screen);
			return true;
		}
		return false;
	}

	static void enterFolder(WaypointListScreen screen, String folderId) {
		WaypointMenuNavigation.State n = screen.nav();
		n.enterFolder(folderId, WaypointsClient.waypointManager);
		WaypointsClient.saveWaypoints();
		screen.onNavigationChanged();
	}

	static void enterGroup(WaypointListScreen screen, String groupId) {
		WaypointMenuNavigation.State n = screen.nav();
		n.enterGroup(groupId, WaypointsClient.waypointManager);
		WaypointsClient.saveWaypoints();
		screen.onNavigationChanged();
	}

	static void enterItem(WaypointListScreen screen, String itemId) {
		WaypointMenuNavigation.State n = screen.nav();
		n.enterItem(itemId, WaypointsClient.waypointManager);
		WaypointsClient.saveWaypoints();
		Waypoint wp = itemId != null ? WaypointsClient.waypointManager.getById(itemId) : null;
		if (wp != null) {
			screen.selectWaypoint(wp);
		}
		screen.onNavigationChanged();
	}

	static boolean isOverFoldControl(WaypointListScreen screen, ListEntry entry, double mouseX) {
		if (entry == null || entry.waypoint == null) {
			return false;
		}
		if (!entry.groupHeader && !entry.folderHeader) {
			return false;
		}
		int indentPixels = entry.indent * 14;
		int foldX0 = screen.listLeft + screen.listInnerPadding + indentPixels;
		int foldW = entry.folderHeader ? WaypointListScreen.FOLDER_FOLD_BUTTON_W : WaypointListScreen.GROUP_FOLD_BUTTON_W;
		return mouseX >= foldX0 && mouseX <= foldX0 + foldW;
	}

	static boolean handleListEntryDoubleClick(WaypointListScreen screen, ListEntry entry) {
		if (entry == null || entry.waypoint == null) {
			return false;
		}
		Waypoint wp = entry.waypoint;
		if (wp.getType() == Waypoint.Type.FOLDER && entry.folderHeader) {
			if (screen.foldedFolderIds.remove(wp.getId())) {
				screen.setFolderAnimTarget(wp.getId(), true);
				screen.persistFoldedFoldersForCurrentContext();
			}
			enterFolder(screen, wp.getId());
			return true;
		}
		if (wp.getType() == Waypoint.Type.GROUP && entry.groupHeader) {
			if (screen.foldedGroupIds.remove(wp.getId())) {
				screen.setGroupAnimTarget(wp.getId(), true);
				screen.persistFoldedGroupsForCurrentContext();
			}
			enterGroup(screen, wp.getId());
			return true;
		}
		if (wp.getType() == Waypoint.Type.NORMAL || wp.getType() == Waypoint.Type.CLUMP) {
			enterItem(screen, wp.getId());
			return true;
		}
		return false;
	}

	static void maybeAddWaypointToActiveScope(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint == null || waypoint.getId() == null) {
			return;
		}
		Waypoint container = activeInsertionContainer(screen);
		if (container == null) return;
		if (container.getType() == Waypoint.Type.GROUP) {
			WaypointsClient.waypointManager.addMemberToGroup(container, waypoint);
		} else if (container.getType() == Waypoint.Type.FOLDER) {
			WaypointsClient.waypointManager.addMemberToFolder(container, waypoint);
		}
	}

	static Waypoint activeInsertionContainer(WaypointListScreen screen) {
		WaypointMenuNavigation.State n = screen.nav();
		if (n == null) {
			return null;
		}
		String folderId = null;
		String groupId = null;
		WaypointMenuNavigation.ScopeType type = n.activeType();
		if (type == WaypointMenuNavigation.ScopeType.FOLDER) {
			folderId = n.activeId();
		} else if (type == WaypointMenuNavigation.ScopeType.GROUP) {
			groupId = n.activeId();
		} else if (type == WaypointMenuNavigation.ScopeType.ITEM) {
			List<WaypointMenuNavigation.Entry> stack = n.stack();
			if (stack.size() >= 2) {
				WaypointMenuNavigation.Entry parent = stack.get(stack.size() - 2);
				if (parent != null && parent.type() == WaypointMenuNavigation.ScopeType.GROUP) {
					groupId = parent.id();
				} else if (parent != null && parent.type() == WaypointMenuNavigation.ScopeType.FOLDER) {
					folderId = parent.id();
				}
			}
		}
		if (folderId == null && groupId == null && screen.passiveSelectedId != null) {
			Waypoint passive = WaypointsClient.waypointManager.getById(screen.passiveSelectedId);
			if (passive != null && passive.getType() == Waypoint.Type.FOLDER) {
				folderId = passive.getId();
			}
		}
		Waypoint container = WaypointsClient.waypointManager.getById(groupId != null ? groupId : folderId);
		return container != null && (container.getType() == Waypoint.Type.GROUP || container.getType() == Waypoint.Type.FOLDER)
			? container : null;
	}

	static boolean maybeExitDeathsFolderAfterWaypointCreated(WaypointListScreen screen, Waypoint created) {
		if (created == null || created.isDeathWaypoint()) {
			return false;
		}
		WaypointMenuNavigation.State n = screen.nav();
		if (n == null || n.activeType() != WaypointMenuNavigation.ScopeType.FOLDER) {
			return false;
		}
		String folderId = n.activeId();
		if (!screen.isDeathsFolderId(folderId)) {
			return false;
		}
		n.resetToRoot();
		return true;
	}

	static boolean maybeNavigateToContainerAfterWaypointCreated(WaypointListScreen screen, Waypoint created) {
		if (created == null) {
			return false;
		}
		WaypointMenuNavigation.State n = screen.nav();
		if (n == null || n.activeType() != WaypointMenuNavigation.ScopeType.ITEM) {
			return false;
		}

		List<WaypointMenuNavigation.Entry> before = new ArrayList<>(n.stack());

		String createdId = created.getId();
		String groupId = createdId != null ? WaypointsClient.waypointManager.getGroupIdForWaypoint(createdId) : null;
		if (groupId != null) {
			n.enterGroup(groupId, WaypointsClient.waypointManager);
		} else {
			String folderId = createdId != null ? WaypointsClient.waypointManager.getFolderIdForWaypoint(createdId) : null;
			if (folderId != null) {
				n.enterFolder(folderId, WaypointsClient.waypointManager);
			} else if (n.canGoBack()) {
				n.goBack();
			} else {
				n.resetToRoot();
			}
		}
		return !before.equals(n.stack());
	}
}







