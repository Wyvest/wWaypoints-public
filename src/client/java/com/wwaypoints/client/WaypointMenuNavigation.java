package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Windows Explorer style navigation state for the waypoint list.
 *
 * Root is represented by an empty stack.
 */
public final class WaypointMenuNavigation {
	private WaypointMenuNavigation() {
	}

	public enum ScopeType {
		ROOT,
		FOLDER,
		GROUP,
		ITEM
	}

	public record Entry(ScopeType type, String id) {
		public Entry {
			Objects.requireNonNull(type, "type");
			if (type != ScopeType.ROOT && (id == null || id.isBlank())) {
				throw new IllegalArgumentException("id required for non-root entry");
			}
		}
	}

	public static final class State {
		private final ArrayList<Entry> stack = new ArrayList<>();
		private final ArrayList<Entry> forwardStack = new ArrayList<>();

		public List<Entry> stack() {
			return Collections.unmodifiableList(stack);
		}

		public boolean canGoBack() {
			return !stack.isEmpty();
		}

		public boolean canGoForward() {
			return !forwardStack.isEmpty();
		}

		public void goBack() {
			if (!stack.isEmpty()) {
				forwardStack.add(stack.remove(stack.size() - 1));
			}
		}

		public void goForward(WaypointManager mgr) {
			if (forwardStack.isEmpty()) {
				return;
			}
			Entry next = forwardStack.remove(forwardStack.size() - 1);
			if (next.type() == ScopeType.FOLDER) {
				enterFolder(next.id(), mgr, false);
			} else if (next.type() == ScopeType.GROUP) {
				enterGroup(next.id(), mgr, false);
			} else if (next.type() == ScopeType.ITEM) {
				enterItem(next.id(), mgr, false);
			}
		}

		public void resetToRoot() {
			stack.clear();
			forwardStack.clear();
		}

		public ScopeType activeType() {
			return stack.isEmpty() ? ScopeType.ROOT : stack.get(stack.size() - 1).type();
		}

		public String activeId() {
			return stack.isEmpty() ? null : stack.get(stack.size() - 1).id();
		}

		public void setStack(List<Entry> entries) {
			stack.clear();
			forwardStack.clear();
			if (entries == null || entries.isEmpty()) {
				return;
			}
			for (Entry e : entries) {
				if (e == null) continue;
				if (e.type() == ScopeType.ROOT) continue;
				stack.add(e);
			}
		}

		public void enterFolder(String folderId, WaypointManager mgr) {
			enterFolder(folderId, mgr, true);
		}

		private void enterFolder(String folderId, WaypointManager mgr, boolean clearForward) {
			stack.clear();
			if (clearForward) {
				forwardStack.clear();
			}
			if (folderId == null || mgr == null) {
				return;
			}
			Waypoint folder = mgr.getById(folderId);
			if (folder == null || folder.getType() != Waypoint.Type.FOLDER) {
				return;
			}
			stack.add(new Entry(ScopeType.FOLDER, folderId));
		}

		public void enterGroup(String groupId, WaypointManager mgr) {
			enterGroup(groupId, mgr, true);
		}

		private void enterGroup(String groupId, WaypointManager mgr, boolean clearForward) {
			stack.clear();
			if (clearForward) {
				forwardStack.clear();
			}
			if (groupId == null || mgr == null) {
				return;
			}
			Waypoint group = mgr.getById(groupId);
			if (group == null || group.getType() != Waypoint.Type.GROUP) {
				return;
			}
			String folderId = mgr.getFolderIdForWaypoint(groupId);
			if (folderId != null) {
				Waypoint folder = mgr.getById(folderId);
				if (folder != null && folder.getType() == Waypoint.Type.FOLDER) {
					stack.add(new Entry(ScopeType.FOLDER, folderId));
				}
			}
			stack.add(new Entry(ScopeType.GROUP, groupId));
		}

		public void enterItem(String itemId, WaypointManager mgr) {
			enterItem(itemId, mgr, true);
		}

