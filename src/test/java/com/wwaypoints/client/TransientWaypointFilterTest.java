package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class TransientWaypointFilterTest {
	@Test
	void excludesPartyTreeAndRemovesReferencesFromPersistentContainers() {
		Waypoint persistent = waypoint("persistent-waypoint");
		Waypoint transientWaypoint = waypoint("party-waypoint");
		GroupData persistentGroup = new GroupData("persistent-group");
		persistentGroup.addMember(persistent.getId());
		persistentGroup.addMember(transientWaypoint.getId());
		GroupData transientGroup = new GroupData("party-group");
		FolderData persistentFolder = new FolderData("persistent-folder");
		persistentFolder.addMember(persistent.getId());
		persistentFolder.addMember(transientWaypoint.getId());
		FolderData transientFolder = new FolderData("party-folder");
		ClumpData persistentClump = new ClumpData("persistent-clump");
		ClumpData transientClump = new ClumpData("party-clump");

		TransientWaypointFilter.Snapshot snapshot = TransientWaypointFilter.filter(
			List.of(persistent, transientWaypoint),
			Map.of(persistentClump.getId(), persistentClump, transientClump.getId(), transientClump),
			Map.of(persistentGroup.getId(), persistentGroup, transientGroup.getId(), transientGroup),
			Map.of(persistentFolder.getId(), persistentFolder, transientFolder.getId(), transientFolder),
			Set.of(transientWaypoint.getId(), transientClump.getId(), transientGroup.getId(), transientFolder.getId())
		);

		assertEquals(List.of(persistent), snapshot.waypoints());
		assertEquals(Set.of(persistentClump.getId()), snapshot.clumps().keySet());
		assertEquals(Set.of(persistentGroup.getId()), snapshot.groups().keySet());
		assertEquals(List.of(persistent.getId()), snapshot.groups().get(persistentGroup.getId()).getMemberIds());
		assertEquals(Set.of(persistentFolder.getId()), snapshot.folders().keySet());
		assertEquals(List.of(persistent.getId()), snapshot.folders().get(persistentFolder.getId()).getMemberIds());
	}

	@Test
	void returnsOriginalSnapshotWhenThereIsNoPartyData() {
		List<Waypoint> waypoints = List.of(waypoint("persistent-waypoint"));
		Map<String, ClumpData> clumps = Map.of();
		Map<String, GroupData> groups = Map.of();
		Map<String, FolderData> folders = Map.of();

		TransientWaypointFilter.Snapshot snapshot = TransientWaypointFilter.filter(
			waypoints, clumps, groups, folders, Set.of());

		assertSame(waypoints, snapshot.waypoints());
		assertSame(clumps, snapshot.clumps());
		assertSame(groups, snapshot.groups());
		assertSame(folders, snapshot.folders());
	}

	private static Waypoint waypoint(String id) {
		return new Waypoint(id, BlockPos.ZERO, id, 0x44AAEE, "minecraft:grass_block", false, Waypoint.Type.NORMAL);
	}
}
