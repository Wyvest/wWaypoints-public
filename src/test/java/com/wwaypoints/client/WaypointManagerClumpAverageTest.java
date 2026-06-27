package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class WaypointManagerClumpAverageTest {
	@Test
	void clumpAverageCentersXZAndUsesHighestMemberY() {
		WaypointManager manager = new WaypointManager();
		Waypoint clump = new Waypoint("clump", BlockPos.ZERO, "Clump", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.CLUMP);
		ClumpData data = new ClumpData(clump.getId());
		data.putMember(new ClumpData.Member(new BlockPos(0, 64, 0), "", 0xFFFFFF, "minecraft:stone"));
		data.putMember(new ClumpData.Member(new BlockPos(10, 90, 6), "", 0xFFFFFF, "minecraft:stone"));
		data.putMember(new ClumpData.Member(new BlockPos(4, 70, 3), "", 0xFFFFFF, "minecraft:stone"));
		manager.replaceAll(List.of(clump), Map.of(clump.getId(), data), Map.of(), Map.of());

		double[] average = manager.clumpAverage(clump.getId());

		assertNotNull(average);
		assertEquals(5.0, average[0], 0.0001);
		assertEquals(90.0, average[1], 0.0001);
		assertEquals(3.0, average[2], 0.0001);
	}
}
