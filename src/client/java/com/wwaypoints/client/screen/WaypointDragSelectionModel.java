package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

final class WaypointDragSelectionModel {
	private WaypointDragSelectionModel() {
	}

	static Selection capture(ListEntry draggingEntry, Set<String> multiSelectedIds, List<ListEntry> listEntries) {
		SelectionAccumulator out = new SelectionAccumulator();
		if (draggingEntry == null || draggingEntry.waypoint == null) {
			return out.toSelection();
		}
		boolean useMulti = multiSelectedIds != null
			&& multiSelectedIds.size() > 1
			&& multiSelectedIds.contains(draggingEntry.waypoint.getId());
		if (useMulti) {
			Set<String> selectedContainerIds = new HashSet<>();
			for (ListEntry entry : listEntries) {
				if (entry == null || entry.waypoint == null) continue;
				if (!multiSelectedIds.contains(entry.waypoint.getId())) continue;
				if (entry.folderHeader || entry.groupHeader) {
					selectedContainerIds.add(entry.waypoint.getId());
				}
			}
			ArrayDeque<DragContainerFrame> stack = new ArrayDeque<>();
			for (ListEntry entry : listEntries) {
				if (entry == null || entry.waypoint == null) continue;
				while (!stack.isEmpty() && entry.indent <= stack.peek().indent) {
					stack.pop();
				}
				boolean ancestorSelected = !stack.isEmpty() && stack.peek().selectedInChain;
				if (multiSelectedIds.contains(entry.waypoint.getId())) {
					if (!ancestorSelected) {
						out.add(entry);
					}
				}
				if (entry.folderHeader || entry.groupHeader) {
					boolean selfSelected = selectedContainerIds.contains(entry.waypoint.getId());
					stack.push(new DragContainerFrame(entry.indent, ancestorSelected || selfSelected));
				}
			}
		} else {
			out.add(draggingEntry);
		}
		if (out.orderedIds.size() > 1) {
			if (out.hasFolder && (out.hasGroup || out.hasLeaf)) {
				out.invalid = true;
			}
		}
		return out.toSelection();
	}

	/** Dragging a selected folder by its selected child moves the folder, the only item left to move. */
	static ListEntry effectiveSource(ListEntry draggingEntry, Selection selection, List<ListEntry> listEntries) {
		if (selection.orderedIds().size() != 1) return draggingEntry;
		ListEntry source = findEntryById(listEntries, selection.orderedIds().get(0));
		return source != null ? source : draggingEntry;
	}

	static List<ListEntry> entriesInListOrder(
		List<String> dragSelectionOrderedIds,
		Set<String> multiSelectedIds,
		List<ListEntry> listEntries
	) {
		if (dragSelectionOrderedIds == null || dragSelectionOrderedIds.isEmpty()) {
			if (multiSelectedIds == null || multiSelectedIds.size() <= 1) {
				return List.of();
			}
		}
		List<ListEntry> out = new ArrayList<>();
		if (dragSelectionOrderedIds != null && !dragSelectionOrderedIds.isEmpty()) {
			for (String id : dragSelectionOrderedIds) {
				if (id == null) {
					continue;
				}
				ListEntry entry = findEntryById(listEntries, id);
				if (entry != null) {
					out.add(entry);
				}
			}
		} else if (listEntries != null && multiSelectedIds != null) {
			for (ListEntry entry : listEntries) {
				if (entry == null || entry.waypoint == null) {
					continue;
				}
				if (multiSelectedIds.contains(entry.waypoint.getId())) {
					out.add(entry);
				}
			}
		}
		return out;
	}

	static Set<String> movingIdsForEmptySpaceDrop(boolean multiDragging, Set<String> dragSelectionIds, ListEntry draggingEntry) {
		Set<String> movingIds = new HashSet<>();
		if (multiDragging) {
			if (dragSelectionIds != null) {
				movingIds.addAll(dragSelectionIds);
			}
		} else if (draggingEntry != null && draggingEntry.waypoint != null) {
			movingIds.add(draggingEntry.waypoint.getId());
		}
		return movingIds;
	}

	private static ListEntry findEntryById(Collection<ListEntry> listEntries, String id) {
		if (listEntries == null || id == null) {
			return null;
		}
		for (ListEntry entry : listEntries) {
			if (entry == null || entry.waypoint == null) {
				continue;
			}
			if (id.equals(entry.waypoint.getId())) {
				return entry;
			}
		}
		return null;
	}

	record Selection(
		List<String> orderedIds,
		Set<String> ids,
		boolean hasFolder,
		boolean hasGroup,
		boolean hasLeaf,
		boolean mixedContainers,
		String groupId,
		String folderId,
		int minIndent,
		boolean invalid
	) {
	}

	private static final class SelectionAccumulator {
		private final List<String> orderedIds = new ArrayList<>();
		private final Set<String> ids = new HashSet<>();
		private boolean hasFolder;
		private boolean hasGroup;
		private boolean hasLeaf;
		private boolean mixedContainers;
		private String groupId;
		private String folderId;
		private boolean groupParentInitialized;
		private boolean folderParentInitialized;
		private int minIndent;
		private boolean invalid;

		private void add(ListEntry entry) {
			if (entry == null || entry.waypoint == null) {
				return;
			}
			String id = entry.waypoint.getId();
			if (id == null || ids.contains(id)) {
				return;
			}
			orderedIds.add(id);
			ids.add(id);
			minIndent = orderedIds.size() == 1
				? entry.indent
				: Math.min(minIndent, entry.indent);

			Waypoint.Type type = entry.waypoint.getType();
			if (type == Waypoint.Type.FOLDER) {
				hasFolder = true;
			} else if (type == Waypoint.Type.GROUP) {
				hasGroup = true;
			} else if (type == Waypoint.Type.NORMAL || type == Waypoint.Type.CLUMP) {
				hasLeaf = true;
			}

			String parentGroupId = type == Waypoint.Type.GROUP ? null : entry.groupId;
			String parentFolderId = type == Waypoint.Type.FOLDER
				? WaypointsClient.waypointManager.getFolderIdForWaypoint(id) : entry.folderId;

			if (!groupParentInitialized) {
				groupId = parentGroupId;
				groupParentInitialized = true;
			} else if (!Objects.equals(groupId, parentGroupId)) {
				mixedContainers = true;
				groupId = null;
			}
			if (!folderParentInitialized) {
				folderId = parentFolderId;
				folderParentInitialized = true;
			} else if (!Objects.equals(folderId, parentFolderId)) {
				mixedContainers = true;
				folderId = null;
			}
		}

		private Selection toSelection() {
			return new Selection(
				List.copyOf(orderedIds),
				Set.copyOf(ids),
				hasFolder,
				hasGroup,
				hasLeaf,
				mixedContainers,
				groupId,
				folderId,
				minIndent,
				invalid
			);
		}
	}
}







