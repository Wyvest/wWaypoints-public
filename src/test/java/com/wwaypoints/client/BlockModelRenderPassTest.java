package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BlockModelRenderPassTest {
	private static final BlockPos SHARED = new BlockPos(-17, 65, 100);
	private static final BlockPos MEMBER = new BlockPos(50, -10, 12);

	@Test
	void preservesNormalPriorityAndListOrderEvenForOverlapsAndReordering() {
		var manager = fixture();
		try (var ignored = BlockModelRenderPass.begin()) {
			checkAgainstLinearLookup(manager);
			assertSame(manager.getById("first"), BlockModelRenderPass.ownerAt(manager, SHARED));
			assertSame(manager.getById("a"), BlockModelRenderPass.ownerAt(manager, MEMBER));
		}
		Collections.reverse(manager.getInternal());
		try (var ignored = BlockModelRenderPass.begin()) {
			checkAgainstLinearLookup(manager);
			assertSame(manager.getById("second"), BlockModelRenderPass.ownerAt(manager, SHARED));
			assertSame(manager.getById("b"), BlockModelRenderPass.ownerAt(manager, MEMBER));
		}
	}

	@Test
	void rebuildsAfterMovesClumpChangesAndSameIdReplacement() {
		var manager = fixture();
		try (var ignored = BlockModelRenderPass.begin()) {
			checkAgainstLinearLookup(manager);
		}
		manager.getById("first").setPosition(new BlockPos(0, 6000, 0));
		manager.removeWaypoint(manager.getById("second"));
		manager.getClumpData("a").removeMember(MEMBER);
		manager.getClumpData("b").putMember(member(BlockPos.ZERO));
		try (var ignored = BlockModelRenderPass.begin()) {
			checkAgainstLinearLookup(manager);
			assertSame(manager.getById("a"), BlockModelRenderPass.ownerAt(manager, SHARED));
			assertSame(manager.getById("b"), BlockModelRenderPass.ownerAt(manager, MEMBER));
			assertSame(manager.getById("b"), BlockModelRenderPass.ownerAt(manager, BlockPos.ZERO));
		}
		var replacement = fixture();
		manager.replaceAll(replacement.getWaypoints(), replacement.getClumpsByIdInternal());
		try (var ignored = BlockModelRenderPass.begin()) {
			checkAgainstLinearLookup(manager);
			assertSame(replacement.getById("first"), BlockModelRenderPass.ownerAt(manager, SHARED));
			assertNull(BlockModelRenderPass.ownerAt(manager, BlockPos.ZERO));
		}
	}

	@Test
	void nestedRendersAndFailuresCannotLeakAnOwnerToAnotherManagerOrOutsideRendering() {
		var first = fixture();
		var second = fixture();
		assertThrows(IllegalStateException.class, () -> {
			try (var outer = BlockModelRenderPass.begin()) {
				checkAgainstLinearLookup(first);
				try (var inner = BlockModelRenderPass.begin()) {
					checkAgainstLinearLookup(second);
				}
				checkAgainstLinearLookup(first);
				throw new IllegalStateException("draw interrupted");
			}
		});
		first.getById("first").setPosition(BlockPos.ZERO);
		assertSame(first.getById("second"), BlockModelRenderPass.ownerAt(first, SHARED));
		first.getById("second").setPosition(BlockPos.ZERO);
		assertSame(first.getById("a"), BlockModelRenderPass.ownerAt(first, SHARED));
	}

	@Test
	void repeatedModelsKeepSavedAndLiveBoundsSeparate() {
		var tall = Shapes.box(0.25, 0, 0.25, 0.75, 1.5, 0.75);
		var half = Shapes.box(0, 0, 0, 1, 0.5, 1);
		try (var ignored = BlockModelRenderPass.begin()) {
			var first = BlockModelRenderPass.capture(tall);
			assertSame(first, BlockModelRenderPass.capture(tall));
			assertEquals(1.5, tall.bounds().maxY);
			var restored = BlockModelRenderPass.restore(first);
			assertEquals(1.0, restored.bounds().maxY);
			assertSame(restored, BlockModelRenderPass.restore(first.copy()));
			assertEquals(0.5, BlockModelRenderPass.restore(BlockModelRenderPass.capture(half)).bounds().maxY);
			assertEquals(1.0, BlockModelRenderPass.restore(first).bounds().maxY);
		}
	}

	@Test
	void boundsAndHighlightBoxesTrackTheCurrentShapeAndKeepItsFullHeight() {
		var tall = Shapes.box(0.25, 0, 0.25, 0.75, 1.5, 0.75);
		var stairs = Shapes.or(Shapes.box(0, 0, 0, 1, 0.5, 1), Shapes.box(0, 0.5, 0, 0.5, 1, 1));
		try (var outer = BlockModelRenderPass.begin()) {
			var boxes = BlockModelRenderPass.boxes(tall);
			var bounds = BlockModelRenderPass.bounds(tall);
			assertSame(boxes, BlockModelRenderPass.boxes(tall));
			assertSame(bounds, BlockModelRenderPass.bounds(tall));
			assertEquals(1.5, bounds.maxY);
			try (var inner = BlockModelRenderPass.begin()) {
				assertEquals(stairs.toAabbs(), BlockModelRenderPass.boxes(stairs));
				assertEquals(stairs.bounds(), BlockModelRenderPass.bounds(stairs));
			}
			var saved = BlockModelRenderPass.restore(BlockModelRenderPass.capture(tall));
			assertEquals(1.0, BlockModelRenderPass.bounds(saved).maxY);
			assertEquals(1.0, BlockModelRenderPass.boxes(saved).get(0).maxY);
			assertEquals(bounds, BlockModelRenderPass.bounds(tall));
			assertEquals(boxes, BlockModelRenderPass.boxes(tall));
		}
		assertEquals(stairs.toAabbs(), BlockModelRenderPass.boxes(stairs));
		assertEquals(tall.bounds(), BlockModelRenderPass.bounds(tall));
	}

	@Test
	void interleavedModelsShareTheirOwnConversionsOnlyUntilTheEndOfThePass() {
		var slab = Shapes.box(0, 0, 0, 1, 0.5, 1);
		var stairs = Shapes.or(slab, Shapes.box(0, 0.5, 0, 0.5, 1, 1));
		BlockModelShape first;
		try (var ignored = BlockModelRenderPass.begin()) {
			first = BlockModelRenderPass.capture(stairs);
			var boxes = BlockModelRenderPass.boxes(stairs);
			var bounds = BlockModelRenderPass.bounds(stairs);
			var restored = BlockModelRenderPass.restore(first);
			var other = BlockModelRenderPass.capture(slab);
			assertEquals(0.5, BlockModelRenderPass.bounds(slab).maxY);
			assertEquals(slab.toAabbs(), BlockModelRenderPass.boxes(slab));
			assertEquals(0.5, BlockModelRenderPass.restore(other).bounds().maxY);
			assertSame(first, BlockModelRenderPass.capture(stairs));
			assertSame(restored, BlockModelRenderPass.restore(first.copy()));
			assertSame(boxes, BlockModelRenderPass.boxes(stairs));
			assertSame(bounds, BlockModelRenderPass.bounds(stairs));
		}
		try (var ignored = BlockModelRenderPass.begin()) {
			assertNotSame(first, BlockModelRenderPass.capture(stairs));
		}
	}

	@Test
	void repeatedLiveAndSavedShapesSurviveAVariedPalette() {
		var firstShape = Shapes.or(Shapes.box(0, 0, 0, 1, 0.5, 1), Shapes.box(0, 0.5, 0, 0.5, 1, 1));
		try (var ignored = BlockModelRenderPass.begin()) {
			var first = BlockModelRenderPass.capture(firstShape);
			var restored = BlockModelRenderPass.restore(first);
			var boxes = BlockModelRenderPass.boxes(firstShape);
			var surface = BlockModelRenderPass.standaloneSurface(boxes);
			var lines = surface.outline();
			for (int i = 1; i < 48; i++) {
				var shape = Shapes.box(0, 0, 0, 1, i / 64.0, 1);
				var snapshot = BlockModelRenderPass.capture(shape);
				assertEquals(shape.bounds(), BlockModelRenderPass.restore(snapshot).bounds());
			}
			assertSame(first, BlockModelRenderPass.capture(firstShape));
			assertSame(restored, BlockModelRenderPass.restore(first.copy()));
			assertSame(boxes, BlockModelRenderPass.boxes(firstShape));
			assertSame(lines, BlockModelRenderPass.standaloneSurface(boxes).outline());
		}
	}

	@Test
	void savedModelsWithMatchingHashesStillRequireEqualCoordinates() {
		var first = BlockModelShape.fromVoxelShape(Shapes.box(0, 0, 0, 1, 0.75, 1));
		var second = first.copy();
		// Flip the same bit in both halves of the double to keep Double.hashCode unchanged.
		double otherHeight = Double.longBitsToDouble(Double.doubleToLongBits(0.75) ^ 0x0001000000010000L);
		second.boxes.get(0).maxY = otherHeight;
		assertEquals(Double.hashCode(0.75), Double.hashCode(otherHeight));
		assertNotEquals(0.75, otherHeight);
		try (var ignored = BlockModelRenderPass.begin()) {
			var shape = BlockModelRenderPass.restore(first);
			assertEquals(second.toVoxelShape().bounds(), BlockModelRenderPass.restore(second).bounds());
			assertNotEquals(shape.bounds(), BlockModelRenderPass.restore(second).bounds());
			assertSame(shape, BlockModelRenderPass.restore(first.copy()));
		}
	}

	@Test
	void overflowRetainsEarlyShapesAndStillReusesRecentOnes() {
		try (var ignored = BlockModelRenderPass.begin()) {
			var first = BlockModelRenderPass.capture(Shapes.block());
			var restored = BlockModelRenderPass.restore(first);
			for (int i = 1; i <= 160; i++) {
				var shape = Shapes.box(0, 0, 0, 1, i / 256.0, 1);
				var snapshot = BlockModelRenderPass.capture(shape);
				assertEquals(shape.bounds(), BlockModelRenderPass.restore(snapshot).bounds());
			}
			var later = Shapes.box(0, 0.25, 0, 1, 0.75, 1);
			var recent = BlockModelRenderPass.capture(later);
			var recentRestored = BlockModelRenderPass.restore(recent);
			assertSame(first, BlockModelRenderPass.capture(Shapes.block()));
			assertSame(restored, BlockModelRenderPass.restore(first.copy()));
			assertSame(recent, BlockModelRenderPass.capture(later));
			assertSame(recentRestored, BlockModelRenderPass.restore(recent.copy()));
		}
	}

	@Test
	void switchingBetweenManyModelsDoesNotReuseANeighboursShape() {
		try (var ignored = BlockModelRenderPass.begin()) {
			for (int i = 1; i <= 64; i++) {
				double top = (1 + (i * 7) % 32) / 32.0;
				var shape = Shapes.box(0.25, 0, 0.25, 0.75, top, 0.75);
				var model = BlockModelRenderPass.capture(shape);
				assertEquals(top, BlockModelRenderPass.bounds(shape).maxY);
				assertEquals(shape.toAabbs(), BlockModelRenderPass.boxes(shape));
				assertEquals(top, BlockModelRenderPass.restore(model).bounds().maxY);
			}
		}
	}

	@Test
	void savedBoxEditsInvalidateGeometryEvenWhenTheBoxObjectIsReused() {
		var stored = BlockModelShape.fromVoxelShape(Shapes.block());
		try (var ignored = BlockModelRenderPass.begin()) {
			assertEquals(1.0, BlockModelRenderPass.restore(stored).bounds().maxY);
			stored.boxes.get(0).maxY = 0.5;
			assertEquals(0.5, BlockModelRenderPass.restore(stored).bounds().maxY);
			stored.boxes.clear();
			assertTrue(BlockModelRenderPass.restore(stored).isEmpty());
		}
		assertEquals(1.0, BlockModelRenderPass.capture(Shapes.block()).boxes.get(0).maxY);
	}

	@Test
	void exactConversionReuseDoesNotChangeNormalizedSaveEquality() {
		var first = BlockModelShape.fromVoxelShape(Shapes.block());
		var changed = first.copy();
		changed.boxes.get(0).maxY -= 0.0000005;
		assertTrue(first.sameAs(changed));
		assertFalse(first.sameCoordinates(changed));
		changed.boxes.get(0).maxY = 0.5;
		assertFalse(first.sameAs(changed));
	}

	@Test
	void thousandsOfAnchorsDoNotRescanTheWaypointListForEveryBlock() {
		class CountingManager extends WaypointManager {
			int scans;
			@Override public Waypoint getWaypointAt(BlockPos pos) {
				scans++;
				return super.getWaypointAt(pos);
			}
		}
		var manager = new CountingManager();
		List<Waypoint> points = new ArrayList<>();
		for (int i = 0; i < 3000; i++) points.add(point("p" + i, new BlockPos(i, i % 16, -i)));
		manager.replaceAll(points, Map.of());
		try (var ignored = BlockModelRenderPass.begin()) {
			for (Waypoint point : points) assertSame(point, BlockModelRenderPass.ownerAt(manager, point.getPosition()));
		}
		assertTrue(manager.scans < 10, () -> "Scanned the list " + manager.scans + " times");
	}

	private static void checkAgainstLinearLookup(WaypointManager manager) {
		for (int i = 0; i < 3; i++) {
			for (BlockPos pos : List.of(MEMBER, SHARED, BlockPos.ZERO, new BlockPos(0, 6000, 0),
				new BlockPos(0, 1904, 0), new BlockPos(999, 65, 999))) {
				assertSame(manager.getWaypointAt(pos), BlockModelRenderPass.ownerAt(manager, pos));
			}
		}
	}

	private static WaypointManager fixture() {
		var manager = new WaypointManager();
		var a = new ClumpData("a");
		var b = new ClumpData("b");
		a.putMember(member(MEMBER));
		a.putMember(member(SHARED));
		b.putMember(member(MEMBER));
		List<Waypoint> points = new ArrayList<>();
		points.add(new Waypoint("a", BlockPos.ZERO, "", 0, "", false, Waypoint.Type.CLUMP));
		points.add(new Waypoint("b", BlockPos.ZERO, "", 0, "", false, Waypoint.Type.CLUMP));
		points.add(point("first", SHARED));
		points.add(point("second", SHARED));
		points.add(point("high", new BlockPos(0, 1904, 0)));
		for (int i = 1; i <= 80; i++) points.add(point("p" + i, new BlockPos(i, 0, 0)));
		manager.replaceAll(points, Map.of("a", a, "b", b));
		return manager;
	}

	private static Waypoint point(String id, BlockPos pos) {
		return new Waypoint(id, pos, "", 0, "", false, Waypoint.Type.NORMAL);
	}

	private static ClumpData.Member member(BlockPos pos) {
		return new ClumpData.Member(pos, "", 0, "");
	}
}
