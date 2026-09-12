package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class WaypointEmptyContainerPersistenceTest {
	@Test
	void sharedFolderKeepsEmptyGroupsAndClumpsThroughRepeatedUpdates() {
		WaypointManager sender = emptyContainers();
		WaypointManager recipient = new WaypointManager();
		var payload = WaypointSharingCodec.snapshotFolder(sender, "root");
		WaypointSharingCodec.replaceSharedFolder(recipient, null, payload);
		assertEmptyContainers(recipient);
		Waypoint group = recipient.getById("group");
		WaypointSharingCodec.replaceSharedFolder(recipient, "root", payload);
		assertSame(group, recipient.getById("group"));
		assertEmptyContainers(recipient);
		assertEquals(WaypointSharingCodec.hash(payload),
			WaypointSharingCodec.hash(WaypointSharingCodec.snapshotFolder(recipient, "root")));
	}

	@Test
	void dimensionSerializationKeepsEmptyContainersAndPrunesInvalidMemberReferences() {
		WaypointManager sender = emptyContainers();
		sender.getGroupData("group").addMember("missing-waypoint");
		var payload = WaypointStorageSerializer.buildRoot(sender.getWaypoints(), sender.getClumpsByIdInternal(),
			sender.getGroupsByIdInternal(), sender.getFoldersByIdInternal(), Set.of(), Set.of(), List.of());
		var loaded = WaypointStorageV10Reader.loadV10(payload);
		WaypointManager restored = new WaypointManager();
		restored.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
		assertEmptyContainers(restored);
	}

	@Test
	void oneTimeEmptyGroupCanBeImported() {
		WaypointManager sender = emptyContainers();
		var payload = WaypointSharingCodec.snapshotWaypoint(sender, sender.getById("group"));
		WaypointManager recipient = new WaypointManager();
		Waypoint imported = WaypointSharingCodec.importOneTime(recipient, payload, "empty-group");
		assertNotNull(imported);
		assertEquals(Waypoint.Type.GROUP, imported.getType());
		assertEquals(0, recipient.getGroupData(imported.getId()).size());
	}

	private static WaypointManager emptyContainers() {
		WaypointManager manager = new WaypointManager();
		Waypoint root = manager.createWaypointWithId("root", BlockPos.ZERO, "Party Folder", 0x55AAEE,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		Waypoint group = manager.createWaypointWithId("group", new BlockPos(41080, 100, 0), "Empty group", 0x55AAEE,
			"minecraft:grass_block", false, Waypoint.Type.GROUP);
		Waypoint clump = manager.createWaypointWithId("clump", new BlockPos(4, 64, 8), "Empty clump", 0x55AAEE,
			"minecraft:grass_block", false, Waypoint.Type.CLUMP);
		manager.addMemberToFolder(root, group);
		manager.addMemberToFolder(root, clump);
		return manager;
	}

	private static void assertEmptyContainers(WaypointManager manager) {
		assertNotNull(manager.getById("group"));
		assertNotNull(manager.getById("clump"));
		assertEquals(0, manager.getGroupData("group").size());
		assertEquals(0, manager.getClumpData("clump").size());
		assertEquals("root", manager.getFolderIdForWaypoint("group"));
		assertEquals("root", manager.getFolderIdForWaypoint("clump"));
		assertEquals(new BlockPos(41080, 100, 0), manager.getById("group").getPosition());
	}
}
