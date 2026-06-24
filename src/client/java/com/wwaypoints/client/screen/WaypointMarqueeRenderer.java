package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

final class WaypointMarqueeRenderer {
	private static final int FILL = 0x20358AD6;
	private static final int BORDER = 0xFF4C9AFF;

	private WaypointMarqueeRenderer() {
	}

	static boolean rowIntersects(
		int rowY,
		int rowHeight,
		int listLeft,
		int listWidth,
		int marqueeStartX,
		int marqueeStartY,
		int marqueeEndX,
		int marqueeEndY
	) {
		int minX = Math.min(marqueeStartX, marqueeEndX);
		int maxX = Math.max(marqueeStartX, marqueeEndX);
		int minY = Math.min(marqueeStartY, marqueeEndY);
		int maxY = Math.max(marqueeStartY, marqueeEndY);
		int rowRight = listLeft + listWidth;
		int rowBottom = rowY + rowHeight;
		return maxX >= listLeft && minX <= rowRight && maxY >= rowY && minY <= rowBottom;
	}

	static void render(
		GuiGraphics guiGraphics,
		int listLeft,
		int listTop,
		int listWidth,
		int listHeight,
		int marqueeStartX,
		int marqueeStartY,
		int marqueeEndX,
		int marqueeEndY
	) {
		int minX = Math.max(Math.min(marqueeStartX, marqueeEndX), listLeft);
		int maxX = Math.min(Math.max(marqueeStartX, marqueeEndX), listLeft + listWidth);
		int minY = Math.max(Math.min(marqueeStartY, marqueeEndY), listTop);
		int maxY = Math.min(Math.max(marqueeStartY, marqueeEndY), listTop + listHeight);

		guiGraphics.fill(minX, minY, maxX, maxY, FILL);
		guiGraphics.fill(minX, minY, maxX, minY + 1, BORDER);
		guiGraphics.fill(minX, maxY - 1, maxX, maxY, BORDER);
		guiGraphics.fill(minX, minY, minX + 1, maxY, BORDER);
		guiGraphics.fill(maxX - 1, minY, maxX, maxY, BORDER);
	}
}
