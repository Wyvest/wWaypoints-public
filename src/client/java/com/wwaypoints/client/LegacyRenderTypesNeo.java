//? if <1.21.5 && (neoforge || forge) {
/*package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.wwaypoints.client.mixin.LegacyRenderStateShardAccessor;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.OptionalDouble;

// createCompositeState takes a boolean here rather than OutlineProperty.NONE,
// which the two are equivalent for: the boolean overload is vanilla's own and
// passes NONE when given false.
//
// Naming the enum at all is what broke. RenderType$OutlineProperty is
// package-private in a production Forge jar, and only public in the
// access-widened jar Loom builds against -- so this compiled, shipped, and then
// threw IllegalAccessError on the first waypoint fill a Forge player drew
// (WWP-BR131, 1.20.1 Forge 47.4.29). Fabric escaped it because
// wwaypoints.accesswidener widens the enum and Fabric applies that in
// production too; there is no equivalent transformer on the Forge side, and
// NeoForge only survives on its own broad vanilla transformer.
//
// The boolean overload needs no widening anywhere, and is already how
// RenderPipelineStateFactory builds the same state on newer versions.
final class LegacyRenderTypes {
	private LegacyRenderTypes() {
	}

	static RenderType lines(String name, boolean throughWalls, float lineWidth) {
		RenderType.CompositeState state = baseState()
			.setShaderState(LegacyRenderStateShardAccessor.wwaypoints$linesShader())
			.setDepthTestState(throughWalls
				? LegacyRenderStateShardAccessor.wwaypoints$noDepthTest()
				: LegacyRenderStateShardAccessor.wwaypoints$lequalDepthTest())
			.setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(lineWidth)))
			.createCompositeState(false);
		return LegacyRenderTypeFactory.create(
			"wwaypoints_" + name,
			DefaultVertexFormat.POSITION_COLOR_NORMAL,
			VertexFormat.Mode.LINES,
			RenderType.TRANSIENT_BUFFER_SIZE,
			state
		);
	}

	static RenderType filled(String name, boolean throughWalls) {
		RenderType.CompositeState state = baseState()
			.setShaderState(LegacyRenderStateShardAccessor.wwaypoints$positionColorShader())
			.setDepthTestState(throughWalls
				? LegacyRenderStateShardAccessor.wwaypoints$noDepthTest()
				: LegacyRenderStateShardAccessor.wwaypoints$lequalDepthTest())
			.createCompositeState(false);
		return LegacyRenderTypeFactory.create(
			"wwaypoints_" + name,
			DefaultVertexFormat.POSITION_COLOR,
			VertexFormat.Mode.QUADS,
			RenderType.TRANSIENT_BUFFER_SIZE,
			state
		);
	}

	private static RenderType.CompositeState.CompositeStateBuilder baseState() {
		return RenderType.CompositeState.builder()
			.setTextureState(LegacyRenderStateShardAccessor.wwaypoints$noTexture())
			.setTransparencyState(LegacyRenderStateShardAccessor.wwaypoints$translucentTransparency())
			.setCullState(LegacyRenderStateShardAccessor.wwaypoints$noCull())
			.setLightmapState(LegacyRenderStateShardAccessor.wwaypoints$noLightmap())
			.setOverlayState(LegacyRenderStateShardAccessor.wwaypoints$noOverlay())
			.setLayeringState(LegacyRenderStateShardAccessor.wwaypoints$viewOffsetLayering())
			.setOutputState(LegacyRenderStateShardAccessor.wwaypoints$mainTarget())
			.setTexturingState(LegacyRenderStateShardAccessor.wwaypoints$defaultTexturing())
			.setWriteMaskState(LegacyRenderStateShardAccessor.wwaypoints$colorWrite());
	}
}
*///?}
