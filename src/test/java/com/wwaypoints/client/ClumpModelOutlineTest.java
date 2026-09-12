package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class ClumpModelOutlineTest {
	@Test
	void scaffoldingPlatformHasOnlyTwelveContinuousOuterEdges() {
		List<AABB> blocks = new ArrayList<>();
		for (int x = 0; x < 6; x++) for (int z = 0; z < 6; z++) blocks.add(new AABB(x, 0, z, x + 1, 1, z + 1));
		var edges = ClumpModelOutline.build(blocks);
		assertEquals(12, edges.size());
		assertClosed(edges);
		assertTrue(edges.stream().allMatch(e -> {
			int exterior = 0;
			if (e.x1() == e.x2() && (e.x1() == -0.002 || e.x1() == 6.002)) exterior++;
			if (e.y1() == e.y2() && (e.y1() == -0.002 || e.y1() == 1.002)) exterior++;
			if (e.z1() == e.z2() && (e.z1() == -0.002 || e.z1() == 6.002)) exterior++;
			return exterior == 2;
		}));
	}

	@Test
	void fenceWidthChangeKeepsConnectedStepEdges() {
		var edges = ClumpModelOutline.build(List.of(new AABB(0, 0, 0.375, 1, 1, 0.625),
			new AABB(0, 1, 0.375, 0.625, 2, 0.625)));
		assertEquals(18, edges.size());
		assertClosed(edges);
		assertTrue(edges.stream().anyMatch(e -> e.x1() == 0.627 && e.x2() == 1.002
			&& e.y1() == 1.002 && e.y2() == 1.002));
	}

	@Test
	void disconnectedSectionsDoNotAcquireConnectingLines() {
		var edges = ClumpModelOutline.build(List.of(new AABB(0, 0, 0, 1, 1, 1), new AABB(3, 0, 0, 4, 1, 1)));
		assertEquals(24, edges.size());
		assertClosed(edges);
		assertTrue(edges.stream().allMatch(e -> e.x2() <= 1.002 || e.x1() >= 2.998));
	}

	@Test
	void concavePlatformRetainsItsMissingCorner() {
		var edges = ClumpModelOutline.build(List.of(new AABB(0, 0, 0, 1, 1, 1),
			new AABB(1, 0, 0, 2, 1, 1), new AABB(0, 0, 1, 1, 1, 2)));
		assertEquals(18, edges.size());
		assertClosed(edges);
	}

	private static void assertClosed(List<ClumpModelOutline.Edge> edges) {
		Map<List<Double>, Integer> endpoints = new HashMap<>();
		for (var edge : edges) {
			endpoints.merge(List.of(edge.x1(), edge.y1(), edge.z1()), 1, Integer::sum);
			endpoints.merge(List.of(edge.x2(), edge.y2(), edge.z2()), 1, Integer::sum);
		}
		assertTrue(endpoints.values().stream().allMatch(degree -> degree >= 2), "No dangling ends or offset gaps: " + endpoints);
	}
}
