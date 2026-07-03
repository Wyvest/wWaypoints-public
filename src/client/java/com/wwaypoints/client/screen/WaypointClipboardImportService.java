package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointClipboard;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

final class WaypointClipboardImportService {
	private WaypointClipboardImportService() {
	}

	static ClipboardImportBatch prepareBatch(WaypointClipboard.Parsed parsed, WaypointManager manager) {
		ClipboardImportBatch batch = prepareClipboardImport(parsed, manager);
		copyClipboardContainerData(parsed, batch);
		removeUnsupportedNestedContainers(batch);
		return batch;
	}

	static void attachImportedToScope(
		WaypointManager manager,
		List<Waypoint> imported,
		WaypointMenuNavigation.ScopeType scope,
		String scopeId
	) {
		if (manager == null || imported == null || imported.isEmpty()) {
			return;
		}
		String targetGroupId = null;
		String targetFolderId = null;
		if (scope == WaypointMenuNavigation.ScopeType.FOLDER) {
			targetFolderId = scopeId;
		} else if (scope == WaypointMenuNavigation.ScopeType.GROUP) {
			targetGroupId = scopeId;
			targetFolderId = targetGroupId != null ? manager.getFolderIdForWaypoint(targetGroupId) : null;
		} else if (scope == WaypointMenuNavigation.ScopeType.ITEM && scopeId != null) {
			targetGroupId = manager.getGroupIdForWaypoint(scopeId);
			targetFolderId = targetGroupId != null ? manager.getFolderIdForWaypoint(targetGroupId) : manager.getFolderIdForWaypoint(scopeId);
		}
		Waypoint targetGroup = targetGroupId != null ? manager.getById(targetGroupId) : null;
		if (targetGroup != null && targetGroup.getType() != Waypoint.Type.GROUP) {
			targetGroup = null;
		}
		Waypoint targetFolder = targetFolderId != null ? manager.getById(targetFolderId) : null;
		if (targetFolder != null && targetFolder.getType() != Waypoint.Type.FOLDER) {
			targetFolder = null;
		}

		if (targetGroup != null) {
			for (Waypoint waypoint : imported) {
				if (waypoint == null) continue;
				if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) continue;
				if (manager.getGroupIdForWaypoint(waypoint.getId()) != null) continue;
				manager.addMemberToGroup(targetGroup, waypoint);
			}
		}
		if (targetFolder != null) {
			for (Waypoint waypoint : imported) {
				if (waypoint == null) continue;
				if (waypoint.getType() == Waypoint.Type.FOLDER) continue;
				if (waypoint.getType() != Waypoint.Type.GROUP) {
					if (manager.getGroupIdForWaypoint(waypoint.getId()) != null) {
						continue;
					}
				}
				if (manager.getFolderIdForWaypoint(waypoint.getId()) != null) {
					continue;
				}
				manager.addMemberToFolder(targetFolder, waypoint);
			}
		}
	}

	static boolean removePendingCutSources(WaypointManager manager, boolean applyCut, String pendingCutClipboard, java.util.Set<String> pendingCutIds) {
		if (!applyCut || pendingCutClipboard == null || pendingCutIds == null || pendingCutIds.isEmpty()) {
			return false;
		}
		for (String id : pendingCutIds) {
			Waypoint toRemove = manager != null ? manager.getById(id) : null;
			if (toRemove != null) {
				manager.removeWaypoint(toRemove);
			}
		}
		return true;
	}

	private static ClipboardImportBatch prepareClipboardImport(WaypointClipboard.Parsed parsed, WaypointManager manager) {
		ClipboardImportBatch batch = new ClipboardImportBatch(manager);
		Set<String> occupiedKeys = occupiedClipboardPositionKeys(batch.newWaypoints);
		for (Waypoint source : parsed.waypoints()) {
			if (source == null || source.getId() == null) {
				continue;
			}
			if (isPositionedWaypoint(source) && !occupiedKeys.add(clipboardPositionKey(source))) {
				batch.skippedOverlapCount++;
				continue;
			}
			batch.idMap.put(source.getId(), UUID.randomUUID().toString());
		}
		for (Waypoint source : parsed.waypoints()) {
			if (source == null || source.getId() == null) {
				continue;
			}
			String newId = batch.idMap.get(source.getId());
			Waypoint copy = newId != null ? WaypointDimensionCopyService.copyWaypointWithNewId(source, newId) : null;
			if (copy == null) {
				continue;
			}
			batch.newWaypointById.put(newId, copy);
			batch.imported.add(copy);
			batch.newWaypoints.add(copy);
		}
		return batch;
	}

	private static Set<String> occupiedClipboardPositionKeys(List<Waypoint> waypoints) {
		Set<String> keys = new HashSet<>();
		for (Waypoint waypoint : waypoints) {
			if (isPositionedWaypoint(waypoint)) {
				keys.add(clipboardPositionKey(waypoint));
			}
		}
		return keys;
	}

	private static boolean isPositionedWaypoint(Waypoint waypoint) {
		return waypoint != null
			&& (waypoint.getType() == Waypoint.Type.NORMAL || waypoint.getType() == Waypoint.Type.CLUMP);
	}

	private static String clipboardPositionKey(Waypoint waypoint) {
		return waypoint.getType() + "|" + waypoint.getX() + "|" + waypoint.getY() + "|" + waypoint.getZ();
	}

	private static void copyClipboardContainerData(WaypointClipboard.Parsed parsed, ClipboardImportBatch batch) {
		for (Waypoint source : parsed.waypoints()) {
			if (source == null || source.getId() == null) {
				continue;
			}
			String newId = batch.idMap.get(source.getId());
			if (newId == null) {
				continue;
			}
			switch (source.getType()) {
				case CLUMP -> copyClipboardClump(parsed, batch, source, newId);
				case GROUP -> batch.newGroups.put(newId, copyClipboardGroup(parsed, batch.idMap, source, newId));
				case FOLDER -> batch.newFolders.put(newId, copyClipboardFolder(parsed, batch.idMap, source, newId));
				default -> {
				}
			}
		}
	}

	private static void copyClipboardClump(WaypointClipboard.Parsed parsed, ClipboardImportBatch batch, Waypoint source, String newId) {
		ClumpData sourceClump = parsed.clumpsById() != null ? parsed.clumpsById().get(source.getId()) : null;
		ClumpData copy = new ClumpData(newId);
		if (sourceClump == null) {
			copy.setOpen(true);
		} else {
			copy.setOpen(sourceClump.isOpen());
			for (ClumpData.Member member : sourceClump.getMembersByPos().values()) {
				if (member == null || member.pos() == null) {
					continue;
				}
				BlockPos position = new BlockPos(member.pos().getX(), member.pos().getY(), member.pos().getZ());
				copy.putMember(new ClumpData.Member(position, member.name(), member.color(), member.iconId(), member.blockModelShape()));
			}
		}
		Waypoint copiedWaypoint = batch.newWaypointById.get(newId);
		if (copiedWaypoint != null) {
			copy.setAllColor(copiedWaypoint.getColor());
			copy.setAllIcon(copiedWaypoint.getIconId());
		}
		batch.newClumps.put(newId, copy);
	}

	private static GroupData copyClipboardGroup(
		WaypointClipboard.Parsed parsed,
		java.util.Map<String, String> idMap,
		Waypoint source,
		String newId
	) {
		GroupData copy = new GroupData(newId);
		GroupData sourceGroup = parsed.groupsById() != null ? parsed.groupsById().get(source.getId()) : null;
		copyMappedMembers(sourceGroup != null ? sourceGroup.getMemberIds() : List.of(), idMap, copy::addMember);
		return copy;
	}

	private static FolderData copyClipboardFolder(
		WaypointClipboard.Parsed parsed,
		java.util.Map<String, String> idMap,
		Waypoint source,
		String newId
	) {
		FolderData copy = new FolderData(newId);
		FolderData sourceFolder = parsed.foldersById() != null ? parsed.foldersById().get(source.getId()) : null;
		copyMappedMembers(sourceFolder != null ? sourceFolder.getMemberIds() : List.of(), idMap, copy::addMember);
		return copy;
	}

	private static void copyMappedMembers(
		List<String> sourceIds,
		java.util.Map<String, String> idMap,
		Predicate<String> addMember
	) {
		for (String sourceId : sourceIds) {
			String mapped = sourceId != null ? idMap.get(sourceId) : null;
			if (mapped != null && !mapped.isBlank()) {
				addMember.test(mapped);
			}
		}
	}

	private static void removeUnsupportedNestedContainers(ClipboardImportBatch batch) {
		for (GroupData group : batch.newGroups.values()) {
			if (group == null) {
				continue;
			}
			for (String memberId : new ArrayList<>(group.getMemberIds())) {
				Waypoint member = batch.newWaypointById.get(memberId);
				if (member != null && (member.getType() == Waypoint.Type.GROUP || member.getType() == Waypoint.Type.FOLDER)) {
					group.removeMember(memberId);
				}
			}
		}
		for (FolderData folder : batch.newFolders.values()) {
			if (folder == null) {
				continue;
			}
			for (String memberId : new ArrayList<>(folder.getMemberIds())) {
				Waypoint member = batch.newWaypointById.get(memberId);
				if (member != null && member.getType() == Waypoint.Type.FOLDER) {
					folder.removeMember(memberId);
				}
			}
		}
	}
}
