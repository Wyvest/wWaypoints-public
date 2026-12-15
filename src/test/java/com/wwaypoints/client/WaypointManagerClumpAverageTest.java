package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class WaypointManagerClumpAverageTest {
	@Test
	void editsInvalidateOnlyTheOwningClumpAndNeverExposeTheCachedResult() {
		var manager = new WaypointManager();
		var clump = new Waypoint("c", BlockPos.ZERO, "Mine", 0, "", false, Waypoint.Type.CLUMP);
		var data = new ClumpData("c");
		manager.replaceAll(List.of(clump), Map.of("c", data));
		assertNull(manager.clumpAverage("c"));
		assertFalse(manager.clumpAverageInto("c", new double[2]));
		var a = new BlockPos(-19, 70, 8);
		var b = new BlockPos(12, 34, -14);
		data.putMember(new ClumpData.Member(a, "", 1, ""));
		data.putMember(new ClumpData.Member(b, "", 2, ""));
		var result = manager.clumpAverage("c");
		assertArrayEquals(new double[]{-3.5, 70, -3}, result);
		result[1] = -80;
		long revision = data.positionRevision();
		data.putMember(new ClumpData.Member(b, "New", 0, ""));
		data.setAllColor(0xAABBCC);
		data.setAllIcon("minecraft:stone");
		data.removeMember(BlockPos.ZERO);
		assertEquals(revision, data.positionRevision());
		assertArrayEquals(new double[]{-3.5, 70, -3}, manager.clumpAverage("c"));
		assertThrows(UnsupportedOperationException.class, () -> data.getMembersByPos().clear());
		data.removeMember(a);
		assertArrayEquals(new double[]{12, 34, -14}, manager.clumpAverage("c"));
		data.clear();
		assertNull(manager.clumpAverage("c"));
		data.putMember(new ClumpData.Member(a, "", 1, ""));
		assertArrayEquals(new double[]{-19, 70, 8}, manager.clumpAverage("c"));
		var replacement = new ClumpData("c");
		replacement.putMember(new ClumpData.Member(BlockPos.ZERO, "", 1, ""));
		manager.replaceAll(List.of(clump), Map.of("c", replacement));
		assertArrayEquals(new double[]{0, 0, 0}, manager.clumpAverage("c"));
	}

	@Test
	void mixedEditsMatchAFullScanAfterEveryOperation() {
		var manager = new WaypointManager();
		var clump = new Waypoint("test", BlockPos.ZERO, "", 0, "", false, Waypoint.Type.CLUMP);
		var data = new ClumpData("test");
		manager.replaceAll(List.of(clump), Map.of("test", data));
		var random = new Random(70411);
		for (int i = 0; i < 1_000; i++) {
			if (i % 113 == 0) {
				data.clear();
			} else if (random.nextInt(3) == 0 && data.size() > 0) {
				var positions = List.copyOf(data.getMembersByPos().keySet());
				data.removeMember(positions.get(random.nextInt(positions.size())));
			} else {
				var pos = new BlockPos(random.nextInt(20) - 13, random.nextInt(6) - 4, random.nextInt(12));
				data.putMember(new ClumpData.Member(pos, "", i, ""));
			}
			if (data.size() == 0) {
				assertNull(manager.clumpAverage("test"));
				continue;
			}
			var positions = data.getMembersByPos().keySet();
			var xs = positions.stream().mapToInt(BlockPos::getX).summaryStatistics();
			var ys = positions.stream().mapToInt(BlockPos::getY).summaryStatistics();
			var zs = positions.stream().mapToInt(BlockPos::getZ).summaryStatistics();
			assertArrayEquals(new double[]{(xs.getMin() + xs.getMax()) / 2.0, ys.getMax(), (zs.getMin() + zs.getMax()) / 2.0},
				manager.clumpAverage("test"), "edit " + i);
		}
	}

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