		private void enterItem(String itemId, WaypointManager mgr, boolean clearForward) {
			stack.clear();
			if (clearForward) {
				forwardStack.clear();
			}
			if (itemId == null || mgr == null) {
				return;
			}
			Waypoint item = mgr.getById(itemId);
			if (item == null || (item.getType() != Waypoint.Type.NORMAL && item.getType() != Waypoint.Type.CLUMP)) {
				return;
			}
			String groupId = mgr.getGroupIdForWaypoint(itemId);
			String folderId = null;
			if (groupId != null) {
				folderId = mgr.getFolderIdForWaypoint(groupId);
			} else {
				folderId = mgr.getFolderIdForWaypoint(itemId);
			}

			if (folderId != null) {
				Waypoint folder = mgr.getById(folderId);
				if (folder != null && folder.getType() == Waypoint.Type.FOLDER) {
					stack.add(new Entry(ScopeType.FOLDER, folderId));
				}
			}
			if (groupId != null) {
				Waypoint group = mgr.getById(groupId);
				if (group != null && group.getType() == Waypoint.Type.GROUP) {
					stack.add(new Entry(ScopeType.GROUP, groupId));
				}
			}
			stack.add(new Entry(ScopeType.ITEM, itemId));
		}

		/**
		 * Rebuilds the stack into the canonical parent path for the deepest still-valid entry.
		 * If the current target no longer exists, falls back to the nearest valid parent.
		 * Returns true if the stack changed.
		 */
		public boolean sanitize(WaypointManager mgr) {
			if (mgr == null) {
				return false;
			}
			if (stack.isEmpty()) {
				return false;
			}
			List<Entry> before = new ArrayList<>(stack);
			Entry deepest = null;
			for (int i = stack.size() - 1; i >= 0; i--) {
				Entry e = stack.get(i);
				if (e == null || e.type() == null || e.type() == ScopeType.ROOT) {
					continue;
				}
				Waypoint wp = mgr.getById(e.id());
				if (e.type() == ScopeType.FOLDER) {
					if (wp != null && wp.getType() == Waypoint.Type.FOLDER) {
						deepest = e;
						break;
					}
				} else if (e.type() == ScopeType.GROUP) {
					if (wp != null && wp.getType() == Waypoint.Type.GROUP) {
						deepest = e;
						break;
					}
				} else if (e.type() == ScopeType.ITEM) {
					if (wp != null && (wp.getType() == Waypoint.Type.NORMAL || wp.getType() == Waypoint.Type.CLUMP)) {
						deepest = e;
						break;
					}
				}
			}
			if (deepest == null) {
				resetToRoot();
			} else if (deepest.type() == ScopeType.FOLDER) {
				enterFolder(deepest.id(), mgr, false);
			} else if (deepest.type() == ScopeType.GROUP) {
				enterGroup(deepest.id(), mgr, false);
			} else if (deepest.type() == ScopeType.ITEM) {
				enterItem(deepest.id(), mgr, false);
			} else {
				resetToRoot();
			}
			return !before.equals(stack);
		}

		public boolean allowsWaypoint(WaypointManager mgr, String waypointId) {
			if (mgr == null || waypointId == null) {
				return false;
			}
			ScopeType type = activeType();
			String id = activeId();
			if (type == ScopeType.ROOT) {
				return true;
			}
			if (type == ScopeType.ITEM) {
				return waypointId.equals(id);
			}
			if (type == ScopeType.GROUP) {
				// In group view, allow rendering/selecting the group itself (for collapsed labels/icons).
				if (waypointId.equals(id)) {
					return true;
				}
				String gid = mgr.getGroupIdForWaypoint(waypointId);
				return gid != null && gid.equals(id);
			}
			if (type == ScopeType.FOLDER) {
				if (waypointId.equals(id)) {
					return false;
				}
				String fid = mgr.getFolderIdForWaypoint(waypointId);
				if (fid != null && fid.equals(id)) {
					return true;
				}
				String gid = mgr.getGroupIdForWaypoint(waypointId);
				if (gid != null) {
					String gf = mgr.getFolderIdForWaypoint(gid);
					return gf != null && gf.equals(id);
				}
				return false;
			}
			return false;
		}
	}
}
