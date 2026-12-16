package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class WaypointListStatusToastRenderer {
	private WaypointListStatusToastRenderer() {
	}

	static boolean render(
		GuiGraphics guiGraphics,
		Font font,
		String text,
		long untilMs,
		int windowLeft,
		int windowTop,
		int windowWidth,
		int windowHeight,
		AbstractWidget anchorButton
	) {
		if (text == null || text.isBlank()) {
			return false;
		}
		long now = System.currentTimeMillis();
		if (now > untilMs) {
			return true;
		}
		int w = font.width(text) + 10;
		int h = 14;
		int x0 = windowLeft + 8;
		int y0 = windowTop + 26;
		if (anchorButton != null && WidgetVisibility.get(anchorButton)) {
			x0 = anchorButton.getX() + (anchorButton.getWidth() - w) / 2;
			y0 = anchorButton.getY() - h - 6;
		}
		int minX = windowLeft + 8;
		int maxX = windowLeft + windowWidth - 8 - w;
		int minY = windowTop + 8;
		int maxY = windowTop + windowHeight - 8 - h;
		x0 = Mth.clamp(x0, minX, Math.max(minX, maxX));
		y0 = Mth.clamp(y0, minY, Math.max(minY, maxY));
		guiGraphics.fill(x0, y0, x0 + w, y0 + h, 0x80202020);
		guiGraphics.drawString(font, Component.literal(text), x0 + 5, y0 + 3, 0xFFBFC7D0, false);
		return false;
	}
}







