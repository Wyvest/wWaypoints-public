//? if >=1.21.6 {
package com.wwaypoints.client.mixin;

import com.wwaypoints.client.WaypointIconAlphaRegistry;
import net.minecraft.client.gui.render.state.GuiItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// Retain vanilla item resolution, scissor bounds and render state ownership.
//? if >=26.1 {
/*@Mixin(net.minecraft.client.gui.GuiGraphicsExtractor.class)
*///?} else
@Mixin(net.minecraft.client.gui.GuiGraphics.class)
public class GuiItemAlphaCaptureMixin {
    @ModifyArg(
        //? if >=26.1 {
        /*method = "item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;III)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/state/gui/GuiRenderState;addItem(Lnet/minecraft/client/renderer/state/gui/GuiItemRenderState;)V"),
        *///?} else {
        method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;III)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/state/GuiRenderState;submitItem(Lnet/minecraft/client/gui/render/state/GuiItemRenderState;)V"),
        //?}
        index = 0
    )
    private GuiItemRenderState wwaypoints$captureItemAlpha(GuiItemRenderState state) {
        // Key on the submitted item itself: 1.21.7 changed the return type of itemStackRenderState(),
        // and one jar covers 1.21.6-1.21.8. The renderer hands this same instance to the atlas blit.
        WaypointIconAlphaRegistry.capture(state);
        return state;
    }
}
//?}
