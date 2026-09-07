package com.wwaypoints.client;

import com.wwaypoints.WaypointsClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;

/** Owns group and folder membership mutations for {@link WaypointManager}. */
final class WaypointContainerOperations {
	private final WaypointManager manager;
	private final List<Waypoint> waypoints;
	private final Map<String, Waypoint> waypointsById;
	private final Map<String, GroupData> groupsById;
	private final Map<String, String> groupIdByWaypointId;
	private final Map<String, FolderData> foldersById;
	private final Map<String, String> folderIdByWaypointId;

	WaypointContainerOperations(
		WaypointManager manager,
		List<Waypoint> waypoints,
		Map<String, Waypoint> waypointsById,
		Map<String, GroupData> groupsById,
		Map<String, String> groupIdByWaypointId,
		Map<String, FolderData> foldersById,
		Map<String, String> folderIdByWaypointId
	) {
		this.manager = manager;
		this.waypoints = waypoints;
		this.waypointsById = waypointsById;
		this.groupsById = groupsById;
		this.groupIdByWaypointId = groupIdByWaypointId;
		this.foldersById = foldersById;
		this.folderIdByWaypointId = folderIdByWaypointId;
	}

	List<Waypoint> groupMembers(String groupId) {
		GroupData data = groupsById.get(groupId);
		return data != null ? resolveMembers(data.getMemberIds()) : List.of();
	}

	List<Waypoint> folderMembers(String folderId) {
		FolderData data = foldersById.get(folderId);
		return data != null ? resolveMembers(data.getMemberIds()) : List.of();
	}

	private List<Waypoint> resolveMembers(List<String> memberIds) {
		List<Waypoint> resolved = new ArrayList<>();
		for (String memberId : memberIds) {
			Waypoint waypoint = manager.getById(memberId);
			if (waypoint != null) {
				resolved.add(waypoint);
			}
		}
		return resolved;
	}

	boolean moveGroupMemberBefore(String groupId, String movingId, String beforeId) {
		GroupData data = groupsById.get(groupId);
		return data != null && data.moveMemberBefore(movingId, beforeId);
	}

	boolean moveGroupMemberAfter(String groupId, String movingId, String afterId) {
		GroupData data = groupsById.get(groupId);
		return data != null && data.moveMemberAfter(movingId, afterId);
	}

	Waypoint createGroup(String name, List<Waypoint> members) {
		if (members == null || members.size() < 2) {
			return null;
		}
		List<Waypoint> safeMembers = new ArrayList<>();
		for (Waypoint member : members) {
			if (member != null && member.getType() != Waypoint.Type.GROUP) {
				safeMembers.add(member);
			}
		}
		if (safeMembers.size() < 2) {
			return null;
		}
		String keepFolderId = commonFolderId(safeMembers);
		BlockPos pos = safeMembers.get(0).getPosition();
		String safeName = name != null ? name.trim() : "";
		Waypoint group = manager.createWaypoint(pos, safeName, 0xAAAAAA, "minecraft:grass_block", false, Waypoint.Type.GROUP);
		group.setLabelType(Waypoint.LabelType.INITIAL);
		GroupData data = groupsById.get(group.getId());
		if (data == null) {
			return group;
		}
		for (Waypoint member : safeMembers) {
			removeFromGroup(member.getId());
			removeFromFolder(member.getId());
			if (data.addMember(member.getId())) {
				groupIdByWaypointId.put(member.getId(), group.getId());
			}
		}
		if (keepFolderId != null) {
			Waypoint folder = manager.getById(keepFolderId);
			if (folder != null && folder.getType() == Waypoint.Type.FOLDER) {
				addToFolder(folder, group);
			}
		}
		return group;
	}

	Waypoint createEmptyGroup(String name, BlockPos pos, int rgb) {
		Waypoint group = manager.createWaypoint(pos != null ? pos : BlockPos.ZERO, name != null ? name.trim() : "", rgb & 0xFFFFFF, "minecraft:grass_block", false, Waypoint.Type.GROUP);
		group.setLabelType(Waypoint.LabelType.INITIAL);
		groupsById.computeIfAbsent(group.getId(), GroupData::new);
		return group;
	}

	boolean addToGroup(Waypoint group, Waypoint member) {
		if (group == null || member == null || group.getType() != Waypoint.Type.GROUP || member.getType() == Waypoint.Type.GROUP || member.isDeathWaypoint()) {
			return false;
		}
		GroupData data = groupsById.computeIfAbsent(group.getId(), GroupData::new);
		removeFromGroup(member.getId());
		removeFromFolder(member.getId());
		if (!data.addMember(member.getId())) {
			return false;
		}
		groupIdByWaypointId.put(member.getId(), group.getId());
		return true;
	}

