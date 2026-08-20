//? if >=1.21.6 {
/*package com.wwaypoints.client.mixin;

import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(GuiRenderer.class)
public class GuiRendererItemAtlasSizeMixin {
	@ModifyConstant(method = "prepareItemElements", constant = @Constant(intValue = 16))
	private int wwaypoints$largerItemAtlasItemSize(int original) {
		// Vanilla renders GUI items to an atlas at (16 * guiScale) px. Our waypoint labels can scale
		// icons above 16px, which forces the atlas icon to be magnified (blur/pixelation). Rendering
		// at a larger base size makes label icons mostly downscaled instead — combined with the LINEAR
		// sampler applied in GuiRendererItemAlphaMixin, this gives anti-aliased HD-feeling icons.
		return 64;
	}
}
*///?}

