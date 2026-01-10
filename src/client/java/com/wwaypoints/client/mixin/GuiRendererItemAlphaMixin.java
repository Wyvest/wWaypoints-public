package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.lang.reflect.Field;

@Mixin(GuiRenderer.class)
public class GuiRendererItemAlphaMixin {
	private static final String WAYPOINT_ICON_ALPHA_PREFIX = "wwaypoints_icon_alpha:";
	private static volatile boolean PREMUL_PIPELINE_CHECKED = false;
	private static volatile RenderPipeline PREMUL_PIPELINE = null;

	private static RenderPipeline premulGuiTexturedPipeline() {
		if (!PREMUL_PIPELINE_CHECKED) {
			synchronized (GuiRendererItemAlphaMixin.class) {
				if (!PREMUL_PIPELINE_CHECKED) {
					try {
						Class<?> renderPipelines;
						try {
							renderPipelines = Class.forName("net.minecraft.client.renderer.RenderPipelines");
						} catch (Throwable ignored) {
							renderPipelines = Class.forName("net.minecraft.client.gui.render.RenderPipelines");
						}
						Field field = renderPipelines.getField("GUI_TEXTURED_PREMULTIPLIED_ALPHA");
						Object value = field.get(null);
						if (value instanceof RenderPipeline rp) {
							PREMUL_PIPELINE = rp;
						}
					} catch (Throwable ignored) {
						PREMUL_PIPELINE = null;
					} finally {
						PREMUL_PIPELINE_CHECKED = true;
					}
				}
			}
		}
		return PREMUL_PIPELINE;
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
		String name = item.name();
		if (name == null || !name.startsWith(WAYPOINT_ICON_ALPHA_PREFIX)) {
			return;
		}
		int a;
		try {
			a = Integer.parseInt(name.substring(WAYPOINT_ICON_ALPHA_PREFIX.length()));
		} catch (Exception ignored) {
			return;
		}
		if (a < 0) a = 0;
		if (a > 255) a = 255;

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
