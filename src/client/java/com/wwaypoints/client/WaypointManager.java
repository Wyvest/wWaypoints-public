package com.wwaypoints.client;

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
	private final Map<String, TrapData> trapsById = new HashMap<>();
	private final Map<String, ClumpData> clumpsById = new HashMap<>();
	private final Map<String, GroupData> groupsById = new HashMap<>();
	private final Map<String, String> groupIdByWaypointId = new HashMap<>();
	private final Map<String, String> unnamedClumpFallbackNameById = new HashMap<>();
	private boolean unnamedClumpFallbackDirty = true;

	public Waypoint createWaypoint(BlockPos position, String name, int color, String iconId, boolean locked, Waypoint.Type type) {
		String id = UUID.randomUUID().toString();
		String safeName = name != null ? name : "";
		Waypoint waypoint = new Waypoint(id, position, safeName, color, iconId, locked, type);
		if (type == Waypoint.Type.GROUP) {
			waypoint.setLabelType(Waypoint.LabelType.TEXT);
		}
		waypoints.add(waypoint);
		if (type == Waypoint.Type.TRAP) {
			trapsById.put(id, new TrapData(id));
		}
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
		return waypoint;
	}

	public String getClumpDisplayName(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.CLUMP) {
			return "";
		}
		String name = waypoint.getName();
		if (name != null && !name.isBlank()) {
			return name.trim();
		}
		ensureUnnamedClumpFallbackNames();
		return unnamedClumpFallbackNameById.getOrDefault(waypoint.getId(), "Clump");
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

	public Map<String, TrapData> getTrapsByIdInternal() {
		return trapsById;
	}

	public Map<String, ClumpData> getClumpsByIdInternal() {
		return clumpsById;
	}

	public Map<String, GroupData> getGroupsByIdInternal() {
		return groupsById;
	}

	public TrapData getTrapData(String trapId) {
		return trapsById.get(trapId);
	}

	public ClumpData getClumpData(String clumpId) {
		return clumpsById.get(clumpId);
	}

	public GroupData getGroupData(String groupId) {
		return groupsById.get(groupId);
	}

	public String getGroupIdForWaypoint(String waypointId) {
		return groupIdByWaypointId.get(waypointId);
	}

	public List<Waypoint> getGroupMembers(String groupId) {
		GroupData data = groupsById.get(groupId);
		if (data == null) {
			return List.of();
		}
		List<Waypoint> out = new ArrayList<>();
		for (String memberId : data.getMemberIds()) {
			Waypoint wp = getById(memberId);
			if (wp != null) {
				out.add(wp);
			}
		}
		return out;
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
		GroupData data = groupsById.get(groupId);
		if (data == null) {
			return false;
		}
		return data.moveMemberBefore(movingId, beforeId);
	}

	public boolean moveGroupMemberAfter(String groupId, String movingId, String afterId) {
		GroupData data = groupsById.get(groupId);
		if (data == null) {
			return false;
		}
		return data.moveMemberAfter(movingId, afterId);
	}

	public Waypoint getById(String id) {
		if (id == null) {
			return null;
		}
		for (Waypoint waypoint : waypoints) {
			if (id.equals(waypoint.getId())) {
				return waypoint;
			}
		}
		return null;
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
		BlockPos posA = a.getPosition();
		BlockPos posB = b.getPosition();
		int dx = posA.getX() - posB.getX();
		int dy = posA.getY() - posB.getY();
		int dz = posA.getZ() - posB.getZ();
		long distSq = (long) dx * (long) dx + (long) dy * (long) dy + (long) dz * (long) dz;
		if (distSq > 32L * 32L) {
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
		int clumpColor = WaypointColors.randomDifferent(a.getColor()).rgb();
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
							removeWaypoint(existing);
							data.putMember(new ClumpData.Member(
								pos,
								existing.getName() != null ? existing.getName() : "",
								existing.getColor(),
								existing.getIconId() != null ? existing.getIconId() : "minecraft:grass_block"
							));
							continue;
						}
					}
					data.putMember(new ClumpData.Member(pos, "", clump.getColor(), clump.getIconId()));
				}
			}
		}

		data.setAllColor(clump.getColor());
		data.setAllIcon(clump.getIconId());
		return clump;
	}

	private Waypoint createClumpFromMembers(List<Waypoint> members, Waypoint base) {
		if (members == null || members.size() < 2 || base == null) {
			return null;
		}
		for (Waypoint wp : members) {
			removeWaypoint(wp);
		}

		String name = firstNonBlankName(members);
		String iconId = base.getIconId() != null ? base.getIconId() : "minecraft:grass_block";
		int clumpColor = WaypointColors.randomDifferent(base.getColor()).rgb();
		Waypoint clump = createWaypoint(base.getPosition(), name, clumpColor, iconId, false, Waypoint.Type.CLUMP);

		ClumpData data = clumpsById.get(clump.getId());
		if (data != null) {
			for (Waypoint wp : members) {
				BlockPos pos = wp.getPosition();
				data.putMember(new ClumpData.Member(
					pos,
					wp.getName() != null ? wp.getName() : "",
					wp.getColor(),
					wp.getIconId() != null ? wp.getIconId() : "minecraft:grass_block"
				));
			}
			data.setAllColor(clump.getColor());
			data.setAllIcon(clump.getIconId());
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
		data.putMember(new ClumpData.Member(pos, safeName, rgb, iconId));
		return true;
	}

	public Waypoint createGroup(String name, List<Waypoint> members) {
		if (members == null || members.isEmpty()) {
			return null;
		}
		List<Waypoint> safeMembers = new ArrayList<>();
		for (Waypoint member : members) {
			if (member == null || member.getType() == Waypoint.Type.GROUP) {
				continue;
			}
			safeMembers.add(member);
		}
		if (safeMembers.isEmpty()) {
			return null;
		}
		BlockPos pos = safeMembers.get(0).getPosition();
		String safeName = name != null ? name.trim() : "";
		Waypoint group = createWaypoint(pos, safeName, 0xAAAAAA, "minecraft:grass_block", false, Waypoint.Type.GROUP);
		group.setLabelType(Waypoint.LabelType.INITIAL);
		GroupData data = groupsById.get(group.getId());
		if (data == null) {
			return group;
		}
		for (Waypoint member : safeMembers) {
			removeWaypointFromGroup(member.getId());
			if (data.addMember(member.getId())) {
				groupIdByWaypointId.put(member.getId(), group.getId());
			}
		}
		return group;
	}

	public Waypoint createEmptyGroup(String name, BlockPos pos, int rgb) {
		BlockPos safePos = pos != null ? pos : BlockPos.ZERO;
		String safeName = name != null ? name.trim() : "";
		int safeColor = rgb & 0xFFFFFF;
		Waypoint group = createWaypoint(safePos, safeName, safeColor, "minecraft:grass_block", false, Waypoint.Type.GROUP);
		group.setLabelType(Waypoint.LabelType.INITIAL);
		groupsById.computeIfAbsent(group.getId(), GroupData::new);
		return group;
	}

	public boolean addMemberToGroup(Waypoint group, Waypoint member) {
		if (group == null || member == null || group.getType() != Waypoint.Type.GROUP || member.getType() == Waypoint.Type.GROUP) {
			return false;
		}
		GroupData data = groupsById.get(group.getId());
		if (data == null) {
			data = new GroupData(group.getId());
			groupsById.put(group.getId(), data);
		}
		removeWaypointFromGroup(member.getId());
		if (!data.addMember(member.getId())) {
			return false;
		}
		groupIdByWaypointId.put(member.getId(), group.getId());
		return true;
	}

	public void removeWaypointFromGroup(String waypointId) {
		if (waypointId == null) {
			return;
		}
		String groupId = groupIdByWaypointId.remove(waypointId);
		if (groupId == null) {
			return;
		}
		GroupData data = groupsById.get(groupId);
		if (data != null) {
			data.removeMember(waypointId);
		}
	}

	public void ungroup(Waypoint group) {
		if (group == null || group.getType() != Waypoint.Type.GROUP) {
			return;
		}
		GroupData data = groupsById.remove(group.getId());
		if (data != null) {
			for (String memberId : data.getMemberIds()) {
				groupIdByWaypointId.remove(memberId);
			}
		}
		waypoints.remove(group);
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
		Waypoint base = best.size() == 1 ? best.getFirst() : best.get(rng.nextInt(best.size()));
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
				keepGroupId = bestGroups.size() == 1 ? bestGroups.getFirst() : bestGroups.get(rng.nextInt(bestGroups.size()));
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
					String iconId = base.getIconId() != null ? base.getIconId() : "minecraft:grass_block";
					baseData.putMember(new ClumpData.Member(m.pos(), m.name() != null ? m.name() : "", base.getColor(), iconId));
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

		// Keep member visuals in sync with the base clump.
		String iconId = base.getIconId() != null ? base.getIconId() : "minecraft:grass_block";
		baseData.setAllColor(base.getColor());
		baseData.setAllIcon(iconId);

		return base;
	}

	public ClumpData.Member removeMemberFromClump(String clumpId, BlockPos pos) {
		if (clumpId == null || pos == null) {
			return null;
		}
		ClumpData data = clumpsById.get(clumpId);
		if (data == null) {
			return null;
		}
		return data.removeMember(pos);
	}

	public boolean isClumpOpen(String clumpId) {
		Waypoint clump = getById(clumpId);
		if (clump != null && clump.getType() == Waypoint.Type.CLUMP && clump.isLocked()) {
			return false;
		}
		ClumpData data = clumpsById.get(clumpId);
		return data != null && data.isOpen();
	}

	public void setClumpOpen(String clumpId, boolean open) {
		Waypoint clump = getById(clumpId);
		if (clump != null && clump.getType() == Waypoint.Type.CLUMP && clump.isLocked()) {
			open = false;
		}
		ClumpData data = clumpsById.get(clumpId);
		if (data == null) {
			return;
		}
		data.setOpen(open);
	}

	public boolean unclump(Waypoint clumpWaypoint) {
		if (clumpWaypoint == null || clumpWaypoint.getType() != Waypoint.Type.CLUMP) {
			return false;
		}
		ClumpData data = clumpsById.get(clumpWaypoint.getId());
		if (data == null || data.size() == 0) {
			removeWaypoint(clumpWaypoint);
			return true;
		}

		String clumpId = clumpWaypoint.getId();
		String groupId = getGroupIdForWaypoint(clumpId);
		int insertIndex = -1;
		GroupData groupData = groupId != null ? groupsById.get(groupId) : null;
		if (groupData != null) {
			insertIndex = groupData.indexOfMember(clumpId);
		}

		removeWaypoint(clumpWaypoint);

		java.util.ArrayList<String> restoredIds = new java.util.ArrayList<>();
		for (ClumpData.Member member : data.getMembersByPos().values()) {
			Waypoint restored = createWaypoint(
				member.pos(),
				member.name(),
				member.color(),
				member.iconId(),
				false,
				Waypoint.Type.NORMAL
			);
			if (restored != null) {
				restoredIds.add(restored.getId());
			}
		}

		if (groupId != null && !restoredIds.isEmpty()) {
			Waypoint group = getById(groupId);
			GroupData currentGroupData = groupsById.get(groupId);
			if (group != null && group.getType() == Waypoint.Type.GROUP && currentGroupData != null) {
				int at = insertIndex >= 0 ? insertIndex : currentGroupData.size();
				currentGroupData.insertMembersAt(at, restoredIds);
				for (String id : restoredIds) {
					groupIdByWaypointId.put(id, groupId);
				}
			}
		}
		return true;
	}

	public void syncClumpMembersAppearance(String clumpId, int color, String iconId) {
		ClumpData data = clumpsById.get(clumpId);
		if (data == null) {
			return;
		}
		data.setAllColor(color);
		if (iconId != null && !iconId.isBlank()) {
			data.setAllIcon(iconId);
		}
	}

	public double[] clumpAverage(String clumpId) {
		double[] out = new double[3];
		if (!clumpAverageInto(clumpId, out)) {
			return null;
		}
		return out;
	}

	public boolean clumpAverageInto(String clumpId, double[] out) {
		if (out == null || out.length < 3) {
			return false;
		}
		ClumpData data = clumpsById.get(clumpId);
		if (data == null || data.size() == 0) {
			return false;
		}
		int minX = Integer.MAX_VALUE;
		int minY = Integer.MAX_VALUE;
		int minZ = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int maxY = Integer.MIN_VALUE;
		int maxZ = Integer.MIN_VALUE;

		for (ClumpData.Member member : data.getMembersByPos().values()) {
			BlockPos pos = member.pos();
			minX = Math.min(minX, pos.getX());
			minY = Math.min(minY, pos.getY());
			minZ = Math.min(minZ, pos.getZ());
			maxX = Math.max(maxX, pos.getX());
			maxY = Math.max(maxY, pos.getY());
			maxZ = Math.max(maxZ, pos.getZ());
		}

		if (minX == Integer.MAX_VALUE) {
			return false;
		}

		double centerX = (minX + maxX) / 2.0;
		double centerY = (minY + maxY) / 2.0;
		double centerZ = (minZ + maxZ) / 2.0;
		out[0] = centerX;
		out[1] = centerY;
		out[2] = centerZ;
		return true;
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

	public TrapData getOrCreateTrapData(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.TRAP) {
			return null;
		}
		return trapsById.computeIfAbsent(waypoint.getId(), TrapData::new);
	}

	public boolean toggleTrapBlock(String trapId, BlockPos blockPos, TrapPart part) {
		TrapData trapData = trapsById.get(trapId);
		if (trapData == null) {
			return false;
		}
		return trapData.toggle(blockPos, part);
	}

	public void removeWaypoint(Waypoint waypoint) {
		if (waypoint == null) {
			return;
		}
		if (waypoint.getType() == Waypoint.Type.GROUP) {
			GroupData group = groupsById.remove(waypoint.getId());
			if (group != null) {
				for (String memberId : group.getMemberIds()) {
					groupIdByWaypointId.remove(memberId);
				}
			}
		} else {
			removeWaypointFromGroup(waypoint.getId());
		}
		waypoints.remove(waypoint);
		if (waypoint.getType() == Waypoint.Type.TRAP) {
			trapsById.remove(waypoint.getId());
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			clumpsById.remove(waypoint.getId());
			unnamedClumpFallbackDirty = true;
		}
	}

	public void clearAll() {
		waypoints.clear();
		trapsById.clear();
		clumpsById.clear();
		groupsById.clear();
		groupIdByWaypointId.clear();
		unnamedClumpFallbackDirty = true;
	}

	public void clearUnlocked() {
		java.util.Set<String> keepIds = new java.util.HashSet<>();
		for (Waypoint waypoint : waypoints) {
			if (waypoint != null && waypoint.isLocked()) {
				keepIds.add(waypoint.getId());
			}
		}

		// Locked groups protect their members as well (including nested groups).
		boolean changed;
		do {
			changed = false;
			java.util.List<String> snapshot = new java.util.ArrayList<>(keepIds);
			for (String id : snapshot) {
				if (id == null) {
					continue;
				}
				Waypoint waypoint = getById(id);
				if (waypoint == null || waypoint.getType() != Waypoint.Type.GROUP) {
					continue;
				}
				GroupData group = groupsById.get(id);
				if (group == null) {
					continue;
				}
				for (String memberId : group.getMemberIds()) {
					if (memberId != null && keepIds.add(memberId)) {
						changed = true;
					}
				}
			}
		} while (changed);

		if (keepIds.isEmpty()) {
			clearAll();
			return;
		}

		java.util.List<Waypoint> toRemove = new java.util.ArrayList<>();
		for (Waypoint waypoint : waypoints) {
			if (waypoint == null) {
				continue;
			}
			if (!keepIds.contains(waypoint.getId())) {
				toRemove.add(waypoint);
			}
		}
		for (Waypoint waypoint : toRemove) {
			removeWaypoint(waypoint);
		}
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

	public void replaceAll(List<Waypoint> newWaypoints, Map<String, TrapData> newTrapsById) {
		replaceAll(newWaypoints, newTrapsById, null, null);
	}

	public void replaceAll(List<Waypoint> newWaypoints, Map<String, TrapData> newTrapsById, Map<String, ClumpData> newClumpsById) {
		replaceAll(newWaypoints, newTrapsById, newClumpsById, null);
	}

	public void replaceAll(List<Waypoint> newWaypoints, Map<String, TrapData> newTrapsById, Map<String, ClumpData> newClumpsById, Map<String, GroupData> newGroupsById) {
		waypoints.clear();
		trapsById.clear();
		clumpsById.clear();
		groupsById.clear();
		groupIdByWaypointId.clear();
		if (newWaypoints != null) {
			waypoints.addAll(newWaypoints);
		}
		if (newTrapsById != null) {
			trapsById.putAll(newTrapsById);
		}
		if (newClumpsById != null) {
			clumpsById.putAll(newClumpsById);
		}
		if (newGroupsById != null) {
			groupsById.putAll(newGroupsById);
		}
		for (Map.Entry<String, GroupData> entry : groupsById.entrySet()) {
			GroupData group = entry.getValue();
			if (group == null) {
				continue;
			}
			for (String memberId : group.getMemberIds()) {
				if (getById(memberId) != null) {
					groupIdByWaypointId.put(memberId, entry.getKey());
				}
			}
		}
		unnamedClumpFallbackDirty = true;
	}

	public boolean isEmpty() {
		return waypoints.isEmpty();
	}

	public ResolvedSettings resolveSettings(Waypoint waypoint, WwConfig defaults) {
		boolean renderThroughWalls = defaults.renderThroughWalls;
		int outlineOpacity = defaults.outlineOpacityPercent;
		int fillOpacity = defaults.fillOpacityPercent;
		float outlineThickness = defaults.outlineThickness;
		float iconScale = defaults.iconScale;
		boolean showDistance = defaults.showDistance;

		if (waypoint != null) {
			if (waypoint.hasRenderThroughWallsOverride()) {
				Boolean v = waypoint.getRenderThroughWallsOverride();
				renderThroughWalls = v != null && v;
			}
			if (waypoint.hasOutlineOpacityPercentOverride()) {
				outlineOpacity = waypoint.getOutlineOpacityPercentOverride();
			}
			if (waypoint.hasFillOpacityPercentOverride()) {
				fillOpacity = waypoint.getFillOpacityPercentOverride();
			}
			if (waypoint.hasOutlineThicknessOverride()) {
				outlineThickness = waypoint.getOutlineThicknessOverride();
			}
			if (waypoint.hasIconScaleOverride()) {
				iconScale = waypoint.getIconScaleOverride();
			}
			if (waypoint.hasShowDistanceOverride()) {
				Boolean v = waypoint.getShowDistanceOverride();
				showDistance = v != null && v;
			}
		}

		if (waypoint != null) {
			String groupId = getGroupIdForWaypoint(waypoint.getId());
			if (groupId != null) {
				Waypoint group = getById(groupId);
				if (group != null) {
					if (!waypoint.hasRenderThroughWallsOverride() && group.hasRenderThroughWallsOverride()) {
						Boolean v = group.getRenderThroughWallsOverride();
						renderThroughWalls = v != null && v;
					}
					if (!waypoint.hasOutlineOpacityPercentOverride() && group.hasOutlineOpacityPercentOverride()) {
						outlineOpacity = group.getOutlineOpacityPercentOverride();
					}
					if (!waypoint.hasFillOpacityPercentOverride() && group.hasFillOpacityPercentOverride()) {
						fillOpacity = group.getFillOpacityPercentOverride();
					}
					if (!waypoint.hasOutlineThicknessOverride() && group.hasOutlineThicknessOverride()) {
						outlineThickness = group.getOutlineThicknessOverride();
					}
					if (!waypoint.hasIconScaleOverride() && group.hasIconScaleOverride()) {
						iconScale = group.getIconScaleOverride();
					}
					if (!waypoint.hasShowDistanceOverride() && group.hasShowDistanceOverride()) {
						Boolean v = group.getShowDistanceOverride();
						showDistance = v != null && v;
					}
				}
			}
		}

		return new ResolvedSettings(renderThroughWalls, outlineOpacity, fillOpacity, outlineThickness, iconScale, showDistance);
	}

	public static final class ResolvedSettings {
		public final boolean renderThroughWalls;
		public final int outlineOpacityPercent;
		public final int fillOpacityPercent;
		public final float outlineThickness;
		public final float iconScale;
		public final boolean showDistance;

		private ResolvedSettings(boolean renderThroughWalls, int outlineOpacityPercent, int fillOpacityPercent, float outlineThickness, float iconScale, boolean showDistance) {
			this.renderThroughWalls = renderThroughWalls;
			this.outlineOpacityPercent = outlineOpacityPercent;
			this.fillOpacityPercent = fillOpacityPercent;
			this.outlineThickness = outlineThickness;
			this.iconScale = iconScale;
			this.showDistance = showDistance;
		}
	}
}
