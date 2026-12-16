//? if >=1.21.6 {
package com.wwaypoints.client.mixin;

//? if >=26.4 {
/*import net.minecraft.client.gui.GuiPipeline;
*///?} else {
import com.mojang.blaze3d.pipeline.RenderPipeline;
//?}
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
	//? if >=26.4
	//private static GuiPipeline premulGuiTexturedPipeline() {
	//? if <26.4
	private static RenderPipeline premulGuiTexturedPipeline() {
		// Use a direct reference so this works in the remapped (intermediary) distributable jar too.
		return RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA;
	}

	@ModifyArgs(
		method = "submitBlitFromItemAtlas",
		at = @At(
			value = "INVOKE",
			//? if >=26.4 {
			/*target = "Lnet/minecraft/client/renderer/state/gui/BlitRenderState;<init>(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/client/gui/render/TextureSetup;Lorg/joml/Matrix3x2fc;IIIIFFFFILnet/minecraft/client/gui/navigation/ScreenRectangle;Lnet/minecraft/client/gui/navigation/ScreenRectangle;)V"
			*///?} else if >=26.2 {
			/*target = "Lnet/minecraft/client/renderer/state/gui/BlitRenderState;<init>(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/gui/render/TextureSetup;Lorg/joml/Matrix3x2fc;IIIIFFFFILnet/minecraft/client/gui/navigation/ScreenRectangle;Lnet/minecraft/client/gui/navigation/ScreenRectangle;)V"
			*///?} else if >=26.1 {
			/*target = "Lnet/minecraft/client/renderer/state/gui/BlitRenderState;<init>(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/gui/render/TextureSetup;Lorg/joml/Matrix3x2f;IIIIFFFFILnet/minecraft/client/gui/navigation/ScreenRectangle;Lnet/minecraft/client/gui/navigation/ScreenRectangle;)V"
			*///?} else
			target = "Lnet/minecraft/client/gui/render/state/BlitRenderState;<init>(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/gui/render/TextureSetup;Lorg/joml/Matrix3x2f;IIIIFFFFILnet/minecraft/client/gui/navigation/ScreenRectangle;Lnet/minecraft/client/gui/navigation/ScreenRectangle;)V"
		)
	)
	//? if >=26.1 {
	/*private void wwaypoints$applyWaypointIconAlpha(Args args, GuiItemRenderState item, net.minecraft.client.gui.render.GuiItemAtlas.SlotView slot) {
	*///?} else
	private void wwaypoints$applyWaypointIconAlpha(Args args, GuiItemRenderState item, float u0, float v0, int atlasX, int atlasY) {
		if (item == null) {
			return;
		}
		int a = WaypointIconAlphaRegistry.alphaFor(item.itemStackRenderState());
		if (a < 0) {
			return;
		}

		var premulPipeline = premulGuiTexturedPipeline();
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
//?}
