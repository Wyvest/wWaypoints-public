//? if >=1.21.6 {
/*package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.wwaypoints.client.WaypointIconAlphaRegistry;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiItemRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(GuiRenderer.class)
public class GuiRendererItemAlphaMixin {
	private static RenderPipeline premulGuiTexturedPipeline() {
		// Use a direct reference so this works in the remapped (intermediary) distributable jar too.
		return RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA;
	}

	@ModifyArgs(
		method = "submitBlitFromItemAtlas",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/render/state/BlitRenderState;<init>(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/gui/render/TextureSetup;Lorg/joml/Matrix3x2f;IIIIFFFFILnet/minecraft/client/gui/navigation/ScreenRectangle;Lnet/minecraft/client/gui/navigation/ScreenRectangle;)V"
		)
	)
	private void wwaypoints$applyWaypointIconAlpha(Args args, GuiItemRenderState item, float u0, float v0, int atlasX, int atlasY) {
		if (item == null) {
			return;
		}
		int a = WaypointIconAlphaRegistry.alphaFor(item.itemStackRenderState());
		if (a < 0) {
			return;
		}

		RenderPipeline premulPipeline = premulGuiTexturedPipeline();
		if (premulPipeline != null) {
			args.set(0, premulPipeline);
			// Premultiply the tint since the pipeline expects premultiplied alpha.
			args.set(11, (a << 24) | (a << 16) | (a << 8) | a);
		} else {
			// Fallback: apply fade by alpha only (do not tint RGB).
			args.set(11, (a << 24) | 0xFFFFFF);
		}
	}
}
*///?}
