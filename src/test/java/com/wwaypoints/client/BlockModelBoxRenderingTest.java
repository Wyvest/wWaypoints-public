package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BlockModelBoxRenderingTest {
	@Test
	void isolatedBoxesMatchTheFullUnionRendererAtTheVertexBoundary() {
		var boxes = List.of(
			new AABB(0, 0, 0, 1, 1, 1),
			new AABB(0, 0, 0, 1, 0.5, 1),
			new AABB(0.375, 0.25, 0.375, 0.625, 1.5, 0.625),
			new AABB(-0.125, 0.75, 0.65, 0.125, 0.875, 1));
		for (BlockPos pos : List.of(BlockPos.ZERO, new BlockPos(-80, 348, 250), new BlockPos(29_999_000, 63, -20_000_000))) {
			Vec3 camera = new Vec3(pos.getX() + 0.234, pos.getY() + 4.5, pos.getZ() - 32.01);
			for (AABB box : boxes) {
				// An empty neighbour set forces the general clump path with no occluding faces.
				assertEquals(draw(pos, camera, box, Set.of(), true), draw(pos, camera, box, null, true));
				assertEquals(draw(pos, camera, box, Set.of(), false), draw(pos, camera, box, null, false));
			}
		}
	}

	@Test
	void repeatedStairsKeepTheirExposedFacesAndEdgesAtDifferentPositionsAndAngles() {
		var slab = Shapes.box(0, 0, 0, 1, 0.5, 1);
		var stairs = Shapes.or(slab, Shapes.box(0, 0.5, 0, 1, 1, 0.5));
		BlockModelSurface surface;
		try (var pass = BlockModelRenderPass.begin()) {
			surface = BlockModelRenderPass.standaloneSurface(BlockModelRenderPass.boxes(stairs));
			assertEquals(14, surface.faces().length);
			assertEquals(22, surface.outline().length);
			for (BlockPos pos : List.of(BlockPos.ZERO, new BlockPos(105, -32, -80), new BlockPos(-512, 91, 270))) {
				BlockModelRenderPass.boxes(slab);
				var boxes = BlockModelRenderPass.boxes(stairs);
				assertSame(surface, BlockModelRenderPass.standaloneSurface(boxes));
				Vec3 camera = new Vec3(pos.getX() * 0.8, 2.5, pos.getZ() + 12.25);
				assertEquals(draw(pos, camera, boxes, Set.of(), true, 22), draw(pos, camera, boxes, null, true, 22));
				assertEquals(draw(pos, camera, boxes, Set.of(), false, 22), draw(pos, camera, boxes, null, false, 22));
			}
		}
		try (var pass = BlockModelRenderPass.begin()) {
			assertNotSame(surface, BlockModelRenderPass.standaloneSurface(BlockModelRenderPass.boxes(stairs)));
		}
	}

	private static List<String> draw(BlockPos pos, Vec3 camera, AABB box, Set<BlockPos> neighbours, boolean fills) {
		return draw(pos, camera, List.of(box), neighbours, fills, 12);
	}

	private static List<String> draw(BlockPos pos, Vec3 camera, List<AABB> boxes, Set<BlockPos> neighbours, boolean fills, int edgeCount) {
		List<String> calls = new ArrayList<>();
		VertexConsumer consumer = (VertexConsumer) Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
			new Class<?>[] {VertexConsumer.class}, (proxy, method, args) -> {
				var call = new StringBuilder(method.getName());
				if (args != null) for (Object arg : args) {
					if (arg instanceof Number) call.append(' ').append(arg);
				}
				calls.add(call.toString());
				return method.getReturnType() == void.class ? null : proxy;
			});
		var pose = new PoseStack();
		if (fills) {
			assertTrue(BlockModelHighlightGeometry.renderFillBoxes(pose, consumer, pos, camera,
				0x327AC3, 109, neighbours, boxes));
			assertFalse(calls.isEmpty());
			return calls;
		}
		assertTrue(BlockModelHighlightGeometry.renderOutlineBoxes(pose, consumer, pos, camera,
			0x327AC3, 109, 2.5F, neighbours, boxes));
		assertFalse(calls.isEmpty());
		assertEquals(0, calls.size() % edgeCount);
		// Edge emission order is immaterial, but preserve both vertices, normals, color and width.
		int stride = calls.size() / edgeCount;
		List<String> edges = new ArrayList<>();
		for (int offset = 0; offset < calls.size(); offset += stride) {
			edges.add(calls.subList(offset, offset + stride).toString());
		}
		Collections.sort(edges);
		return edges;
	}
}
