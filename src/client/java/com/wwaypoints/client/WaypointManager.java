package com.wwaypoints.client;

import com.wwaypoints.client.screen.WaypointListScreen;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class WaypointManager {
	private final List<Waypoint> waypoints = new ArrayList<>();
	private final Map<String, Waypoint> waypointsById = new HashMap<>();
	private final Map<String, ClumpData> clumpsById = new HashMap<>();
	private final Map<String, GroupData> groupsById = new HashMap<>();
	private final Map<String, String> groupIdByWaypointId = new HashMap<>();
	private final Map<String, FolderData> foldersById = new HashMap<>();
	private final Map<String, String> folderIdByWaypointId = new HashMap<>();
	private final WaypointFolderHierarchy folderHierarchy = new WaypointFolderHierarchy(this, folderIdByWaypointId, foldersById);
	private final WaypointContainerOperations containerOperations = new WaypointContainerOperations(
		this, waypoints, waypointsById, groupsById, groupIdByWaypointId, foldersById, folderIdByWaypointId
	);
	private final WaypointContainerVisibility containerVisibility = new WaypointContainerVisibility(this);
	private final WaypointClumpState clumpState = new WaypointClumpState(this, clumpsById, groupsById, groupIdByWaypointId);
	private final WaypointManagerCleanup cleanup = new WaypointManagerCleanup(
		this, waypoints, waypointsById, clumpsById, groupsById, groupIdByWaypointId, foldersById, folderIdByWaypointId
	);
	private final Map<String, String> unnamedClumpFallbackNameById = new HashMap<>();
	private boolean unnamedClumpFallbackDirty = true;
	public Waypoint createWaypoint(BlockPos position, String name, int color, String iconId, boolean locked, Waypoint.Type type) {
		String id = UUID.randomUUID().toString();
		return createWaypointWithId(id, position, name, color, iconId, locked, type);
	}

	public Waypoint createWaypointWithId(String id, BlockPos position, String name, int color, String iconId, boolean locked, Waypoint.Type type) {
		if (id == null || id.isBlank()) {
			id = UUID.randomUUID().toString();
		}
		Waypoint existing = getById(id);
		if (existing != null) {
			return existing;
		}
		String safeName = name != null ? name : "";
		Waypoint waypoint = new Waypoint(id, position, safeName, color, iconId, locked, type);
		if (type == Waypoint.Type.GROUP) {
			waypoint.setLabelType(Waypoint.LabelType.TEXT);
		}
		if (type == Waypoint.Type.FOLDER) {
			waypoint.setLabelType(Waypoint.LabelType.TEXT);
		}
		waypoints.add(waypoint);
		waypointsById.put(id, waypoint);
		if (type == Waypoint.Type.CLUMP) {
			ClumpData clump = new ClumpData(id);
			// 0.0.6+: newly created clumps are "open" by default.
			clump.setOpen(true);
			clumpsById.put(id, clump);
			unnamedClumpFallbackDirty = true;
		}
		if (type == Waypoint.Type.GROUP) {
			groupsById.put(id, new GroupData(id));
		}
		if (type == Waypoint.Type.FOLDER) {
			foldersById.put(id, new FolderData(id));
		}
		WaypointsClient.applyDefaultsToNewWaypoint(position, waypoint);
		if (type == Waypoint.Type.NORMAL || type == Waypoint.Type.CLUMP) {
			waypoint.setBlockModelShape(BlockModelHighlightGeometry.captureCurrentShapeData(position));
		}
		maybeApplyWaypointMenuSortOnNewWaypoint();
		return waypoint;
	}
	public boolean applyWaypointMenuSortNow(BlockPos playerPos) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null) {
			return false;
		}
		ModConfig.WaypointMenuSortOrder order = cfg.waypointMenuSortOrder != null ? cfg.waypointMenuSortOrder : ModConfig.WaypointMenuSortOrder.PROXIMITY;
		return applyWaypointMenuSort(order, playerPos);
	}
	public boolean applyWaypointMenuGroupMemberSortNow(BlockPos playerPos) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null) {
			return false;
		}
		ModConfig.WaypointMenuSortOrder order = cfg.waypointMenuSortOrder != null ? cfg.waypointMenuSortOrder : ModConfig.WaypointMenuSortOrder.PROXIMITY;
		if (order == ModConfig.WaypointMenuSortOrder.CUSTOM) {
			return false;
		}
		return applyWaypointMenuSortGroupMembers(order, playerPos);
	}
	private void maybeApplyWaypointMenuSortOnNewWaypoint() {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}
		ModConfig.WaypointMenuSortOrder order = cfg.waypointMenuSortOrder != null ? cfg.waypointMenuSortOrder : ModConfig.WaypointMenuSortOrder.PROXIMITY;
		if (order == ModConfig.WaypointMenuSortOrder.CUSTOM) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.player == null) {
			return;
		}
		if (com.wwaypoints.client.compat.ClientScreenCompat.screen(mc) instanceof WaypointListScreen) {
			return;
		}
		applyWaypointMenuSort(order, mc.player.blockPosition());
	}

	private boolean applyWaypointMenuSort(ModConfig.WaypointMenuSortOrder order, BlockPos playerPos) {
		return WaypointSortService.sortAll(this, order, playerPos);
	}

	private boolean applyWaypointMenuSortGroupMembers(ModConfig.WaypointMenuSortOrder order, BlockPos playerPos) {
		return WaypointSortService.sortGroupMembers(this, order, playerPos);
	}

	public String getClumpDisplayName(Waypoint waypoint) {
		String base = getClumpBaseName(waypoint);
		if (base == null || base.isBlank()) {
			return "";
		}
		return base + " (Clump)";
	}

	/**
	 * Returns the clump's base name without any UI suffixes.
	 * Used for in-world labels and other contexts where "(Clump)" would be noisy.
	 */
	public String getClumpBaseName(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.CLUMP) {
			return "";
		}
		String name = waypoint.getName();
		String base;
		if (name != null && !name.isBlank()) {
			base = name.trim();
		} else {
			ensureUnnamedClumpFallbackNames();
			base = unnamedClumpFallbackNameById.getOrDefault(waypoint.getId(), "Clump");
		}
		return base;
	}

	public void markClumpDisplayNamesDirty() {
		unnamedClumpFallbackDirty = true;
	}

	private void ensureUnnamedClumpFallbackNames() {
		if (!unnamedClumpFallbackDirty) {
			return;
		}
		unnamedClumpFallbackDirty = false;
		unnamedClumpFallbackNameById.clear();
		List<String> ids = new ArrayList<>();
		for (Waypoint waypoint : waypoints) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			String name = waypoint.getName();
			if (name != null && !name.isBlank()) {
				continue;
			}
			ids.add(waypoint.getId());
		}
		ids.sort(String::compareTo);
		for (int i = 0; i < ids.size(); i++) {
			unnamedClumpFallbackNameById.put(ids.get(i), "Clump " + (i + 1));
		}
	}

	public List<Waypoint> getWaypoints() {
		return Collections.unmodifiableList(waypoints);
	}

	public List<Waypoint> getInternal() {
		return waypoints;
	}

	public Map<String, ClumpData> getClumpsByIdInternal() {
		return clumpsById;
	}

	public Map<String, GroupData> getGroupsByIdInternal() {
		return groupsById;
	}

	public Map<String, FolderData> getFoldersByIdInternal() {
		return foldersById;
	}

	public ClumpData getClumpData(String clumpId) {
		return clumpsById.get(clumpId);
	}

	public GroupData getGroupData(String groupId) {
		return groupsById.get(groupId);
	}

	public FolderData getFolderData(String folderId) {
		return foldersById.get(folderId);
	}

	public String getGroupIdForWaypoint(String waypointId) {
		return groupIdByWaypointId.get(waypointId);
	}

	public String getFolderIdForWaypoint(String waypointId) {
		return folderIdByWaypointId.get(waypointId);
	}

	public List<String> getFolderPathForWaypoint(String waypointId) {
		return folderHierarchy.pathForWaypoint(waypointId);
	}

	public List<String> getFolderPathToFolder(String folderId) {
		return folderHierarchy.pathToFolder(folderId);
	}

	public boolean canNestFolder(String parentFolderId, String childFolderId) {
		return folderHierarchy.canNest(parentFolderId, childFolderId);
	}

	public List<Waypoint> getGroupMembers(String groupId) {
		return containerOperations.groupMembers(groupId);
	}

	public List<Waypoint> getFolderMembers(String folderId) {
		return containerOperations.folderMembers(folderId);
	}

	public boolean moveWaypointBefore(String movingId, String beforeId) {
		if (movingId == null || beforeId == null || movingId.equals(beforeId)) {
			return false;
		}
		Waypoint moving = getById(movingId);
		Waypoint before = getById(beforeId);
		if (moving == null || before == null) {
			return false;
		}
		if (!waypoints.remove(moving)) {
			return false;
		}
		int idx = waypoints.indexOf(before);
		if (idx < 0) {
			waypoints.add(moving);
		} else {
			waypoints.add(idx, moving);
		}
		return true;
	}

	public boolean moveWaypointAfter(String movingId, String afterId) {
		if (movingId == null || afterId == null || movingId.equals(afterId)) {
			return false;
		}
		Waypoint moving = getById(movingId);
		Waypoint after = getById(afterId);
		if (moving == null || after == null) {
			return false;
		}
		if (!waypoints.remove(moving)) {
			return false;
		}
		int idx = waypoints.indexOf(after);
		if (idx < 0) {
			waypoints.add(moving);
		} else {
			waypoints.add(idx + 1, moving);
		}
		return true;
	}

	public boolean moveGroupMemberBefore(String groupId, String movingId, String beforeId) {
		return containerOperations.moveGroupMemberBefore(groupId, movingId, beforeId);
	}

	public boolean moveGroupMemberAfter(String groupId, String movingId, String afterId) {
		return containerOperations.moveGroupMemberAfter(groupId, movingId, afterId);
	}

	public Waypoint getById(String id) {
		return id != null ? waypointsById.get(id) : null;
	}

	public Waypoint getWaypointAt(BlockPos pos) {
		if (pos == null) {
			return null;
		}
		for (Waypoint waypoint : waypoints) {
			if (waypoint.getType() == Waypoint.Type.NORMAL && pos.equals(waypoint.getPosition())) {
				return waypoint;
			}
		}
		for (Waypoint waypoint : waypoints) {
			if (waypoint.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			ClumpData data = clumpsById.get(waypoint.getId());
			if (data != null && data.contains(pos)) {
				return waypoint;
			}
		}
		return null;
	}

	public Waypoint getClumpAt(BlockPos pos) {
		if (pos == null) {
			return null;
		}
		for (Waypoint waypoint : waypoints) {
			if (waypoint.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			ClumpData data = clumpsById.get(waypoint.getId());
			if (data != null && data.contains(pos)) {
				return waypoint;
			}
		}
		return null;
	}

	public boolean isOccupied(BlockPos pos) {
		return getWaypointAt(pos) != null;
	}

	public Waypoint getNormalAt(BlockPos pos) {
		if (pos == null) {
			return null;
		}
		for (Waypoint waypoint : waypoints) {
			if (waypoint.getType() == Waypoint.Type.NORMAL && pos.equals(waypoint.getPosition())) {
				return waypoint;
			}
		}
		return null;
	}

	public boolean hasNormalAt(BlockPos pos, String exceptId) {
		if (pos == null) {
			return false;
		}
		for (Waypoint waypoint : waypoints) {
			if (waypoint.getType() != Waypoint.Type.NORMAL) {
				continue;
			}
			if (exceptId != null && exceptId.equals(waypoint.getId())) {
				continue;
			}
			if (pos.equals(waypoint.getPosition())) {
				return true;
			}
		}
		return false;
	}

	public int clumpSizeAt(BlockPos startPos) {
		if (startPos == null) {
			return 0;
		}
		if (getNormalAt(startPos) == null) {
			return 0;
		}
		return collectConnectedNormalPositions(startPos).size();
	}

	public Waypoint clumpFrom(BlockPos startPos) {
		if (startPos == null) {
			return null;
		}
		Waypoint base = getNormalAt(startPos);
		if (base == null) {
			return null;
		}

		List<BlockPos> positions = collectConnectedNormalPositions(startPos);
		if (positions.size() < 2) {
			return null;
		}

		List<Waypoint> members = new ArrayList<>();
		for (BlockPos pos : positions) {
			Waypoint wp = getNormalAt(pos);
			if (wp != null) {
				members.add(wp);
			}
		}
		if (members.size() < 2) {
			return null;
		}

		return createClumpFromMembers(members, base);
	}

	public Waypoint clumpSelected(List<Waypoint> selection) {
		if (selection == null) {
			return null;
		}
		List<Waypoint> members = new ArrayList<>();
		for (Waypoint waypoint : selection) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
				return null;
			}
			members.add(waypoint);
		}
		if (members.size() < 2) {
			return null;
		}
		return createClumpFromMembers(members, members.get(0));
	}

	public Waypoint connectWaypoints(Waypoint a, Waypoint b) {
		if (a == null || b == null || a.getType() != Waypoint.Type.NORMAL || b.getType() != Waypoint.Type.NORMAL) {
			return null;
		}
		String keepFolderId = commonFolderId(List.of(a, b));
		BlockPos posA = a.getPosition();
		BlockPos posB = b.getPosition();
		if (!WaypointConnectionLimit.withinLimit(posA, posB)) {
			return null;
		}
		int minX = Math.min(posA.getX(), posB.getX());
		int maxX = Math.max(posA.getX(), posB.getX());
		int minY = Math.min(posA.getY(), posB.getY());
		int maxY = Math.max(posA.getY(), posB.getY());
		int minZ = Math.min(posA.getZ(), posB.getZ());
		int maxZ = Math.max(posA.getZ(), posB.getZ());

		String name = firstNonBlankName(List.of(a, b));
		String iconId = a.getIconId() != null ? a.getIconId() : "minecraft:grass_block";
		int clumpColor = a.getColor();
		Waypoint clump = createWaypoint(posA, name, clumpColor, iconId, false, Waypoint.Type.CLUMP);

		ClumpData data = clumpsById.get(clump.getId());
		if (data == null) {
			return clump;
		}

		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				for (int z = minZ; z <= maxZ; z++) {
					BlockPos pos = new BlockPos(x, y, z);
					Waypoint existing = getWaypointAt(pos);
					if (existing != null) {
						if (existing.getType() == Waypoint.Type.CLUMP) {
							continue;
						}
						if (existing.getType() == Waypoint.Type.NORMAL) {
							BlockModelShape shape = BlockModelHighlightGeometry.captureCurrentOrStoredShapeData(pos, existing.getBlockModelShape());
							removeWaypoint(existing);
							data.putMember(new ClumpData.Member(pos, existing.getName() != null ? existing.getName() : "", existing.getColor(), existing.getIconId() != null ? existing.getIconId() : "minecraft:grass_block", shape));
							continue;
						}
					}
					data.putMember(new ClumpData.Member(pos, "", clump.getColor(), clump.getIconId(), BlockModelHighlightGeometry.captureCurrentShapeData(pos)));
				}
			}
		}

		if (keepFolderId != null) {
			Waypoint folder = getById(keepFolderId);
			if (folder != null && folder.getType() == Waypoint.Type.FOLDER) {
				addMemberToFolder(folder, clump);
			}
		}
		return clump;
	}

	private Waypoint createClumpFromMembers(List<Waypoint> members, Waypoint base) {
		if (members == null || members.size() < 2 || base == null) {
			return null;
		}
		String keepFolderId = commonFolderId(members);
		for (Waypoint wp : members) {
			removeWaypoint(wp);
		}

		String name = firstNonBlankName(members);
		String iconId = base.getIconId() != null ? base.getIconId() : "minecraft:grass_block";
		int clumpColor = base.getColor();
		Waypoint clump = createWaypoint(base.getPosition(), name, clumpColor, iconId, false, Waypoint.Type.CLUMP);

		ClumpData data = clumpsById.get(clump.getId());
		if (data != null) {
			for (Waypoint wp : members) {
				BlockPos pos = wp.getPosition();
				data.putMember(new ClumpData.Member(pos, wp.getName() != null ? wp.getName() : "", wp.getColor(), wp.getIconId() != null ? wp.getIconId() : "minecraft:grass_block", BlockModelHighlightGeometry.captureCurrentOrStoredShapeData(pos, wp.getBlockModelShape())));
			}
		}
		if (keepFolderId != null) {
			Waypoint folder = getById(keepFolderId);
			if (folder != null && folder.getType() == Waypoint.Type.FOLDER) {
				addMemberToFolder(folder, clump);
			}
		}
		return clump;
	}

	private String firstNonBlankName(List<Waypoint> members) {
		for (Waypoint waypoint : members) {
			String name = waypoint.getName() != null ? waypoint.getName().trim() : "";
			if (!name.isEmpty()) {
				return name;
			}
		}
		return "";
	}

	private String commonFolderId(List<Waypoint> selection) {
		String folderId = null;
		for (Waypoint waypoint : selection) {
			if (waypoint == null) {
				continue;
			}
			String current = getFolderIdForWaypoint(waypoint.getId());
			if (current == null) {
				return null;
			}
			if (folderId == null) {
				folderId = current;
			} else if (!folderId.equals(current)) {
				return null;
			}
		}
		return folderId;
	}

	public Waypoint tryAbsorbIntoAdjacentOpenClump(BlockPos pos, String name) {
		if (pos == null || isOccupied(pos)) {
			return null;
		}

		Waypoint clump = getSingleAdjacentOpenClump(pos);
		if (clump == null) {
			return null;
		}

		if (!addMemberToClump(clump, pos, name)) {
			return null;
		}
		return clump;
	}

	/**
	 * @return the single adjacent open clump, or null if there are 0 open clumps adjacent,
	 * or if there are 2+ adjacent open clumps (in which case the block should remain standalone).
	 */
	public Waypoint getSingleAdjacentOpenClump(BlockPos pos) {
		if (pos == null) {
			return null;
		}

		Map<String, Waypoint> adjacentOpenClumps = new HashMap<>();

		for (BlockPos neighbor : new BlockPos[] {pos.north(), pos.south(), pos.west(), pos.east(), pos.below(), pos.above()}) {
			Waypoint w = getWaypointAt(neighbor);
			if (w == null || w.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			ClumpData data = clumpsById.get(w.getId());
			if (data != null && data.isOpen()) {
				adjacentOpenClumps.put(w.getId(), w);
			}
		}

		if (adjacentOpenClumps.size() != 1) {
			return null;
		}
		return adjacentOpenClumps.values().iterator().next();
	}

	public boolean addMemberToClump(Waypoint clump, BlockPos pos, String name) {
		if (clump == null || clump.getType() != Waypoint.Type.CLUMP || pos == null) {
			return false;
		}
		if (isOccupied(pos)) {
			return false;
		}
		ClumpData data = clumpsById.get(clump.getId());
		if (data == null) {
			data = new ClumpData(clump.getId());
			clumpsById.put(clump.getId(), data);
		}
		String safeName = name != null ? name : "";
		int rgb = clump.getColor();
		String iconId = clump.getIconId() != null ? clump.getIconId() : "minecraft:grass_block";
		data.putMember(new ClumpData.Member(pos, safeName, rgb, iconId, BlockModelHighlightGeometry.captureCurrentShapeData(pos)));
		return true;
	}

	public Waypoint createGroup(String name, List<Waypoint> members) {
		return containerOperations.createGroup(name, members);
	}

	public Waypoint createEmptyGroup(String name, BlockPos pos, int rgb) {
		return containerOperations.createEmptyGroup(name, pos, rgb);
	}

	public boolean addMemberToGroup(Waypoint group, Waypoint member) {
		return containerOperations.addToGroup(group, member);
	}

	public void removeWaypointFromGroup(String waypointId) {
		containerOperations.removeFromGroup(waypointId);
	}

	public void ungroup(Waypoint group) {
		containerOperations.ungroup(group);
	}

	public Waypoint createEmptyFolder(String name, int rgb) {
		return containerOperations.createEmptyFolder(name, rgb);
	}

	public boolean addMemberToFolder(Waypoint folder, Waypoint member) {
		return containerOperations.addToFolder(folder, member);
	}

	/** Returns the same structural answer used by {@link #addMemberToFolder(Waypoint, Waypoint)} without mutating. */
	public boolean canAddMemberToFolder(Waypoint folder, Waypoint member) {
		return containerOperations.canAddToFolder(folder, member);
	}

	public void removeWaypointFromFolder(String waypointId) {
		containerOperations.removeFromFolder(waypointId);
	}

	public boolean moveFolderMemberBefore(String folderId, String movingId, String beforeId) {
		return containerOperations.moveFolderMemberBefore(folderId, movingId, beforeId);
	}

	public boolean moveFolderMemberAfter(String folderId, String movingId, String afterId) {
		return containerOperations.moveFolderMemberAfter(folderId, movingId, afterId);
	}

	public Waypoint combineClumps(List<Waypoint> clumps) {
		if (clumps == null || clumps.size() < 2) {
			return null;
		}
		List<Waypoint> safe = new ArrayList<>();
		for (Waypoint wp : clumps) {
			if (wp != null && wp.getType() == Waypoint.Type.CLUMP && getById(wp.getId()) != null) {
				safe.add(wp);
			}
		}
		if (safe.size() < 2) {
			return null;
		}

		net.minecraft.util.RandomSource rng = net.minecraft.util.RandomSource.create();

		int bestSize = -1;
		List<Waypoint> best = new ArrayList<>();
		for (Waypoint wp : safe) {
			ClumpData data = clumpsById.get(wp.getId());
			int sz = data != null ? data.size() : 0;
			if (sz > bestSize) {
				bestSize = sz;
				best.clear();
				best.add(wp);
			} else if (sz == bestSize) {
				best.add(wp);
			}
		}
		Waypoint base = best.size() == 1 ? best.get(0) : best.get(rng.nextInt(best.size()));
		ClumpData baseData = clumpsById.computeIfAbsent(base.getId(), ClumpData::new);

		// Determine which group (if any) to keep the combined clump in.
		String keepGroupId = getGroupIdForWaypoint(base.getId());
		if (keepGroupId == null) {
			java.util.HashMap<String, Integer> groupCounts = new java.util.HashMap<>();
			int bestCount = 0;
			List<String> bestGroups = new ArrayList<>();
			for (Waypoint wp : safe) {
				String gid = getGroupIdForWaypoint(wp.getId());
				if (gid == null) continue;
				int next = groupCounts.getOrDefault(gid, 0) + 1;
				groupCounts.put(gid, next);
				if (next > bestCount) {
					bestCount = next;
					bestGroups.clear();
					bestGroups.add(gid);
				} else if (next == bestCount) {
					bestGroups.add(gid);
				}
			}
			if (!bestGroups.isEmpty()) {
				keepGroupId = bestGroups.size() == 1 ? bestGroups.get(0) : bestGroups.get(rng.nextInt(bestGroups.size()));
			}
		}

		// Determine which folder (if any) to keep the combined clump in.
		String keepFolderId = getFolderIdForWaypoint(base.getId());
		if (keepFolderId == null) {
			java.util.HashMap<String, Integer> folderCounts = new java.util.HashMap<>();
			int bestCount = 0;
			List<String> bestFolders = new ArrayList<>();
			for (Waypoint wp : safe) {
				String fid = getFolderIdForWaypoint(wp.getId());
				if (fid == null) continue;
				int next = folderCounts.getOrDefault(fid, 0) + 1;
				folderCounts.put(fid, next);
				if (next > bestCount) {
					bestCount = next;
					bestFolders.clear();
					bestFolders.add(fid);
				} else if (next == bestCount) {
					bestFolders.add(fid);
				}
			}
			if (!bestFolders.isEmpty()) {
				keepFolderId = bestFolders.size() == 1 ? bestFolders.get(0) : bestFolders.get(rng.nextInt(bestFolders.size()));
			}
		}

		for (Waypoint wp : safe) {
			if (wp.getId().equals(base.getId())) {
				continue;
			}
			ClumpData other = clumpsById.get(wp.getId());
			if (other != null) {
				for (ClumpData.Member m : other.getMembersByPos().values()) {
					if (m == null || m.pos() == null) continue;
					if (baseData.contains(m.pos())) continue;
					String iconId = m.iconId() != null && !m.iconId().isBlank() ? m.iconId() : (base.getIconId() != null ? base.getIconId() : "minecraft:grass_block");
					baseData.putMember(new ClumpData.Member(m.pos(), m.name() != null ? m.name() : "", m.color(), iconId, m.blockModelShape()));
				}
			}
			removeWaypoint(wp);
		}

		if (keepGroupId != null && getGroupIdForWaypoint(base.getId()) == null) {
			Waypoint group = getById(keepGroupId);
			if (group != null && group.getType() == Waypoint.Type.GROUP) {
				addMemberToGroup(group, base);
			}
		}

		if (keepFolderId != null && !keepFolderId.equals(getFolderIdForWaypoint(base.getId()))) {
			Waypoint folder = getById(keepFolderId);
			if (folder != null && folder.getType() == Waypoint.Type.FOLDER) {
				addMemberToFolder(folder, base);
			}
		}

		return base;
	}

	public ClumpData.Member removeMemberFromClump(String clumpId, BlockPos pos) {
		return clumpState.removeMember(clumpId, pos);
	}

	public boolean isClumpOpen(String clumpId) {
		return clumpState.isOpen(clumpId);
	}

	public void setClumpOpen(String clumpId, boolean open) {
		clumpState.setOpen(clumpId, open);
	}

	public boolean unclump(Waypoint clumpWaypoint) {
		return clumpState.unclump(clumpWaypoint);
	}

	public void syncClumpMembersAppearance(String clumpId, int color, String iconId) {
		clumpState.syncAppearance(clumpId, color, iconId);
	}

	public double[] clumpAverage(String clumpId) {
		return clumpState.average(clumpId);
	}

	public boolean clumpAverageInto(String clumpId, double[] out) {
		return clumpState.averageInto(clumpId, out);
	}

	private List<BlockPos> collectConnectedNormalPositions(BlockPos startPos) {
		Map<BlockPos, Waypoint> normalsByPos = new HashMap<>();
		for (Waypoint waypoint : waypoints) {
			if (waypoint.getType() == Waypoint.Type.NORMAL) {
				normalsByPos.put(waypoint.getPosition(), waypoint);
			}
		}

		List<BlockPos> out = new ArrayList<>();
		List<BlockPos> queue = new ArrayList<>();
		Map<BlockPos, Boolean> visited = new HashMap<>();
		queue.add(startPos);
		visited.put(startPos, true);

		int i = 0;
		while (i < queue.size()) {
			BlockPos current = queue.get(i++);
			if (!normalsByPos.containsKey(current)) {
				continue;
			}
			out.add(current);

			BlockPos n;
			n = current.north();
			if (!visited.containsKey(n)) {
				visited.put(n, true);
				queue.add(n);
			}
			n = current.south();
			if (!visited.containsKey(n)) {
				visited.put(n, true);
				queue.add(n);
			}
			n = current.east();
			if (!visited.containsKey(n)) {
				visited.put(n, true);
				queue.add(n);
			}
			n = current.west();
			if (!visited.containsKey(n)) {
				visited.put(n, true);
				queue.add(n);
			}
			n = current.above();
			if (!visited.containsKey(n)) {
				visited.put(n, true);
				queue.add(n);
			}
			n = current.below();
			if (!visited.containsKey(n)) {
				visited.put(n, true);
				queue.add(n);
			}
		}

		return out;
	}

	public void removeWaypoint(Waypoint waypoint) {
		cleanup.remove(waypoint);
	}

	public void clearAll() {
		cleanup.clearAll();
	}

	public void clearUnlocked() {
		cleanup.clearUnlocked(null);
	}

	public void clearUnlockedInTag(String tagId) {
		cleanup.clearUnlocked(tagId);
	}

	public List<Waypoint> searchByName(String query) {
		if (query == null || query.isEmpty()) {
			return getWaypoints();
		}
		String lower = query.toLowerCase(Locale.ROOT);
		return waypoints.stream()
			.filter(wp -> wp.getName().toLowerCase(Locale.ROOT).contains(lower))
			.collect(Collectors.toList());
	}

	public void replaceAll(List<Waypoint> newWaypoints, Map<String, ClumpData> newClumpsById) {
		replaceAll(newWaypoints, newClumpsById, null, null);
	}

	public void replaceAll(List<Waypoint> newWaypoints, Map<String, ClumpData> newClumpsById, Map<String, GroupData> newGroupsById) {
		replaceAll(newWaypoints, newClumpsById, newGroupsById, null);
	}

	public void replaceAll(List<Waypoint> newWaypoints, Map<String, ClumpData> newClumpsById, Map<String, GroupData> newGroupsById, Map<String, FolderData> newFoldersById) {
		waypoints.clear();
		waypointsById.clear();
		clumpsById.clear();
		groupsById.clear();
		groupIdByWaypointId.clear();
		foldersById.clear();
		folderIdByWaypointId.clear();
		if (newWaypoints != null) {
			waypoints.addAll(newWaypoints);
			for (Waypoint waypoint : newWaypoints) {
				if (waypoint != null && waypoint.getId() != null) {
					waypointsById.putIfAbsent(waypoint.getId(), waypoint);
				}
			}
		}
		if (newClumpsById != null) {
			clumpsById.putAll(newClumpsById);
		}
		if (newGroupsById != null) {
			groupsById.putAll(newGroupsById);
		}
		if (newFoldersById != null) {
			foldersById.putAll(newFoldersById);
		}

		pruneAndReindexFolders();
		for (Map.Entry<String, GroupData> entry : groupsById.entrySet()) {
			GroupData group = entry.getValue();
			if (group == null) {
				continue;
			}
			for (String memberId : group.getMemberIds()) {
				if (getById(memberId) != null) {
					removeWaypointFromFolder(memberId);
					groupIdByWaypointId.put(memberId, entry.getKey());
				}
			}
		}
		pruneInvalidGroupMembers();
		unnamedClumpFallbackDirty = true;
	}

	private void pruneAndReindexFolders() {
		folderHierarchy.pruneAndReindex(waypoints);
	}

	private void pruneInvalidGroupMembers() {
		List<String> groupIds = new ArrayList<>(groupsById.keySet());
		for (String groupId : groupIds) {
			GroupData data = groupsById.get(groupId);
			if (data == null) {
				groupsById.remove(groupId);
				continue;
			}
			List<String> snapshot = new ArrayList<>(data.getMemberIds());
			for (String memberId : snapshot) {
				Waypoint member = getById(memberId);
				if (member == null || member.getType() == Waypoint.Type.GROUP || member.getType() == Waypoint.Type.FOLDER) {
					data.removeMember(memberId);
				}
			}
			// Empty groups are valid UI-created containers; loading or sharing must
			// preserve them, including their folder membership and stored position.
			if (getById(groupId) == null) groupsById.remove(groupId);
		}
	}

	public boolean isEmpty() {
		return waypoints.isEmpty();
	}

	public ResolvedWaypointSettings resolveSettings(Waypoint waypoint, ModConfig defaults) {
		return WaypointSettingsResolver.resolve(waypoint, defaults);
	}

	public boolean isHiddenIncludingGroup(Waypoint waypoint) {
		return containerVisibility.isHidden(waypoint, null);
	}

	public boolean isHiddenIncludingGroup(Waypoint waypoint, WaypointMenuNavigation.State nav) {
		return containerVisibility.isHidden(waypoint, nav);
	}

	public boolean isLockedIncludingContainers(Waypoint waypoint) {
		return containerVisibility.isLocked(waypoint);
	}

	public Waypoint lockedContainerFor(Waypoint waypoint) {
		return containerVisibility.lockedContainer(waypoint);
	}

}
