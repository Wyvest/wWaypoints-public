package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

final class TemplateListUi {
	private TemplateListUi() {
	}

	static boolean contains(double mouseX, double mouseY, int listX, int listY, int listW, int listH) {
		return mouseX >= listX && mouseX <= listX + listW && mouseY >= listY && mouseY <= listY + listH;
	}

	static int indexAt(double mouseY, int listY, int rowH, int visibleRows, int scrollRow, int size) {
		int row = (int)((mouseY - listY) / rowH);
		if (row < 0 || row >= visibleRows) return -1;
		int idx = scrollRow + row;
		return idx >= 0 && idx < size ? idx : -1;
	}

	static void renderScrollbar(GuiGraphics g, int size, int visibleRows, int scrollRow, int listX, int listY, int listW, int listH) {
		if (size <= visibleRows) {
			return;
		}
		int trackX = listX + listW + 3;
		int trackY0 = listY;
		int trackY1 = listY + listH;
		int trackH = trackY1 - trackY0;
		int thumbH = Math.max(18, (int)Math.round((double)visibleRows / (double)size * trackH));
		int maxRow = Math.max(1, size - visibleRows);
		int thumbY = trackY0 + (int)Math.round((scrollRow / (double)maxRow) * (trackH - thumbH));
		g.fill(trackX, trackY0, trackX + 2, trackY1, 0x3FFFFFFF);
		g.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xB0FFFFFF);
	}
}
