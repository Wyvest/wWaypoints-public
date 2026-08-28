package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.WaypointIcons;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

final class WaypointListAnimatedIconRenderer {
	private WaypointListAnimatedIconRenderer() {
	}

	static void render(GuiGraphics guiGraphics, String iconId, int x, int y, float entryAnim, int fadeMaskRgb) {
		if (guiGraphics == null) {
			return;
		}
		float t = Mth.clamp(entryAnim, 0.0f, 1.0f);
		if (t <= 0.0f) {
			return;
		}
		float eased = UiAnimations.easeOutCubic(t);
		float scale = 0.88f + (0.12f * eased);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		float cx = x + 8.0f;
		float cy = y + 8.0f;
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(cx, cy);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(-cx, -cy);
		int iconArgb = scaleAlpha(0xFFFFFFFF, t);
		try {
			WaypointIcons.renderIcon(guiGraphics, iconId, x, y, 16, iconArgb);
		} catch (Exception ignored) {
		}
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
		int maskAlpha = ColorUtil.clampChannel(Math.round((1.0f - t) * 160.0f));
		if (maskAlpha > 0) {
			guiGraphics.fill(x, y, x + 16, y + 16, (maskAlpha << 24) | (fadeMaskRgb & 0x00FFFFFF));
		}
	}

	private static int scaleAlpha(int argb, float alphaMul) {
		int a = ColorUtil.clampChannel(Math.round(((argb >>> 24) & 0xFF) * Mth.clamp(alphaMul, 0.0F, 1.0F)));
		return (argb & 0x00FFFFFF) | (a << 24);
	}
}







