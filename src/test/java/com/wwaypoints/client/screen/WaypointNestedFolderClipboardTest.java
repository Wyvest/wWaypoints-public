package com.wwaypoints.client.screen;

import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointClipboard;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointNestedFolderClipboardTest {
	@Test
	void pasteKeepsImportedSubtreeAndAttachesOnlyItsRootToCurrentFolder() {
		Waypoint outer = waypoint("outer", Waypoint.Type.FOLDER);
		Waypoint inner = waypoint("inner", Waypoint.Type.FOLDER);
		Waypoint item = waypoint("item", Waypoint.Type.NORMAL);
		FolderData outerData = new FolderData("outer");
		outerData.addMember("inner");
		FolderData innerData = new FolderData("inner");
		innerData.addMember("item");
		Map<String, FolderData> folders = new LinkedHashMap<>();
		folders.put("outer", outerData);
		folders.put("inner", innerData);
		WaypointClipboard.Parsed parsed = new WaypointClipboard.Parsed(
			List.of(outer, inner, item), Map.of(), Map.of(), folders);

		WaypointManager manager = new WaypointManager();
		Waypoint destination = manager.createEmptyFolder("destination", 0xFFFFFF);
		ClipboardImportBatch batch = WaypointClipboardImportService.prepareBatch(parsed, manager);
		manager.replaceAll(batch.newWaypoints, batch.newClumps, batch.newGroups, batch.newFolders);
		WaypointClipboardImportService.attachImportedToScope(manager, batch.imported,
			WaypointMenuNavigation.ScopeType.FOLDER, destination.getId());

		Waypoint importedOuter = byName(batch.imported, "outer");
		Waypoint importedInner = byName(batch.imported, "inner");
		Waypoint importedItem = byName(batch.imported, "item");
		assertEquals(null, manager.getFolderIdForWaypoint(importedOuter.getId()));
		assertEquals(importedOuter.getId(), manager.getFolderIdForWaypoint(importedInner.getId()));
		assertEquals(List.of(importedOuter.getId(), importedInner.getId()),
			manager.getFolderPathForWaypoint(importedItem.getId()));
	}

	private static Waypoint byName(List<Waypoint> waypoints, String name) {
		return waypoints.stream().filter(waypoint -> name.equals(waypoint.getName())).findFirst().orElseThrow();
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
