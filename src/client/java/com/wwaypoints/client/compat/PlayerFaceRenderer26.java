//? if >=26.1 && (neoforge || forge) {
/*package com.wwaypoints.client.compat;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.entity.player.PlayerSkin;

// Loader-safe facade for the pre-26 static player-face helper.
public final class PlayerFaceRenderer26 {
	private PlayerFaceRenderer26() {}

	public static void draw(GuiGraphics graphics, PlayerSkin skin, int x, int y, int size) {
		draw(graphics, skin, x, y, size, 0xFFFFFFFF);
	}

	public static void draw(GuiGraphics graphics, PlayerSkin skin, int x, int y, int size, int tintArgb) {
		if (graphics == null || skin == null || skin.body() == null) return;
		var texture = skin.body().texturePath();
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 8.0F, 8.0F, size, size, 8, 8, 64, 64, tintArgb);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 40.0F, 8.0F, size, size, 8, 8, 64, 64, tintArgb);
	}
}
*///?}
