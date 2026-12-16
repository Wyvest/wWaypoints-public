//? if >=1.21.5 {
package com.wwaypoints.client;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.VertexFormat;
//? if >=26.1 {
/*import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.platform.DepthTestFunction;
import java.util.Optional;
*///?}
//? if >=26.2 {
/*import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.client.renderer.BindGroupLayouts;
*///?}

/** Keeps the pre-26 fluent pipeline vocabulary at the compatibility boundary. */
final class RenderPipelineBuilderCompat {
	private final RenderPipeline.Builder delegate;
	//? if >=26.1 {
	/*private ColorTargetState colorTargetState = ColorTargetState.DEFAULT;
	private DepthStencilState depthStencilState = DepthStencilState.DEFAULT;
	*///?}

	private RenderPipelineBuilderCompat(RenderPipeline.Builder delegate) { this.delegate = delegate; }
	static RenderPipelineBuilderCompat builder(RenderPipeline.Snippet... snippets) { return new RenderPipelineBuilderCompat(RenderPipeline.builder(snippets)); }
	static DepthTestFunction visibleDepthTestFunction() {
		// 26.2 switched the main world depth buffer to reversed depth.
		//? if >=26.2
		//return DepthTestFunction.GREATER_THAN_OR_EQUAL;
		//? if <26.2
		return DepthTestFunction.LEQUAL_DEPTH_TEST;
	}
	static float towardCameraDepthBias() {
		//? if >=26.2
		//return 1.0F;
		//? if <26.2
		return -1.0F;
	}
	RenderPipelineBuilderCompat withLocation(String value) { delegate.withLocation(value); return this; }
	RenderPipelineBuilderCompat withVertexShader(String value) { delegate.withVertexShader(value); return this; }
	RenderPipelineBuilderCompat withFragmentShader(String value) { delegate.withFragmentShader(value); return this; }

	RenderPipelineBuilderCompat withUniform(String name, UniformType type) {
		//? if >=26.2 {
		/*if ("DynamicTransforms".equals(name)) delegate.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS);
		else if ("Projection".equals(name)) delegate.withBindGroupLayout(BindGroupLayouts.PROJECTION);
		else if ("Fog".equals(name)) delegate.withBindGroupLayout(BindGroupLayouts.FOG);
		else if ("Globals".equals(name)) delegate.withBindGroupLayout(BindGroupLayouts.GLOBALS);
		*///?} else {
		delegate.withUniform(name, type);
		//?}
		return this;
	}

	RenderPipelineBuilderCompat withCull(boolean value) { delegate.withCull(value); return this; }
	RenderPipelineBuilderCompat withVertexFormat(VertexFormat format,
		//? if >=26.2
		//VertexFormat.Mode mode
		//? if <26.2
		VertexFormat.Mode mode
	) {
		//? if >=26.2 {
		/*delegate.withVertexBinding(0, format);
		delegate.withVertexFormat.Mode(mode);
		*///?} else {
		delegate.withVertexFormat(format, mode);
		//?}
		return this;
	}

	RenderPipelineBuilderCompat withBlend(BlendFunction blend) {
		//? if >=26.2 && <26.4 {
		/*colorTargetState = new ColorTargetState(Optional.ofNullable(blend), colorTargetState.format(), colorTargetState.writeMask());
		delegate.withColorTargetState(colorTargetState);
		*///?} else if >=26.1 {
		/*colorTargetState = new ColorTargetState(Optional.ofNullable(blend), colorTargetState.writeMask());
		delegate.withColorTargetState(colorTargetState);
		*///?} else {
		delegate.withBlend(blend);
		//?}
		return this;
	}

	RenderPipelineBuilderCompat withDepthTestFunction(
		//? if >=26.1
		//DepthTestFunction depthTest
		//? if <26.1
		DepthTestFunction depthTest
	) {
		//? if >=26.1 {
		/*depthStencilState = new DepthStencilState(depthTest, depthStencilState.writeDepth(),
			depthStencilState.depthBiasScaleFactor(), depthStencilState.depthBiasConstant());
		delegate.withDepthStencilState(depthStencilState);
		*///?} else {
		delegate.withDepthTestFunction(depthTest);
		//?}
		return this;
	}

	RenderPipelineBuilderCompat withDepthWrite(boolean value) {
		//? if >=26.1 {
		/*depthStencilState = new DepthStencilState(depthStencilState.depthTest(), value,
			depthStencilState.depthBiasScaleFactor(), depthStencilState.depthBiasConstant());
		delegate.withDepthStencilState(depthStencilState);
		*///?} else {
		delegate.withDepthWrite(value);
		//?}
		return this;
	}

	RenderPipelineBuilderCompat withDepthBias(float scale, float constant) {
		//? if >=26.1 {
		/*depthStencilState = new DepthStencilState(depthStencilState.depthTest(), depthStencilState.writeDepth(), scale, constant);
		delegate.withDepthStencilState(depthStencilState);
		*///?} else {
		delegate.withDepthBias(scale, constant);
		//?}
		return this;
	}

	RenderPipeline build() { return delegate.build(); }
}
//?}
