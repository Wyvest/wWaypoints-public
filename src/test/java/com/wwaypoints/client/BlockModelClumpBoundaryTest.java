package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class BlockModelClumpBoundaryTest {
	@Test
	void trimsOnlyOverlappingPartOfWiderLowerFence() {
		BlockModelClumpBoundary boundary = stackedFence();
		List<Double> xs = new ArrayList<>(List.of(0.0, 1.0));
		List<Double> ys = new ArrayList<>(List.of(0.0, 1.0));
		List<Double> zs = new ArrayList<>(List.of(0.375, 0.625));
		boundary.subdivide(xs, ys, zs);
		assertEquals(List.of(0.0, 0.625, 1.0), xs);
		assertTrue(boundary.coversFace(Direction.UP, 1, 0, 0.375, 0.625, 0.625));
		assertFalse(boundary.coversFace(Direction.UP, 1, 0.625, 0.375, 1, 0.625));
		assertTrue(boundary.edgeNormals(0, 1, 0.375, 0.625, 1, 0.375).size() < 2,
			"The flat front surface must not have a seam under the upper fence");
		assertEquals(EnumSet.of(Direction.UP, Direction.NORTH),
			boundary.edgeNormals(0.625, 1, 0.375, 1, 1, 0.375));
		assertEquals(EnumSet.of(Direction.UP, Direction.EAST),
			boundary.edgeNormals(0.625, 1, 0.375, 0.625, 1, 0.625),
			"The inward corner needs faces from both clump members");
	}

	@Test
	void identicalStackedShapesHaveNoJoinOutline() {
		BlockModelClumpBoundary boundary = new BlockModelClumpBoundary(List.of(
			new AABB(0.375, 0, 0.375, 0.625, 1, 0.625),
			new AABB(0.375, 1, 0.375, 0.625, 2, 0.625)));
		assertTrue(boundary.coversFace(Direction.UP, 1, 0.375, 0.375, 0.625, 0.625));
		assertTrue(boundary.edgeNormals(0.375, 1, 0.375, 0.625, 1, 0.375).size() < 2);
	}

	@Test
	void widerUpperShapePreservesUndersideAndInwardCorner() {
		BlockModelClumpBoundary boundary = new BlockModelClumpBoundary(List.of(
			new AABB(0, 0, 0.375, 0.625, 1, 0.625),
			new AABB(0, 1, 0.375, 1, 2, 0.625)));
		assertFalse(boundary.coversFace(Direction.DOWN, 1, 0.625, 0.375, 1, 0.625));
		assertEquals(EnumSet.of(Direction.DOWN, Direction.EAST),
			boundary.edgeNormals(0.625, 1, 0.375, 0.625, 1, 0.625));
	}

	@Test
	void partialOverlapSubdividesBothAxesAndKeepsUncoveredFaces() {
		BlockModelClumpBoundary boundary = new BlockModelClumpBoundary(List.of(
			new AABB(0, 0, 0, 1, 1, 1), new AABB(0.25, 1, 0.5, 0.75, 2, 1)));
		List<Double> xs = new ArrayList<>(List.of(0.0, 1.0));
		List<Double> ys = new ArrayList<>(List.of(0.0, 1.0));
		List<Double> zs = new ArrayList<>(List.of(0.0, 1.0));
		boundary.subdivide(xs, ys, zs);
		assertEquals(List.of(0.0, 0.25, 0.75, 1.0), xs);
		assertEquals(List.of(0.0, 0.5, 1.0), zs);
		assertTrue(boundary.coversFace(Direction.UP, 1, 0.25, 0.5, 0.75, 1));
		assertFalse(boundary.coversFace(Direction.UP, 1, 0.25, 0, 0.75, 0.5));
		assertFalse(boundary.coversFace(Direction.UP, 1, 0.75, 0.5, 1, 1));
	}

	@Test
	void gapBetweenModelsDoesNotCountAsConnection() {
		BlockModelClumpBoundary boundary = new BlockModelClumpBoundary(List.of(
			new AABB(0, 0, 0, 1, 1, 1), new AABB(0, 1.25, 0, 1, 2, 1)));
		assertFalse(boundary.coversFace(Direction.UP, 1, 0, 0, 1, 1));
		assertEquals(EnumSet.of(Direction.UP, Direction.NORTH),
			boundary.edgeNormals(0, 1, 0, 1, 1, 0));
	}

	private static BlockModelClumpBoundary stackedFence() {
		return new BlockModelClumpBoundary(List.of(new AABB(0, 0, 0.375, 1, 1, 0.625),
			new AABB(0, 1, 0.375, 0.625, 2, 0.625)));
	}
}
