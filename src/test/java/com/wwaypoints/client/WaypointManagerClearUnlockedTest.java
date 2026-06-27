package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class WaypointManagerClearUnlockedTest {
	@Test
	void clearUnlockedKeepsUnlockedFoldersWhenNothingIsLocked() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		Waypoint normal = waypoint("normal", Waypoint.Type.NORMAL);
		WaypointManager manager = manager(List.of(folder, normal), Map.of(folder.getId(), new FolderData(folder.getId())));

		manager.clearUnlocked();

		assertNotNull(manager.getById("folder"));
		assertNull(manager.getById("normal"));
		assertEquals(List.of("folder"), manager.getWaypoints().stream().map(Waypoint::getId).toList());
	}

	@Test
	void clearUnlockedRemovesUnlockedFolderMembersButKeepsFolder() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		Waypoint member = waypoint("member", Waypoint.Type.NORMAL);
		FolderData folderData = new FolderData(folder.getId());
		folderData.addMember(member.getId());
		WaypointManager manager = manager(List.of(folder, member), Map.of(folder.getId(), folderData));

		manager.clearUnlocked();

		assertNotNull(manager.getById("folder"));
		assertNull(manager.getById("member"));
		assertEquals(List.of(), manager.getFolderData("folder").getMemberIds());
	}

	@Test
	void clearUnlockedInTagKeepsUnlockedFolders() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		Waypoint normal = waypoint("normal", Waypoint.Type.NORMAL);
		WaypointManager manager = manager(List.of(folder, normal), Map.of(folder.getId(), new FolderData(folder.getId())));

		manager.clearUnlockedInTag(null);

		assertNotNull(manager.getById("folder"));
		assertNull(manager.getById("normal"));
	}

	private static WaypointManager manager(List<Waypoint> waypoints, Map<String, FolderData> folders) {
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(waypoints, Map.of(), Map.of(), folders);
		return manager;
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
