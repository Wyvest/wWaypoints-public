package com.wwaypoints.client.mixin;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(GuiRenderer.class)
public class GuiRendererItemAlphaMixin {
	private static final String WAYPOINT_ICON_ALPHA_PREFIX = "wwaypoints_icon_alpha:";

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

		// Item atlas blits use GUI_TEXTURED_PREMULTIPLIED_ALPHA, so the tint color must be premultiplied.
		args.set(11, (a << 24) | (a << 16) | (a << 8) | a);
	}
}
