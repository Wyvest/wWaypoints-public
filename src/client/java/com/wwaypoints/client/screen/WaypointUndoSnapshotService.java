package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.WaypointDataRevision;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;

final class WaypointUndoSnapshotService {
	private WaypointUndoSnapshotService() {
	}

	static UndoState capture(
		WaypointManager manager,
		String selectedId,
		Set<String> multiSelectedIds,
		double listScroll,
		double detailsScroll,
		String searchText
	) {
		List<Waypoint> waypoints = new ArrayList<>(manager.getInternal().size());
		for (Waypoint wp : manager.getInternal()) {
			if (wp != null) waypoints.add(new Waypoint(wp.getId(), wp));
		}

		Map<String, ClumpData> clumps = new HashMap<>();
		for (Map.Entry<String, ClumpData> e : manager.getClumpsByIdInternal().entrySet()) {
			if (e.getKey() == null || e.getValue() == null) continue;
			clumps.put(e.getKey(), copyClumpData(e.getValue()));
		}

		Map<String, GroupData> groups = new HashMap<>();
		for (Map.Entry<String, GroupData> e : manager.getGroupsByIdInternal().entrySet()) {
			if (e.getKey() == null || e.getValue() == null) continue;
			groups.put(e.getKey(), copyGroupData(e.getValue()));
		}

		Map<String, FolderData> folders = new HashMap<>();
		for (Map.Entry<String, FolderData> e : manager.getFoldersByIdInternal().entrySet()) {
			if (e.getKey() == null || e.getValue() == null) continue;
			folders.put(e.getKey(), copyFolderData(e.getValue()));
		}

		return new UndoState(
			waypoints,
			clumps,
			groups,
			folders,
			WaypointDataRevision.externalRevision(),
			selectedId,
			new HashSet<>(multiSelectedIds),
			listScroll,
			detailsScroll,
			searchText
		);
	}

	private static ClumpData copyClumpData(ClumpData src) {
		ClumpData dst = new ClumpData(src.getId());
		dst.copyStorageBaselineFrom(src);
		dst.setOpen(src.isOpen());
		for (ClumpData.Member m : src.getMembersByPos().values()) {
			if (m == null || m.pos() == null) continue;
			// Plain members are immutable. Mutable positions and model boxes still need independent copies.
			BlockPos pos = m.pos().immutable();
			dst.putMember(pos == m.pos() && m.blockModelShape() == null
				? m : new ClumpData.Member(pos, m.name(), m.color(), m.iconId(), m.blockModelShape()));
		}
		return dst;
	}

	private static GroupData copyGroupData(GroupData src) {
		GroupData dst = new GroupData(src.getId());
		for (String id : src.getMemberIds()) {
			dst.addMember(id);
		}
		return dst;
	}

	private static FolderData copyFolderData(FolderData src) {
		FolderData dst = new FolderData(src.getId());
		for (String id : src.getMemberIds()) {
			dst.addMember(id);
		}
		return dst;
	}
}
