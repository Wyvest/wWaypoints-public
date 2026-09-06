package com.wwaypoints.client.screen;

import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointListTreeModelTest {
	@Test
	void rendersNestedFoldersOnceWithIncreasingIndent() {
		Waypoint outer = waypoint("outer", Waypoint.Type.FOLDER);
		Waypoint inner = waypoint("inner", Waypoint.Type.FOLDER);
		Waypoint item = waypoint("item", Waypoint.Type.NORMAL);
		Waypoint loose = waypoint("loose", Waypoint.Type.NORMAL);
		FolderData outerData = new FolderData("outer");
		outerData.addMember("loose");
		outerData.addMember("inner");
		FolderData innerData = new FolderData("inner");
		innerData.addMember("item");
		Map<String, FolderData> folders = new LinkedHashMap<>();
		folders.put("outer", outerData);
		folders.put("inner", innerData);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(outer, inner, item, loose), Map.of(), Map.of(), folders);

		List<ListEntry> entries = build(manager, Set.of());
		assertEquals(List.of("outer", "inner", "item", "loose"), entries.stream().map(e -> e.waypoint.getId()).toList());
		assertEquals(List.of(0, 1, 2, 1), entries.stream().map(e -> e.indent).toList());

		entries = build(manager, Set.of("inner"));
		assertEquals(List.of("outer", "inner", "loose"), entries.stream().map(e -> e.waypoint.getId()).toList());
	}

	private static List<ListEntry> build(WaypointManager manager, Set<String> foldedFolders) {
		return WaypointListTreeModel.buildEntries(manager, Set.of("outer", "inner", "item", "loose"), Set.of(),
			foldedFolders, Set.of(), Set.of(), WaypointMenuNavigation.ScopeType.ROOT, null,
			false, false, false, BlockPos.ZERO, new double[3]);
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
