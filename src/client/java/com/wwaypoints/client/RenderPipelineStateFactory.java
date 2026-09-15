//? if >=1.21.5 && <1.21.11 {
/*package com.wwaypoints.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.rendertype.RenderType;
import java.util.OptionalDouble;

// Access protected native line state through its owning class hierarchy, without a widener.
final class RenderPipelineStateFactory extends RenderStateShard {
	private RenderPipelineStateFactory() {
		super("wwaypoints", () -> {}, () -> {});
	}

	static RenderType create(String name, RenderPipeline pipeline, OptionalDouble lineWidth) {
		var state = RenderType.CompositeState.builder()
			.setTextureState(NO_TEXTURE)
			.setLightmapState(NO_LIGHTMAP)
			.setOverlayState(NO_OVERLAY)
			.setLayeringState(VIEW_OFFSET_Z_LAYERING)
			.setOutputState(MAIN_TARGET)
			.setTexturingState(DEFAULT_TEXTURING)
			.setLineState(lineWidth.isPresent() ? new LineStateShard(lineWidth) : DEFAULT_LINE)
			.createCompositeState(false);
		return RenderType.create(name, RenderType.TRANSIENT_BUFFER_SIZE, pipeline, state);
	}
}
*///?}