//? if <1.21.5 {
/*package com.wwaypoints.client.mixin;

import net.minecraft.client.renderer.RenderStateShard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderStateShard.class)
public interface LegacyRenderStateShardAccessor {
	@Accessor("NO_TEXTURE")
	static RenderStateShard.EmptyTextureStateShard wwaypoints$noTexture() { throw new AssertionError(); }

	@Accessor("RENDERTYPE_LINES_SHADER")
	static RenderStateShard.ShaderStateShard wwaypoints$linesShader() { throw new AssertionError(); }

	@Accessor("POSITION_COLOR_SHADER")
	static RenderStateShard.ShaderStateShard wwaypoints$positionColorShader() { throw new AssertionError(); }

	@Accessor("TRANSLUCENT_TRANSPARENCY")
	static RenderStateShard.TransparencyStateShard wwaypoints$translucentTransparency() { throw new AssertionError(); }

	@Accessor("NO_DEPTH_TEST")
	static RenderStateShard.DepthTestStateShard wwaypoints$noDepthTest() { throw new AssertionError(); }

	@Accessor("LEQUAL_DEPTH_TEST")
	static RenderStateShard.DepthTestStateShard wwaypoints$lequalDepthTest() { throw new AssertionError(); }

	@Accessor("NO_CULL")
	static RenderStateShard.CullStateShard wwaypoints$noCull() { throw new AssertionError(); }

	@Accessor("NO_LIGHTMAP")
	static RenderStateShard.LightmapStateShard wwaypoints$noLightmap() { throw new AssertionError(); }

	@Accessor("NO_OVERLAY")
	static RenderStateShard.OverlayStateShard wwaypoints$noOverlay() { throw new AssertionError(); }

	@Accessor("VIEW_OFFSET_Z_LAYERING")
	static RenderStateShard.LayeringStateShard wwaypoints$viewOffsetLayering() { throw new AssertionError(); }

	@Accessor("MAIN_TARGET")
	static RenderStateShard.OutputStateShard wwaypoints$mainTarget() { throw new AssertionError(); }

	@Accessor("DEFAULT_TEXTURING")
	static RenderStateShard.TexturingStateShard wwaypoints$defaultTexturing() { throw new AssertionError(); }

	@Accessor("COLOR_WRITE")
	static RenderStateShard.WriteMaskStateShard wwaypoints$colorWrite() { throw new AssertionError(); }

	@Accessor("DEFAULT_LINE")
	static RenderStateShard.LineStateShard wwaypoints$defaultLine() { throw new AssertionError(); }
}
*///?}
