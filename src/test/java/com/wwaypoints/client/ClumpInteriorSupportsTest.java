package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class ClumpInteriorSupportsTest {
	private static final List<AABB> SCAFFOLD = List.of(
		new AABB(0, 0.875, 0, 1, 1, 1),
		new AABB(0, 0, 0, 0.125, 0.875, 0.125),
		new AABB(0.875, 0, 0, 1, 0.875, 0.125),
		new AABB(0, 0, 0.875, 0.125, 0.875, 1),
		new AABB(0.875, 0, 0.875, 1, 0.875, 1));

	@Test
	void removesOnlyFourInnerLegsOfTwoByTwoPlatform() {
		Map<BlockPos, List<AABB>> members = platform();
		var boxes = ClumpInteriorSupports.outlineBoxes(members);
		assertEquals(16, boxes.size());
		assertFalse(boxes.stream().anyMatch(b -> b.minY == 0 && b.minX >= 0.875 && b.maxX <= 1.125
			&& b.minZ >= 0.875 && b.maxZ <= 1.125));
		assertTrue(boxes.contains(SCAFFOLD.get(1)), "Perimeter legs retain their actual shape");
		var edges = ClumpModelOutline.build(boxes);
		assertTrue(edges.stream().anyMatch(e -> e.y1() != e.y2() && e.x1() == 0.127),
			"The inner face of an exposed perimeter leg must remain model-shaped");
		assertEquals(5, members.get(BlockPos.ZERO).size(), "Original fill geometry is untouched");
	}

	@Test
	void handlesVoxelShapeDecompositionWithoutRemovingDeckCorners() {
		var shape = net.minecraft.world.phys.shapes.Shapes.empty();
		for (AABB box : SCAFFOLD) shape = net.minecraft.world.phys.shapes.Shapes.or(shape,
			net.minecraft.world.phys.shapes.Shapes.create(box));
		var boxes = shape.toAabbs();
		var members = platform();
		members.replaceAll((pos, ignored) -> boxes);
		var outline = ClumpInteriorSupports.outlineBoxes(members);
		assertFalse(outline.stream().anyMatch(b -> b.minY == 0 && b.minX >= 0.875 && b.maxX <= 1.125
			&& b.minZ >= 0.875 && b.maxZ <= 1.125));
		assertTrue(outline.stream().anyMatch(b -> b.contains(0.95, 0.95, 0.95)));
	}

	@Test
	void missingDiagonalKeepsLegsAtConcaveBoundary() {
		var members = platform();
		members.remove(new BlockPos(1, 0, 1));
		assertEquals(15, ClumpInteriorSupports.outlineBoxes(members).size());
	}

	@Test
	void singleScaffoldAndCentralFencePostsRetainAllDetails() {
		assertEquals(SCAFFOLD, ClumpInteriorSupports.outlineBoxes(Map.of(BlockPos.ZERO, SCAFFOLD)));
		var fence = List.of(new AABB(0.375, 0, 0.375, 0.625, 1, 0.625));
		var members = platform();
		members.replaceAll((pos, ignored) -> fence);
		assertEquals(4, ClumpInteriorSupports.outlineBoxes(members).size());
	}

	private static Map<BlockPos, List<AABB>> platform() {
		Map<BlockPos, List<AABB>> members = new HashMap<>();
		for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) members.put(new BlockPos(x, 0, z), SCAFFOLD);
		return members;
	}
}
