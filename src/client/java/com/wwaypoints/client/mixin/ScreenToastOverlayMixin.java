package com.wwaypoints.client.mixin;

import com.wwaypoints.client.screen.UiToastRenderer;
import net.minecraft.client.gui.GuiGraphics;
//? if >=26.1
/*import net.minecraft.client.gui.GuiGraphicsExtractor;*/
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws connection notices on top of whatever screen is open.
 *
 * require = 0 on both injections is deliberate. This mixin config is "required",
 * so a mixin that fails to apply takes the game down on startup, and the render
 * entry point on Screen has moved more than once across the sixty-six targets
 * this mod builds for. Compiling proves nothing about whether a mixin applies,
 * that happens at runtime. Tolerating a missing target costs the notice over
 * vanilla screens on that version, which is a far better outcome than a crash;
 * the HUD path still covers ordinary play.
 *
 * The HUD path only covers ordinary play, because the HUD is rendered
 * underneath an open screen; without this, a notice would be hidden behind the
 * inventory, the pause menu or the title screen. Injecting at the tail of the
 * screen's own render puts it above the screen's content.
 *
 * This adds no widget, no listener and no focus. It is a draw call at the end of
 * a render that was happening anyway, so it cannot swallow a click or a key and
 * cannot pause or interrupt anything.
 */
//? if >=26.1 {
/*@Mixin(Screen.class)
public class ScreenToastOverlayMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
	private void wwaypoints$renderToastOverScreen(
		GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		UiToastRenderer.render(new GuiGraphics(extractor));
	}
}
*///?} else {
@Mixin(Screen.class)
public class ScreenToastOverlayMixin {
	@Inject(method = "render", at = @At("TAIL"), require = 0)
	private void wwaypoints$renderToastOverScreen(
		GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		UiToastRenderer.render(graphics);
	}
}
//?}
