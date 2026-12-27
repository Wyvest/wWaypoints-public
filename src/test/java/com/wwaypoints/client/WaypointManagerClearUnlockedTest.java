package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointManagerClearUnlockedTest {
	@Test
	void clearUnlockedKeepsUnlockedFoldersWhenNothingIsLocked() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		Waypoint normal = waypoint("normal", Waypoint.Type.NORMAL);
		WaypointManager manager = manager(List.of(folder, normal), Map.of(folder.getId(), new FolderData(folder.getId())));

		manager.clearUnlocked(waypoint -> true);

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

		manager.clearUnlocked(waypoint -> true);

		assertNotNull(manager.getById("folder"));
		assertNull(manager.getById("member"));
		assertEquals(List.of(), manager.getFolderData("folder").getMemberIds());
	}

	@Test
	void clearUnlockedKeepsMembersOfLockedFolder() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		folder.setLocked(true);
		Waypoint member = waypoint("member", Waypoint.Type.NORMAL);
		Waypoint outside = waypoint("outside", Waypoint.Type.NORMAL);
		FolderData folderData = new FolderData(folder.getId());
		folderData.addMember(member.getId());
		WaypointManager manager = manager(List.of(folder, member, outside), Map.of(folder.getId(), folderData));

		manager.clearUnlocked(waypoint -> true);

		assertNotNull(manager.getById("folder"));
		assertNotNull(manager.getById("member"));
		assertNull(manager.getById("outside"));
		assertEquals(List.of("member"), manager.getFolderData("folder").getMemberIds());
	}

	@Test
	void clearUnlockedKeepsMembersOfGroupInsideLockedFolder() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		folder.setLocked(true);
		Waypoint group = waypoint("group", Waypoint.Type.GROUP);
		Waypoint member = waypoint("member", Waypoint.Type.NORMAL);
		Waypoint outside = waypoint("outside", Waypoint.Type.NORMAL);
		FolderData folderData = new FolderData(folder.getId());
		folderData.addMember(group.getId());
		GroupData groupData = new GroupData(group.getId());
		groupData.addMember(member.getId());
		WaypointManager manager = manager(
			List.of(folder, group, member, outside),
			Map.of(group.getId(), groupData),
			Map.of(folder.getId(), folderData)
		);

		manager.clearUnlocked(waypoint -> true);

		assertNotNull(manager.getById("folder"));
		assertNotNull(manager.getById("group"));
		assertNotNull(manager.getById("member"));
		assertNull(manager.getById("outside"));
		assertEquals(List.of("group"), manager.getFolderData("folder").getMemberIds());
		assertEquals(List.of("member"), manager.getGroupData("group").getMemberIds());
	}

	@Test
	void clearUnlockedKeepsUnlockedFolders() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		Waypoint normal = waypoint("normal", Waypoint.Type.NORMAL);
		WaypointManager manager = manager(List.of(folder, normal), Map.of(folder.getId(), new FolderData(folder.getId())));

		manager.clearUnlocked(waypoint -> true);

		assertNotNull(manager.getById("folder"));
		assertNull(manager.getById("normal"));
	}

	@Test
	void clearUnlockedKeepsUnlockedWaypointsThePlayerCannotEdit() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		Waypoint readOnly = waypoint("read-only", Waypoint.Type.NORMAL);
		Waypoint local = waypoint("local", Waypoint.Type.NORMAL);
		FolderData folderData = new FolderData(folder.getId());
		folderData.addMember(readOnly.getId());
		WaypointManager manager = manager(List.of(folder, readOnly, local), Map.of(folder.getId(), folderData));

		assertTrue(manager.hasUnlocked(waypoint -> waypoint != readOnly));
		manager.clearUnlocked(waypoint -> waypoint != readOnly);
		assertFalse(manager.hasUnlocked(waypoint -> waypoint != readOnly));

		assertNotNull(manager.getById("read-only"));
		assertNull(manager.getById("local"));
		assertEquals(List.of("read-only"), manager.getFolderData("folder").getMemberIds());
	}

	private static WaypointManager manager(List<Waypoint> waypoints, Map<String, FolderData> folders) {
		return manager(waypoints, Map.of(), folders);
	}

	private static WaypointManager manager(List<Waypoint> waypoints, Map<String, GroupData> groups, Map<String, FolderData> folders) {
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(waypoints, Map.of(), groups, folders);
		return manager;
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
