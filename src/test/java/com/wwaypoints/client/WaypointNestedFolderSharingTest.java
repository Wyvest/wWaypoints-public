package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointNestedFolderSharingTest {
	@Test
	void sharedFolderSnapshotAndReplacementPreserveNestedTree() {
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
		WaypointManager source = new WaypointManager();
		source.replaceAll(List.of(outer, inner, item), Map.of(), Map.of(), folders);

		WaypointManager target = new WaypointManager();
		String importedRoot = WaypointSharingCodec.replaceSharedFolder(target, null,
			WaypointSharingCodec.snapshotFolder(source, "outer"));

		assertEquals("outer", importedRoot);
		assertEquals("outer", target.getFolderIdForWaypoint("inner"));
		assertEquals(List.of("outer", "inner"), target.getFolderPathForWaypoint("item"));
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
