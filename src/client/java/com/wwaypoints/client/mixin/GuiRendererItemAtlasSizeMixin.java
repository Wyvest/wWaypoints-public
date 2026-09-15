//? if >=1.21.6 {
package com.wwaypoints.client.mixin;

import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(GuiRenderer.class)
public class GuiRendererItemAtlasSizeMixin {
	@ModifyConstant(method = "prepareItemElements()V", constant = @Constant(intValue = 16))
	private int wwaypoints$largerItemAtlasItemSize(int original) {
        // Match the existing label-icon resolution across both atlas generations.
        // This renders native item geometry at higher resolution; the sampler stays nearest.
		return 64;
	}
}
//?}

