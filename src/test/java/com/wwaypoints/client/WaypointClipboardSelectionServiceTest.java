package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class WaypointClipboardSelectionServiceTest {
	@Test
	void expandsNestedFolderAndGroupInWaypointOrder() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		Waypoint group = waypoint("group", Waypoint.Type.GROUP);
		Waypoint first = waypoint("first", Waypoint.Type.NORMAL);
		Waypoint second = waypoint("second", Waypoint.Type.NORMAL);
		FolderData folderData = new FolderData(folder.getId());
		folderData.addMember(group.getId());
		folderData.addMember(second.getId());
		GroupData groupData = new GroupData(group.getId());
		groupData.addMember(first.getId());
		List<Waypoint> all = List.of(second, folder, first, group);

		WaypointClipboardSelectionService.Payload payload = WaypointClipboardSelectionService.buildPayload(
			List.of(folder),
			all,
			Map.of(),
			Map.of(group.getId(), groupData),
			Map.of(folder.getId(), folderData)
		);

		assertNotNull(payload);
		assertEquals(Set.of("folder", "group", "first", "second"), payload.ids());
		assertEquals(4, payload.count());
		WaypointClipboard.Parsed parsed = WaypointClipboard.parse(payload.json());
		assertNotNull(parsed);
		assertEquals(List.of("second", "folder", "first", "group"), parsed.waypoints().stream().map(Waypoint::getId).toList());
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "", false, type);
	}
}
