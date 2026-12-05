//? if >=26.2 {
/*package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
//? if >=26.3
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

// Small adapter for the buffer-source API removed in 26.2.
interface MultiBufferSource {
	VertexConsumer getBuffer(RenderType type);

	final class BufferSource implements MultiBufferSource {
		private final SubmitNodeCollector submit;
		private final IdentityHashMap<RenderType, CapturingVertexConsumer> buffers = new IdentityHashMap<>();
		private RenderType lastType;
		BufferSource(SubmitNodeCollector submit) { this.submit = submit; }
		@Override public VertexConsumer getBuffer(RenderType type) {
			if (lastType != null && lastType != type) endBatch(lastType);
			lastType = type;
			return buffers.computeIfAbsent(type, ignored -> new CapturingVertexConsumer());
		}
		void endBatch(RenderType type) {
			CapturingVertexConsumer consumer = buffers.remove(type);
			if (lastType == type) lastType = null;
			if (consumer != null) flush(type, consumer);
		}
		void flushAll() {
			if (lastType != null) endBatch(lastType);
			for (Map.Entry<RenderType, CapturingVertexConsumer> entry : new ArrayList<>(buffers.entrySet())) flush(entry.getKey(), entry.getValue());
			buffers.clear();
			lastType = null;
		}
		private void flush(RenderType type, CapturingVertexConsumer consumer) {
			if (submit == null || type == null || consumer.vertices.isEmpty()) return;
			List<CapturedVertex> vertices = List.copyOf(consumer.vertices);
			PoseStack matrices = new PoseStack();
			SubmitNodeCollector.CustomGeometryRenderer geometry = (pose, out) -> vertices.forEach(vertex -> vertex.replay(out));
			//? if =26.2 {
			// Collect now; draw after clouds/composition while world depth remains intact.
			if (submit.order(0) instanceof SubmitNodeCollection) {
				WaypointLateWorldRenderer.submit(type, vertices);
				return;
			}
			//?} else if >=26.3 {
			// Improved Transparency uses the same phase for custom translucent geometry and OIT.
			// Highlights use ordinary alpha blending, so submit them with the solid features in that mode.
			if (submit.order(0) instanceof SubmitNodeCollection collection
					&& collection.translucentCustomGeometry == collection.oitTranslucent) {
				collection.solid.submit(new CustomFeatureRenderer.Submit(matrices.last().copy(), type, geometry));
				return;
			}
			//?}
			submit.submitCustomGeometry(matrices, type, geometry);
		}
	}
}

final class CapturingVertexConsumer implements VertexConsumer {
	final List<CapturedVertex> vertices = new ArrayList<>();
	private CapturedVertex current;
	@Override public VertexConsumer addVertex(float x, float y, float z) { current = new CapturedVertex(x, y, z); vertices.add(current); return this; }
	@Override public VertexConsumer setColor(int r, int g, int b, int a) { return setColor(((a & 255) << 24) | ((r & 255) << 16) | ((g & 255) << 8) | (b & 255)); }
	@Override public VertexConsumer setColor(int argb) { if (current != null) { current.argb = argb; current.color = true; } return this; }
	@Override public VertexConsumer setUv(float u, float v) { if (current != null) { current.u = u; current.v = v; current.uv = true; } return this; }
	@Override public VertexConsumer setUv1(int u, int v) { if (current != null) { current.u1 = u; current.v1 = v; current.uv1 = true; } return this; }
	@Override public VertexConsumer setUv2(int u, int v) { if (current != null) { current.u2 = u; current.v2 = v; current.uv2 = true; } return this; }
	//? if >=26.3
	@Override public VertexConsumer setUv3(float u, float v) { if (current != null) { current.u3 = u; current.v3 = v; current.uv3 = true; } return this; }
	@Override public VertexConsumer setNormal(float x, float y, float z) { if (current != null) { current.nx = x; current.ny = y; current.nz = z; current.normal = true; } return this; }
	@Override public VertexConsumer setLineWidth(float width) { if (current != null) { current.lineWidth = width; current.line = true; } return this; }
}

final class CapturedVertex {
	final float x, y, z;
	boolean color, uv, uv1, uv2, normal, line;
	//? if >=26.3
	boolean uv3;
	int argb = 0xFFFFFFFF, u1, v1, u2, v2;
	float u, v, nx, ny, nz, lineWidth;
	//? if >=26.3
	float u3, v3;
	CapturedVertex(float x, float y, float z) { this.x = x; this.y = y; this.z = z; }
	void replay(VertexConsumer out) {
		VertexConsumer next = out.addVertex(x, y, z);
		if (color) next.setColor(argb);
		if (uv) next.setUv(u, v);
		if (uv1) next.setUv1(u1, v1);
		if (uv2) next.setUv2(u2, v2);
		//? if >=26.3
		if (uv3) next.setUv3(u3, v3);
		if (normal) next.setNormal(nx, ny, nz);
		if (line) next.setLineWidth(lineWidth);
	}
}
*///?}
