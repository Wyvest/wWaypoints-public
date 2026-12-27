package com.wwaypoints.client;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointDimensionProjectionServiceTest {
	@Test
	void normalWaypointsUseEightBlockConversionIgnoringY() {
		assertEquals(
			new BlockPos(10, 70, -10),
			WaypointDimensionProjectionService.projectPosition(
				new BlockPos(80, 70, -73),
				WaypointDimensionProjectionService.OVERWORLD,
				WaypointDimensionProjectionService.NETHER
			)
		);
		assertEquals(
			new BlockPos(80, 70, -80),
			WaypointDimensionProjectionService.projectPosition(
				new BlockPos(10, 70, -10),
				WaypointDimensionProjectionService.NETHER,
				WaypointDimensionProjectionService.OVERWORLD
			)
		);
	}

	@Test
	void clumpsConvertOriginAndKeepMembersAroundIt() {
		WaypointManager manager = new WaypointManager();
		Waypoint clump = new Waypoint(
			"clump",
			new BlockPos(10, 64, 20),
			"Portal",
			0x336699,
			"minecraft:netherrack",
			false,
			Waypoint.Type.CLUMP
		);
		ClumpData data = new ClumpData("clump");
		data.setOpen(true);
		data.putMember(new ClumpData.Member(new BlockPos(10, 64, 20), "origin", 0x336699, "minecraft:netherrack"));
		data.putMember(new ClumpData.Member(new BlockPos(12, 65, 23), "offset", 0x336699, "minecraft:netherrack"));
		manager.replaceAll(List.of(clump), Map.of("clump", data));

		WaypointManager projected = WaypointDimensionProjectionService.projectManager(
			manager,
			WaypointDimensionProjectionService.NETHER,
			WaypointDimensionProjectionService.OVERWORLD
		);

		Waypoint projectedClump = projected.getById("clump");
		assertNotNull(projectedClump);
		assertEquals(new BlockPos(80, 64, 160), projectedClump.getPosition());

		ClumpData projectedData = projected.getClumpData("clump");
		assertNotNull(projectedData);
		assertTrue(projectedData.contains(new BlockPos(80, 64, 160)));
		assertTrue(projectedData.contains(new BlockPos(82, 65, 163)));
		assertNull(projectedData.getMembersByPos().get(new BlockPos(96, 65, 184)));
	}

	@Test
	void relativeHeightSurvivesProjection() {
		WaypointManager manager = new WaypointManager();
		Waypoint source = new Waypoint("relative", new BlockPos(10, 64, 20), "Base", 0x336699, "minecraft:stone", false, Waypoint.Type.NORMAL);
		source.setDynamicY(true);
		source.setDynamicYOffset(3.5);
		manager.replaceAll(List.of(source), Map.of());

		Waypoint projected = WaypointDimensionProjectionService.projectManager(
			manager, WaypointDimensionProjectionService.NETHER, WaypointDimensionProjectionService.OVERWORLD).getById("relative");

		assertTrue(projected.isDynamicY());
		assertEquals(3.5, projected.getDynamicYOffset());
		assertEquals(new BlockPos(80, 64, 160), projected.getPosition());
		assertEquals(new BlockPos(10, 64, 20), source.getPosition());
	}
}
