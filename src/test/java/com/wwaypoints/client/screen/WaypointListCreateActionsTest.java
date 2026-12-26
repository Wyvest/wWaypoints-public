package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class WaypointListCreateActionsTest {
	@Test
	void newBlockJoinsOnlyAnEditableClumpInTheOpenScope() {
		WaypointManager manager = new WaypointManager();
		BlockPos clumpPos = new BlockPos(10, 64, 10);
		Waypoint clump = manager.createWaypoint(clumpPos, "Clump", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.CLUMP);
		ClumpData data = manager.getClumpData(clump.getId());
		data.putMember(new ClumpData.Member(clumpPos, "", 0xFFFFFF, "minecraft:stone"));
		data.setOpen(true);
		Waypoint folder = manager.createEmptyFolder("Folder", 0xFFFFFF);
		manager.addMemberToFolder(folder, clump);
		Function<Waypoint, String> denial = waypoint -> manager.isLockedIncludingContainers(waypoint) ? "locked" : null;

		var open = WaypointListCreateActions.adjacentClumpJoin(manager, clumpPos.above(), id -> true, denial);
		assertSame(clump, open.clump());
		assertNull(open.denial());

		folder.setLocked(true);
		assertEquals("locked",
			WaypointListCreateActions.adjacentClumpJoin(manager, clumpPos.above(), id -> true, denial).denial());

		var outside = WaypointListCreateActions.adjacentClumpJoin(manager, clumpPos.above(), id -> false, denial);
		assertNull(outside.clump());
		assertNull(outside.denial());
	}
}
