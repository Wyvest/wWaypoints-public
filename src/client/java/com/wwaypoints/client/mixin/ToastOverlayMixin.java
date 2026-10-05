package com.wwaypoints.client.mixin;

import com.wwaypoints.client.screen.UiToastRenderer;
import java.util.BitSet;
import net.minecraft.client.gui.GuiGraphics;
//? if >=26.1
/*import net.minecraft.client.gui.GuiGraphicsExtractor;*/
import net.minecraft.client.gui.components.toasts.Toast;
//? if >=1.21.2 {
import net.minecraft.client.gui.components.toasts.ToastManager;
//?} else {
/*import net.minecraft.client.gui.components.toasts.ToastComponent;*/
//?}
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** One screen-space pass, after vanilla allocates and draws its own toast slots. */
//? if >=1.21.2 {
@Mixin(ToastManager.class)
//?} else {
//@Mixin(ToastComponent.class)
//?}
public class ToastOverlayMixin {
	@Shadow @Final private BitSet occupiedSlots;

	//? if >=26.1 {
	/*@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void wwaypoints$renderNotices(GuiGraphicsExtractor extractor, CallbackInfo ci) {
		UiToastRenderer.render(new GuiGraphics(extractor), occupiedSlots.length() * Toast.SLOT_HEIGHT);
	}
	*///?} else {
	@Inject(method = "render", at = @At("TAIL"))
	private void wwaypoints$renderNotices(GuiGraphics graphics, CallbackInfo ci) {
		UiToastRenderer.render(graphics, occupiedSlots.length() * Toast.SLOT_HEIGHT);
	}
	//?}
}