	void removeFromGroup(String waypointId) {
		if (waypointId == null) {
			return;
		}
		String groupId = groupIdByWaypointId.remove(waypointId);
		if (groupId == null) {
			return;
		}
		String folderId = folderIdByWaypointId.get(groupId);
		GroupData data = groupsById.get(groupId);
		if (data == null) {
			return;
		}
		data.removeMember(waypointId);
		if (folderId != null) {
			Waypoint member = manager.getById(waypointId);
			Waypoint folder = manager.getById(folderId);
			if (member != null && folder != null && folder.getType() == Waypoint.Type.FOLDER) {
				addToFolder(folder, member);
			}
		}
		if (data.size() <= 0) {
			Waypoint group = manager.getById(groupId);
			if (group != null) {
				manager.removeWaypoint(group);
			} else {
				groupsById.remove(groupId);
			}
		}
	}

	void ungroup(Waypoint group) {
		if (group == null || group.getType() != Waypoint.Type.GROUP) {
			return;
		}
		String folderId = folderIdByWaypointId.get(group.getId());
		removeFromFolder(group.getId());
		GroupData data = groupsById.remove(group.getId());
		if (data != null) {
			for (String memberId : data.getMemberIds()) {
				groupIdByWaypointId.remove(memberId);
				if (folderId != null) {
					Waypoint member = manager.getById(memberId);
					Waypoint folder = manager.getById(folderId);
					if (member != null && folder != null && folder.getType() == Waypoint.Type.FOLDER) {
						addToFolder(folder, member);
					}
				}
			}
		}
		waypoints.remove(group);
		waypointsById.remove(group.getId(), group);
	}

	Waypoint createEmptyFolder(String name, int rgb) {
		Waypoint folder = manager.createWaypoint(BlockPos.ZERO, name != null ? name.trim() : "", rgb & 0xFFFFFF, "minecraft:barrel", false, Waypoint.Type.FOLDER);
		folder.setLabelType(Waypoint.LabelType.TEXT);
		foldersById.computeIfAbsent(folder.getId(), FolderData::new);
		return folder;
	}

	boolean addToFolder(Waypoint folder, Waypoint member) {
		if (!canAddToFolder(folder, member)) return false;
		FolderData data = foldersById.computeIfAbsent(folder.getId(), FolderData::new);
		removeFromFolder(member.getId());
		if (!data.addMember(member.getId())) {
			return false;
		}
		folderIdByWaypointId.put(member.getId(), folder.getId());
		return true;
	}

	boolean canAddToFolder(Waypoint folder, Waypoint member) {
		if (folder == null || member == null || folder.getType() != Waypoint.Type.FOLDER) return false;
		if (member.getType() == Waypoint.Type.FOLDER && !FolderNestingPolicy.canNest(manager, folder, member)) return false;
		if (WaypointsClient.isSystemDeathsFolder(folder)) {
			return member.isDeathWaypoint() && member.getType() != Waypoint.Type.GROUP;
		}
		if (WaypointsClient.isSystemHopliteFolder(folder)) {
			return SystemFolderService.isHopliteFolderMemberAllowed(member,
				waypoint -> waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || WaypointsClient.isAutoPickWaypoint(waypoint));
		}
		return !member.isDeathWaypoint() && !member.isAutoSupplyDrop() && !member.isAutoPickWaypoint()
			&& !WaypointsClient.isAutoPickWaypoint(member);
	}

	void removeFromFolder(String waypointId) {
		if (waypointId == null) {
			return;
		}
		String folderId = folderIdByWaypointId.remove(waypointId);
		FolderData data = folderId != null ? foldersById.get(folderId) : null;
		if (data != null) {
			data.removeMember(waypointId);
		}
	}

	boolean moveFolderMemberBefore(String folderId, String movingId, String beforeId) {
		FolderData data = folderId != null ? foldersById.get(folderId) : null;
		return data != null && data.moveMemberBefore(movingId, beforeId);
	}

	boolean moveFolderMemberAfter(String folderId, String movingId, String afterId) {
		FolderData data = folderId != null ? foldersById.get(folderId) : null;
		return data != null && data.moveMemberAfter(movingId, afterId);
	}

	private String commonFolderId(List<Waypoint> selection) {
		String common = null;
		for (Waypoint waypoint : selection) {
			String folderId = waypoint != null ? folderIdByWaypointId.get(waypoint.getId()) : null;
			if (folderId == null) {
				return null;
			}
			if (common == null) {
				common = folderId;
			} else if (!common.equals(folderId)) {
				return null;
			}
		}
		return common;
	}
}
