//? if <1.21.5 && fabric {
/*package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RenderType.class)
public interface LegacyRenderTypeInvoker {
	@Invoker("create")
	static RenderType.CompositeRenderType wwaypoints$create(
		String name,
		VertexFormat format,
		VertexFormat.Mode mode,
		int bufferSize,
		RenderType.CompositeState state
	) {
		throw new AssertionError();
	}
}
*///?}
