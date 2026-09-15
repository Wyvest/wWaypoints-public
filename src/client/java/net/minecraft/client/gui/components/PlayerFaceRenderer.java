//? if >=26.1 && fabric {
/*package net.minecraft.client.gui.components;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.entity.player.PlayerSkin;

// Compatibility facade for the pre-26 static player-face helper.
public final class PlayerFaceRenderer {
	private static final float FACE_U = 8.0F;
	private static final float FACE_V = 8.0F;
	private static final float HAT_U = 40.0F;
	private static final float HAT_V = 8.0F;
	private static final int SKIN_SIZE = 64;

	private PlayerFaceRenderer() {
	}

	public static void draw(GuiGraphics graphics, PlayerSkin skin, int x, int y, int size) {
		draw(graphics, skin, x, y, size, 0xFFFFFFFF);
	}

	public static void draw(GuiGraphics graphics, PlayerSkin skin, int x, int y, int size, int tintArgb) {
		if (graphics == null || skin == null || skin.body() == null) {
			return;
		}
		var texture = skin.body().texturePath();
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, FACE_U, FACE_V, size, size, 8, 8, SKIN_SIZE, SKIN_SIZE, tintArgb);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, HAT_U, HAT_V, size, size, 8, 8, SKIN_SIZE, SKIN_SIZE, tintArgb);
	}
}
*///?}
