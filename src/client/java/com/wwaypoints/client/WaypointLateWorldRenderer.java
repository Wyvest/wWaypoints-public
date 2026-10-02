//? if =26.2 {
/*package com.wwaypoints.client;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Keeps transparent highlights behind opaque blocks but in front of background water/clouds.
public final class WaypointLateWorldRenderer {
	private static final Map<RenderType, List<CapturedVertex>> PENDING = new LinkedHashMap<>();
	private static StagedVertexBuffer buffer;

	private WaypointLateWorldRenderer() { }

	public static void beginFrame() {
		PENDING.clear();
		if (buffer != null) buffer.endFrame();
	}

	static void submit(RenderType type, List<CapturedVertex> vertices) {
		PENDING.computeIfAbsent(type, ignored -> new ArrayList<>()).addAll(vertices);
	}

	public static void addPass(FrameGraphBuilder graph, LevelTargetBundle targets, GpuBufferSlice fog) {
		if (PENDING.isEmpty()) return;
		if (buffer == null) buffer = new StagedVertexBuffer(() -> "wWaypoints late world highlights", 256 * 1024);
		List<Draw> draws = new ArrayList<>();
		for (var batch : PENDING.entrySet()) {
			RenderType type = batch.getKey();
			var draw = buffer.appendDraw(type.format(), type.primitiveTopology());
			var vertices = buffer.getVertexBuilder(draw);
			batch.getValue().forEach(vertex -> vertex.replay(vertices));
			// Prepare while LevelRenderer still owns this frame's world model-view.
			draws.add(new Draw(type.prepare(), draw));
		}
		PENDING.clear();
		buffer.upload();
		var pass = graph.addPass("wwaypoints_late_world_highlights");
		var main = targets.main = pass.readsAndWrites(targets.main);
		pass.executes(() -> {
			var priorColor = RenderSystem.outputColorTextureOverride;
			var priorDepth = RenderSystem.outputDepthTextureOverride;
			var target = main.get();
			RenderSystem.outputColorTextureOverride = target.getColorTextureView();
			RenderSystem.outputDepthTextureOverride = target.getDepthTextureView();
			RenderSystem.setShaderFog(fog);
			try {
				for (Draw draw : draws) {
					draw.type.drawFromBuffer(buffer.getExecuteInfo(draw.vertices));
				}
			} finally {
				RenderSystem.outputColorTextureOverride = priorColor;
				RenderSystem.outputDepthTextureOverride = priorDepth;
				buffer.endDraw();
			}
		});
	}

	public static void close() {
		PENDING.clear();
		if (buffer != null) {
			buffer.close();
			buffer = null;
		}
	}

	private record Draw(PreparedRenderType type, StagedVertexBuffer.Draw vertices) { }
}
*///?}
