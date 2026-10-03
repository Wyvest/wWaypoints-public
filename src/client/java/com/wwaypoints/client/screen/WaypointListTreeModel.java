package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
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
	private final double[] clumpAverage;
	private final String partyFolderId;

	private WaypointListTreeModel(
		WaypointManager manager,
		Set<String> filteredIds,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		Set<String> closingGroupIds,
		Set<String> closingFolderIds,
		double[] clumpAverage,
		String partyFolderId
	) {
		this.manager = manager;
		this.filteredIds = filteredIds;
		this.foldedGroupIds = foldedGroupIds;
		this.foldedFolderIds = foldedFolderIds;
		this.closingGroupIds = closingGroupIds;
		this.closingFolderIds = closingFolderIds;
		this.clumpAverage = clumpAverage;
		this.partyFolderId = partyFolderId;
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
			clumpAverage,
			partyFolderId
		);
		List<ListEntry> entries = new ArrayList<>();
		if (model.appendScopedListEntries(entries, scope, scopeId, filterActive, proximitySort, alphabeticalSort, playerPos)) {
			return entries;
		}
		model.appendRootListEntries(entries, filterActive, proximitySort, alphabeticalSort, playerPos);
		return entries;
	}

	static boolean anyGroupMemberVisible(WaypointManager manager, Set<String> filteredIds, String groupId, boolean filterActive) {
		return anyGroupMemberVisible(manager, filteredIds, groupId, filterActive, new HashSet<>());
	}

	static boolean anyFolderMemberVisible(WaypointManager manager, Set<String> filteredIds, String folderId, boolean filterActive) {
		return anyFolderMemberVisible(manager, filteredIds, folderId, filterActive, new HashSet<>());
	}

	private static boolean anyFolderMemberVisible(WaypointManager manager, Set<String> filteredIds, String folderId,
		boolean filterActive, Set<String> visiting) {
		if (folderId == null) {
			return false;
		}
		if (!visiting.add(folderId)) return false;
		FolderData data = manager.getFolderData(folderId);
		if (data == null) {
			return false;
		}
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) {
				continue;
			}
			if (filteredIds.contains(memberId)) {
				return true;
			}
			Waypoint member = manager.getById(memberId);
			if (member != null && member.getType() == Waypoint.Type.FOLDER
				&& anyFolderMemberVisible(manager, filteredIds, member.getId(), filterActive, visiting)) {
				return true;
			}
			if (member != null && member.getType() == Waypoint.Type.GROUP) {
				if (filteredIds.contains(member.getId()) || anyGroupMemberVisible(manager, filteredIds, member.getId(), filterActive)) {
					return true;
				}
			}
		}
		visiting.remove(folderId);
		return false;
	}

	private static boolean anyGroupMemberVisible(
		WaypointManager manager,
		Set<String> filteredIds,
		String groupId,
		boolean filterActive,
		Set<String> visiting
	) {
		if (groupId == null) {
			return false;
		}
		if (visiting == null) {
			visiting = new HashSet<>();
		}
		if (!visiting.add(groupId)) {
			return false;
		}
		List<Waypoint> members = manager.getGroupMembers(groupId);
		for (Waypoint member : members) {
			if (member == null) {
				continue;
			}
			if (filteredIds.contains(member.getId())) {
				visiting.remove(groupId);
				return true;
			}
			if (member.getType() == Waypoint.Type.GROUP && anyGroupMemberVisible(manager, filteredIds, member.getId(), filterActive, visiting)) {
				visiting.remove(groupId);
				return true;
			}
		}
		visiting.remove(groupId);
		return false;
	}

	private boolean groupVisibleInList(String groupId, boolean filterActive) {
		if (groupId == null) {
			return false;
		}
		if (!filterActive) {
			return true;
		}
		return filteredIds.contains(groupId) || anyGroupMemberVisible(manager, filteredIds, groupId, true);
	}

	private List<Waypoint> sortProximityItems(List<Waypoint> items, BlockPos playerPos, boolean filterActive) {
		return WaypointListProximitySortModel.sortItems(items, playerPos, filterActive, manager, filteredIds, clumpAverage);
	}

	private boolean appendScopedListEntries(
		List<ListEntry> entries,
		WaypointMenuNavigation.ScopeType scope,
		String scopeId,
		boolean filterActive,
		boolean proximitySort,
		boolean alphabeticalSort,
		BlockPos playerPos
	) {
		if (scope == WaypointMenuNavigation.ScopeType.FOLDER && scopeId != null) {
			appendFolderMembers(entries, scopeId, filterActive, 0, proximitySort, alphabeticalSort, playerPos);
			return true;
		}
		if (scope == WaypointMenuNavigation.ScopeType.GROUP && scopeId != null) {
			appendGroupScopeMembers(entries, scopeId, filterActive, proximitySort, alphabeticalSort, playerPos);
			return true;
		}
		if (scope == WaypointMenuNavigation.ScopeType.ITEM && scopeId != null) {
			Waypoint item = manager.getById(scopeId);
			if (item != null && (item.getType() == Waypoint.Type.NORMAL || item.getType() == Waypoint.Type.CLUMP)) {
				String groupId = manager.getGroupIdForWaypoint(scopeId);
				String folderId = groupId != null ? manager.getFolderIdForWaypoint(groupId) : manager.getFolderIdForWaypoint(scopeId);
				if (!filterActive || filteredIds.contains(scopeId)) {
					entries.add(new ListEntry(item, groupId, folderId, 0, false, false));
				}
			}
			return true;
		}
		return false;
	}

	private void appendGroupScopeMembers(List<ListEntry> entries, String scopeId, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		String folderId = manager.getFolderIdForWaypoint(scopeId);
		List<Waypoint> members = manager.getGroupMembers(scopeId);
		if (proximitySort || alphabeticalSort) {
			List<Waypoint> visibleMembers = visibleGroupScopeMembers(members, filterActive);
			members = proximitySort
				? sortProximityItems(visibleMembers, playerPos, filterActive)
				: WaypointListRules.sortAlphabeticalItems(visibleMembers);
		}
		for (Waypoint member : members) {
			if (member == null) continue;
			if (member.getType() == Waypoint.Type.GROUP) {
				appendGroup(entries, member.getId(), folderId, filterActive, 0, proximitySort, alphabeticalSort, playerPos);
				continue;
			}
			if (filterActive && !filteredIds.contains(member.getId())) continue;
			entries.add(new ListEntry(member, scopeId, folderId, 0, false, false));
		}
	}

	private List<Waypoint> visibleGroupScopeMembers(List<Waypoint> members, boolean filterActive) {
		List<Waypoint> visibleMembers = new ArrayList<>();
		for (Waypoint member : members) {
			if (member == null) continue;
			if (member.getType() == Waypoint.Type.GROUP) {
				if (groupVisibleInList(member.getId(), filterActive)) {
					visibleMembers.add(member);
				}
				continue;
			}
			if (filterActive && !filteredIds.contains(member.getId())) continue;
			visibleMembers.add(member);
		}
		return visibleMembers;
	}

	private void appendRootListEntries(List<ListEntry> entries, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		List<Waypoint> all = manager.getWaypoints();
		appendRootFolders(entries, all, filterActive, proximitySort, alphabeticalSort, playerPos);
		appendRootItems(entries, all, filterActive, proximitySort, alphabeticalSort, playerPos);
	}

	private void appendRootFolders(List<ListEntry> entries, List<Waypoint> all, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		// Move the whole Party subtree, keeping persisted order and child sorting intact.
		Waypoint partyFolder = partyFolderId == null ? null : manager.getById(partyFolderId);
		if (partyFolder != null && manager.getFolderIdForWaypoint(partyFolderId) == null) {
			appendFolder(entries, partyFolder, filterActive, proximitySort, alphabeticalSort, playerPos, 0, new HashSet<>());
		}
		if (alphabeticalSort) {
			List<Waypoint> folders = new ArrayList<>();
			for (Waypoint waypoint : all) {
				if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) {
					continue;
				}
				folders.add(waypoint);
			}
			folders = WaypointListRules.sortAlphabeticalItems(folders);
			for (Waypoint folder : folders) {
				if (!folder.getId().equals(partyFolderId) && manager.getFolderIdForWaypoint(folder.getId()) == null) {
					appendFolder(entries, folder, filterActive, proximitySort, alphabeticalSort, playerPos, 0, new HashSet<>());
				}
			}
		} else {
			Waypoint deathsFolder = findDeathsFolder(all);
			for (int i = 0; i < all.size(); i++) {
				Waypoint waypoint = all.get(i);
				if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) {
					continue;
				}
				if (WaypointsClient.isSystemDeathsFolder(waypoint) || waypoint.getId().equals(partyFolderId)) {
					continue;
				}
				if (manager.getFolderIdForWaypoint(waypoint.getId()) == null) {
					appendFolder(entries, waypoint, filterActive, proximitySort, alphabeticalSort, playerPos, 0, new HashSet<>());
				}
			}
			if (deathsFolder != null) {
				appendFolder(entries, deathsFolder, filterActive, proximitySort, alphabeticalSort, playerPos, 0, new HashSet<>());
			}
		}
	}

	private Waypoint findDeathsFolder(List<Waypoint> all) {
		Waypoint deathsFolder = null;
		for (int i = 0; i < all.size(); i++) {
			Waypoint waypoint = all.get(i);
			if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) continue;
			if (WaypointsClient.isSystemDeathsFolder(waypoint)) {
				deathsFolder = waypoint;
			}
		}
		return deathsFolder;
	}

	private void appendRootItems(List<ListEntry> entries, List<Waypoint> all, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		if (proximitySort || alphabeticalSort) {
			List<Waypoint> proximityItems = collectSortableRootItems(all, filterActive);
			List<Waypoint> sorted = proximitySort
				? sortProximityItems(proximityItems, playerPos, filterActive)
				: WaypointListRules.sortAlphabeticalItems(proximityItems);
			for (Waypoint waypoint : sorted) {
				if (waypoint == null) continue;
				if (waypoint.getType() == Waypoint.Type.GROUP) {
					appendGroup(entries, waypoint.getId(), null, filterActive, 0, proximitySort, alphabeticalSort, playerPos);
				} else {
					entries.add(new ListEntry(waypoint, null, null, 0, false, false));
				}
			}
		} else {
			appendUnsortedRootItems(entries, all, filterActive, proximitySort, alphabeticalSort, playerPos);
		}
	}

	private List<Waypoint> collectSortableRootItems(List<Waypoint> all, boolean filterActive) {
		List<Waypoint> proximityItems = new ArrayList<>();
		for (Waypoint waypoint : all) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			if (manager.getFolderIdForWaypoint(waypoint.getId()) != null) {
				continue;
			}
			if (waypoint.getType() == Waypoint.Type.GROUP) {
				if (groupVisibleInList(waypoint.getId(), filterActive)) {
					proximityItems.add(waypoint);
				}
				continue;
			}
			if (manager.getGroupIdForWaypoint(waypoint.getId()) != null) {
				continue;
			}
			if (filterActive && !filteredIds.contains(waypoint.getId())) {
				continue;
			}
			proximityItems.add(waypoint);
		}
		return proximityItems;
	}

	private void appendUnsortedRootItems(List<ListEntry> entries, List<Waypoint> all, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		for (int i = 0; i < all.size(); i++) {
			Waypoint waypoint = all.get(i);
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			if (manager.getFolderIdForWaypoint(waypoint.getId()) != null) {
				continue;
			}
			if (waypoint.getType() == Waypoint.Type.GROUP) {
				appendGroup(entries, waypoint.getId(), null, filterActive, 0, proximitySort, alphabeticalSort, playerPos);
				continue;
			}
			if (!filteredIds.contains(waypoint.getId())) {
				continue;
			}
			if (manager.getGroupIdForWaypoint(waypoint.getId()) != null) {
				continue;
			}
			entries.add(new ListEntry(waypoint, null, null, 0, false, false));
		}
	}

	private void appendFolder(List<ListEntry> out, Waypoint folder, boolean filterActive, boolean proximitySort,
		boolean alphabeticalSort, BlockPos playerPos, int indent, Set<String> visiting) {
		if (out == null || folder == null || folder.getType() != Waypoint.Type.FOLDER) {
			return;
		}
		if (indent >= 16 || !visiting.add(folder.getId())) return;
		boolean memberVisible = anyFolderMemberVisible(manager, filteredIds, folder.getId(), filterActive);
		if (!filteredIds.contains(folder.getId()) && !memberVisible) {
			visiting.remove(folder.getId());
			return;
		}
		out.add(new ListEntry(folder, null, folder.getId(), indent, false, true));

		boolean hidden = WaypointListRules.isHiddenInList(folder);
		boolean folded = hidden
			|| (!filterActive && foldedFolderIds.contains(folder.getId()) && !closingFolderIds.contains(folder.getId()));
		if (hidden) {
			visiting.remove(folder.getId());
			return;
		}
		if (folded) {
			visiting.remove(folder.getId());
			return;
		}
		appendFolderMembers(out, folder.getId(), filterActive, indent + 1, proximitySort, alphabeticalSort, playerPos, visiting);
		visiting.remove(folder.getId());
	}

	private void appendFolderMembers(List<ListEntry> out, String folderId, boolean filterActive, int baseIndent, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		Set<String> visiting = new HashSet<>();
		visiting.add(folderId);
		appendFolderMembers(out, folderId, filterActive, baseIndent, proximitySort, alphabeticalSort, playerPos, visiting);
	}

	private void appendFolderMembers(List<ListEntry> out, String folderId, boolean filterActive, int baseIndent,
		boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos, Set<String> visiting) {
		if (folderId == null) {
			return;
		}
		FolderData data = manager.getFolderData(folderId);
		if (data == null) {
			return;
		}
		List<Waypoint> members = new ArrayList<>();
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) {
				continue;
			}
			Waypoint member = manager.getById(memberId);
			if (member == null) {
				continue;
			}
			if (member.getType() == Waypoint.Type.FOLDER) {
				if (filteredIds.contains(member.getId()) || anyFolderMemberVisible(manager, filteredIds, member.getId(), filterActive)) {
					members.add(member);
				}
				continue;
			}
			if (member.getType() == Waypoint.Type.GROUP) {
				if (groupVisibleInList(member.getId(), filterActive)) {
					members.add(member);
				}
				continue;
			}
			if (filterActive && !filteredIds.contains(member.getId())) {
				continue;
			}
			members.add(member);
		}
		List<Waypoint> childFolders = new ArrayList<>();
		List<Waypoint> otherMembers = new ArrayList<>();
		for (Waypoint member : members) {
			(member.getType() == Waypoint.Type.FOLDER ? childFolders : otherMembers).add(member);
		}
		if (proximitySort) otherMembers = sortProximityItems(otherMembers, playerPos, filterActive);
		else if (alphabeticalSort) {
			childFolders = WaypointListRules.sortAlphabeticalItems(childFolders);
			otherMembers = WaypointListRules.sortAlphabeticalItems(otherMembers);
		}
		members = new ArrayList<>(childFolders.size() + otherMembers.size());
		members.addAll(childFolders);
		members.addAll(otherMembers);
		for (Waypoint member : members) {
			if (member == null) {
				continue;
			}
			if (member.getType() == Waypoint.Type.FOLDER) {
				appendFolder(out, member, filterActive, proximitySort, alphabeticalSort, playerPos, baseIndent, visiting);
			} else if (member.getType() == Waypoint.Type.GROUP) {
				appendGroup(out, member.getId(), folderId, filterActive, baseIndent, proximitySort, alphabeticalSort, playerPos);
			} else {
				out.add(new ListEntry(member, null, folderId, baseIndent, false, false));
			}
		}
	}

	private void appendGroup(List<ListEntry> out, String groupId, String folderId, boolean filterActive, int baseIndent, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		if (groupId == null) {
			return;
		}
		Waypoint group = manager.getById(groupId);
		if (group == null || group.getType() != Waypoint.Type.GROUP) {
			return;
		}
		boolean memberVisible = anyGroupMemberVisible(manager, filteredIds, groupId, filterActive);
		if (!filteredIds.contains(groupId) && !memberVisible) {
			return;
		}
		out.add(new ListEntry(group, groupId, folderId, baseIndent, true, false));

		boolean hidden = WaypointListRules.isHiddenInList(group);
		boolean folded = hidden
			|| (!filterActive && foldedGroupIds.contains(groupId) && !closingGroupIds.contains(groupId));
		if (hidden) {
			return;
		}
		if (folded) {
			return;
		}
		List<Waypoint> members = manager.getGroupMembers(groupId);
		if (proximitySort || alphabeticalSort) {
			List<Waypoint> visibleMembers = new ArrayList<>();
			for (Waypoint member : members) {
				if (member == null) {
					continue;
				}
				if (member.getType() == Waypoint.Type.GROUP) {
					if (groupVisibleInList(member.getId(), filterActive)) {
						visibleMembers.add(member);
					}
					continue;
				}
				if (filterActive && !filteredIds.contains(member.getId())) {
					continue;
				}
				visibleMembers.add(member);
			}
			members = proximitySort
				? sortProximityItems(visibleMembers, playerPos, filterActive)
				: WaypointListRules.sortAlphabeticalItems(visibleMembers);
		}
		for (Waypoint member : members) {
			if (member == null) {
				continue;
			}
			if (member.getType() == Waypoint.Type.GROUP) {
				appendGroup(out, member.getId(), folderId, filterActive, baseIndent + 1, proximitySort, alphabeticalSort, playerPos);
				continue;
			}
			if (filterActive && !filteredIds.contains(member.getId())) {
				continue;
			}
			out.add(new ListEntry(member, groupId, folderId, baseIndent + 1, false, false));
		}
	}
}







