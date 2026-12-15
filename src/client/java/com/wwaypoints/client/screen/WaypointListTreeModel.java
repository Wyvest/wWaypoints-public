package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import com.wwaypoints.client.WaypointProximityOrder;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class WaypointListTreeModel {
	private final WaypointManager manager;
	private final Set<String> filteredIds;
	private final Set<String> foldedGroupIds;
	private final Set<String> foldedFolderIds;
	private final Set<String> closingGroupIds;
	private final Set<String> closingFolderIds;
	private final String partyFolderId;
	private final boolean filterActive;
	private final boolean alphabeticalSort;
	private final Comparator<Waypoint> order;
	private final WaypointMenuNavigation.State navigation = WaypointsClient.getWaypointMenuNavigationForCurrentContext();
	private final Set<String> matchingParents = new HashSet<>();
	private final Set<String> visiting = new HashSet<>();
	private final List<ListEntry> entries = new ArrayList<>();

	private WaypointListTreeModel(
		WaypointManager manager,
		Set<String> filteredIds,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		Set<String> closingGroupIds,
		Set<String> closingFolderIds,
		boolean filterActive,
		boolean proximitySort,
		boolean alphabeticalSort,
		BlockPos playerPos,
		double[] clumpAverage,
		String partyFolderId
	) {
		this.manager = manager;
		this.filteredIds = filteredIds;
		this.foldedGroupIds = foldedGroupIds;
		this.foldedFolderIds = foldedFolderIds;
		this.closingGroupIds = closingGroupIds;
		this.closingFolderIds = closingFolderIds;
		this.partyFolderId = partyFolderId;
		this.filterActive = filterActive;
		this.alphabeticalSort = alphabeticalSort;
		this.order = proximitySort
			? new WaypointProximityOrder(manager, playerPos, clumpAverage,
				member -> matches(member) && !manager.isHiddenIncludingGroup(member, navigation))
			: alphabeticalSort ? WaypointListRules.alphabeticalComparator() : null;
		if (filterActive) collectMatchingParents();
	}

	static List<ListEntry> buildEntries(
		WaypointManager manager,
		Set<String> filteredIds,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		Set<String> closingGroupIds,
		Set<String> closingFolderIds,
		WaypointMenuNavigation.ScopeType scope,
		String scopeId,
		boolean filterActive,
		boolean proximitySort,
		boolean alphabeticalSort,
		BlockPos playerPos,
		double[] clumpAverage,
		String partyFolderId
	) {
		WaypointListTreeModel model = new WaypointListTreeModel(
			manager,
			filteredIds,
			foldedGroupIds,
			foldedFolderIds,
			closingGroupIds,
			closingFolderIds,
			filterActive,
			proximitySort,
			alphabeticalSort,
			playerPos,
			clumpAverage,
			partyFolderId
		);
		if (scopeId != null && scope == WaypointMenuNavigation.ScopeType.FOLDER) {
			model.visiting.add(scopeId);
			model.appendFolderMembers(scopeId, 0);
		} else if (scopeId != null && scope == WaypointMenuNavigation.ScopeType.GROUP) {
			model.appendGroupMembers(scopeId, manager.getFolderIdForWaypoint(scopeId), 0);
		} else if (scopeId != null && scope == WaypointMenuNavigation.ScopeType.ITEM) {
			model.appendItem(scopeId);
		} else {
			model.appendRoot();
		}
		return model.entries;
	}

	// Keep direct hits separate. A folder shown only to reach a match is not itself a search result.
	private void collectMatchingParents() {
		for (String id : filteredIds) {
			String group = manager.getGroupIdForWaypoint(id);
			if (group != null && !matchingParents.add(group)) continue;
			String parent = manager.getFolderIdForWaypoint(group != null ? group : id);
			while (parent != null && matchingParents.add(parent)) {
				parent = manager.getFolderIdForWaypoint(parent);
			}
		}
	}

	private boolean matches(Waypoint item) {
		return !filterActive || filteredIds.contains(item.getId());
	}

	private boolean include(Waypoint item) {
		return matches(item) || matchingParents.contains(item.getId());
	}

	private void appendItem(String id) {
		Waypoint item = manager.getById(id);
		if (item == null || !matches(item)) return;
		if (item.getType() != Waypoint.Type.NORMAL && item.getType() != Waypoint.Type.CLUMP) return;
		String group = manager.getGroupIdForWaypoint(id);
		String folder = manager.getFolderIdForWaypoint(group != null ? group : id);
		entries.add(new ListEntry(item, group, folder, 0, false, false));
	}

	private void appendRoot() {
		List<Waypoint> folders = new ArrayList<>();
		List<Waypoint> items = new ArrayList<>();
		Waypoint party = null;
		Waypoint deaths = null;
		for (Waypoint item : manager.getWaypoints()) {
			if (item == null || !include(item)) continue;
			if (manager.getFolderIdForWaypoint(item.getId()) != null) continue;
			if (item.getType() == Waypoint.Type.FOLDER) {
				if (item.getId().equals(partyFolderId)) party = item;
				else if (!alphabeticalSort && WaypointsClient.isSystemDeathsFolder(item)) deaths = item;
				else folders.add(item);
			} else if (manager.getGroupIdForWaypoint(item.getId()) == null) {
				items.add(item);
			}
		}
		// Only the view pins the Party subtree. Saved order remains untouched.
		if (party != null) appendFolder(party, 0);
		appendFolders(folders, 0);
		if (deaths != null) appendFolder(deaths, 0);
		appendItems(items, null, null, 0);
	}

	private void appendFolders(List<Waypoint> folders, int indent) {
		if (alphabeticalSort) folders.sort(order);
		for (Waypoint folder : folders) appendFolder(folder, indent);
	}

	private void appendFolder(Waypoint folder, int indent) {
		String id = folder.getId();
		if (indent >= 16 || !visiting.add(id)) return;
		entries.add(new ListEntry(folder, null, id, indent, false, true));
		if (!manager.isHiddenIncludingGroup(folder, navigation)
			&& (filterActive || !foldedFolderIds.contains(id) || closingFolderIds.contains(id))) {
			appendFolderMembers(id, indent + 1);
		}
		visiting.remove(id);
	}

	private void appendFolderMembers(String folderId, int indent) {
		FolderData data = manager.getFolderData(folderId);
		if (data == null) return;
		List<Waypoint> folders = new ArrayList<>();
		List<Waypoint> items = new ArrayList<>();
		for (String id : data.getMemberIds()) {
			Waypoint member = manager.getById(id);
			if (member == null || !include(member)) continue;
			(member.getType() == Waypoint.Type.FOLDER ? folders : items).add(member);
		}
		appendFolders(folders, indent);
		appendItems(items, null, folderId, indent);
	}

	private void appendItems(List<Waypoint> items, String groupId, String folderId, int indent) {
		if (order != null) items.sort(order);
		for (Waypoint item : items) {
			if (item.getType() == Waypoint.Type.GROUP) {
				String id = item.getId();
				entries.add(new ListEntry(item, id, folderId, indent, true, false));
				if (!manager.isHiddenIncludingGroup(item, navigation)
					&& (filterActive || !foldedGroupIds.contains(id) || closingGroupIds.contains(id))) {
					appendGroupMembers(id, folderId, indent + 1);
				}
			} else {
				entries.add(new ListEntry(item, groupId, folderId, indent, false, false));
			}
		}
	}

	private void appendGroupMembers(String groupId, String folderId, int indent) {
		GroupData data = manager.getGroupData(groupId);
		if (data == null) return;
		List<Waypoint> members = new ArrayList<>();
		for (String id : data.getMemberIds()) {
			Waypoint member = manager.getById(id);
			if (member != null && matches(member)
				&& (member.getType() == Waypoint.Type.NORMAL || member.getType() == Waypoint.Type.CLUMP)) {
				members.add(member);
			}
		}
		appendItems(members, groupId, folderId, indent);
	}
}
