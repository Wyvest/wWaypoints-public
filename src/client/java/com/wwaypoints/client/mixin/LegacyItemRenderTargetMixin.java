//? if <1.21.6 {
/*package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.wwaypoints.render.LegacyItemAlphaRenderer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class LegacyItemRenderTargetMixin {
    @Inject(method = "getMainRenderTarget", at = @At("HEAD"), cancellable = true)
    private void wwaypoints$itemTarget(CallbackInfoReturnable<RenderTarget> cir) {
        RenderTarget target = LegacyItemAlphaRenderer.drawingTarget();
        if (target != null) cir.setReturnValue(target);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void wwaypoints$releaseItemTarget(CallbackInfo ci) {
        LegacyItemAlphaRenderer.close();
    }
}
*///?}
