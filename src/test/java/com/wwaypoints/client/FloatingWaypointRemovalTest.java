package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FloatingWaypointRemovalTest {
	private final WaypointManager manager = new WaypointManager();
	private final Vec3 from = new Vec3(0.5, 70.5, 0.5);
	private final Vec3 to = from.add(0, 0, 16);

	private Waypoint waypoint(int z) {
		return manager.createWaypoint(new BlockPos(0, 70, z), "", 0, "", false, Waypoint.Type.NORMAL);
	}

	@Test
	void selectsNearestAirWaypointBeforeBlockBehindIt() {
		Waypoint behind = waypoint(5);
		Waypoint front = waypoint(3);
		assertEquals(front.getPosition(), FloatingWaypointRemoval.find(manager, from, to,
			pos -> !pos.equals(behind.getPosition()), w -> true));
		assertTrue(FloatingWaypointRemoval.remove(manager, front.getPosition(), w -> true));
		assertSame(behind, manager.getById(behind.getId()));
		assertNull(FloatingWaypointRemoval.find(manager, from, to, pos -> false, w -> true));
	}

	@Test
	void respectsOcclusionRangeAndAim() {
		waypoint(5);
		waypoint(18);
		assertNull(FloatingWaypointRemoval.find(manager, from, from.add(0, 0, 4), pos -> true, w -> true));
		assertNull(FloatingWaypointRemoval.find(manager, from, from.add(16, 0, 0), pos -> true, w -> true));
		FloatingWaypointRemoval.remove(manager, new BlockPos(0, 70, 5), w -> true);
		assertNull(FloatingWaypointRemoval.find(manager, from, to, pos -> true, w -> true));
	}

	@Test
	void removingMissingTargetNeverCreatesOrAddsToAdjacentClump() {
		Waypoint target = waypoint(3);
		Waypoint clump = manager.createWaypoint(new BlockPos(0, 70, 4), "", 0, "", false, Waypoint.Type.CLUMP);
		manager.addMemberToClump(clump, new BlockPos(0, 70, 4), "");
		assertTrue(FloatingWaypointRemoval.remove(manager, target.getPosition(), w -> true));
		assertFalse(FloatingWaypointRemoval.remove(manager, target.getPosition(), w -> true));
		assertEquals(1, manager.getWaypoints().size());
		assertEquals(1, manager.getClumpData(clump.getId()).size());
		assertFalse(manager.getClumpData(clump.getId()).contains(target.getPosition()));
	}

	@Test
	void preservesLocksAndScope() {
		Waypoint target = waypoint(3);
		assertNull(FloatingWaypointRemoval.find(manager, from, to, pos -> true, w -> false));
		assertFalse(FloatingWaypointRemoval.remove(manager, target.getPosition(), w -> false));
		target.setLocked(true);
		assertFalse(FloatingWaypointRemoval.remove(manager, target.getPosition(), w -> true));
		assertSame(target, manager.getById(target.getId()));
	}

	@Test
	void removesOpenClumpMemberAndCleansUpEmptyClump() {
		BlockPos pos = new BlockPos(0, 70, 3);
		Waypoint clump = manager.createWaypoint(pos, "", 0, "", false, Waypoint.Type.CLUMP);
		manager.addMemberToClump(clump, pos, "");
		manager.setClumpOpen(clump.getId(), false);
		assertNull(FloatingWaypointRemoval.find(manager, from, to, p -> true, w -> true));
		assertFalse(FloatingWaypointRemoval.remove(manager, pos, w -> true));
		manager.setClumpOpen(clump.getId(), true);
		assertEquals(pos, FloatingWaypointRemoval.find(manager, from, to, p -> true, w -> true));
		assertTrue(FloatingWaypointRemoval.remove(manager, pos, w -> true));
		assertNull(manager.getById(clump.getId()));
	}

	@Test
	void canRemoveWaypointContainingEyeAndAtNegativeCoordinates() {
		Waypoint target = waypoint(0);
		assertEquals(target.getPosition(), FloatingWaypointRemoval.find(manager, from, to, p -> true, w -> true));
		BlockPos negative = new BlockPos(-3, 70, -3);
		manager.createWaypoint(negative, "", 0, "", false, Waypoint.Type.NORMAL);
		assertEquals(negative, FloatingWaypointRemoval.find(manager,
			new Vec3(-0.5, 70.5, -0.5), new Vec3(-5, 70.5, -5), p -> true, w -> true));
	}

	@Test
	void preservesWaypointsInsideALockedFolder() {
		Waypoint target = waypoint(3);
		Waypoint folder = manager.createEmptyFolder("Locked", 0);
		assertTrue(manager.addMemberToFolder(folder, target));
		folder.setLocked(true);
		assertFalse(FloatingWaypointRemoval.remove(manager, target.getPosition(), w -> true));
		assertSame(target, manager.getById(target.getId()));
		folder.setLocked(false);
		assertTrue(FloatingWaypointRemoval.remove(manager, target.getPosition(), w -> true));
	}
}
