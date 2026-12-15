package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class UndoState {
	final WaypointUndoHistoryStore.Context context = WaypointUndoHistoryStore.currentContext();
	final Object historyIdentity = WaypointUndoHistoryStore.current().identity;
	final List<Waypoint> waypoints;
	final Map<String, ClumpData> clumpsById;
	final Map<String, GroupData> groupsById;
	final Map<String, FolderData> foldersById;
	final long externalRevision;
	final String selectedId;
	final Set<String> multiSelectedIds;
	final double listScroll;
	final double detailsScroll;
	final String searchText;

	UndoState(
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById,
		long externalRevision,
		String selectedId,
		Set<String> multiSelectedIds,
		double listScroll,
		double detailsScroll,
		String searchText
	) {
		this.waypoints = waypoints != null ? waypoints : List.of();
		this.clumpsById = clumpsById != null ? clumpsById : Map.of();
		this.groupsById = groupsById != null ? groupsById : Map.of();
		this.foldersById = foldersById != null ? foldersById : Map.of();
		this.externalRevision = externalRevision;
		this.selectedId = selectedId;
		this.multiSelectedIds = multiSelectedIds != null ? multiSelectedIds : Set.of();
		this.listScroll = listScroll;
		this.detailsScroll = detailsScroll;
		this.searchText = searchText;
	}
}
