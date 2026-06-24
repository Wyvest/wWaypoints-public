package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class ClipboardImportBatch {
	final List<Waypoint> newWaypoints;
	final Map<String, ClumpData> newClumps;
	final Map<String, GroupData> newGroups;
	final Map<String, FolderData> newFolders;
	final Map<String, String> idMap = new HashMap<>();
	final Map<String, Waypoint> newWaypointById = new HashMap<>();
	final List<Waypoint> imported = new ArrayList<>();
	int skippedOverlapCount;

	ClipboardImportBatch(WaypointManager manager) {
		newWaypoints = new ArrayList<>(manager.getInternal());
		newClumps = new HashMap<>(manager.getClumpsByIdInternal());
		newGroups = new HashMap<>(manager.getGroupsByIdInternal());
		newFolders = new HashMap<>(manager.getFoldersByIdInternal());
	}
}
