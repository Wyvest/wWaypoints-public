package com.wwaypoints.client.screen;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

final class WaypointListDropFeedbackRenderer {
	private WaypointListDropFeedbackRenderer() {
	}

	static void renderContainerBlockHighlight(
		GuiGraphics guiGraphics,
		List<ListEntry> entries,
		double[] rowTops,
		ListEntry targetEntry,
		boolean invalid,
		int listLeft,
		int listTop,
		int listWidth,
		int listHeight,
		int rowHeight
	) {
		if (guiGraphics == null || entries == null || rowTops == null || targetEntry == null) {
			return;
		}
		int targetIndex = entries.indexOf(targetEntry);
		if (targetIndex < 0 || targetIndex >= entries.size()) {
			return;
		}
		int baseIndent = targetEntry.indent;
		int endIndex = targetIndex;
		for (int i = targetIndex + 1; i < entries.size(); i++) {
			ListEntry entry = entries.get(i);
			if (entry == null || entry.indent <= baseIndent) {
				break;
			}
			endIndex = i;
		}
		double top = rowTops[targetIndex];
		double bottom = rowTops[endIndex] + rowHeight;
		int y0 = (int)Math.max(top, listTop);
		int y1 = (int)Math.min(bottom, listTop + listHeight);
		if (y1 <= y0) {
			return;
		}
		int baseColor = invalid ? 0x663B0E0E : 0x663A4C3C;
		guiGraphics.fill(listLeft + 1, y0, listLeft + listWidth - 1, y1, baseColor);
		double headerBottom = top + rowHeight;
		int hy0 = (int)Math.max(top, listTop);
		int hy1 = (int)Math.min(headerBottom, listTop + listHeight);
		if (hy1 > hy0) {
			int baseAlpha = (baseColor >>> 24) & 0xFF;
			int headerAlpha = Math.min(0xFF, baseAlpha + 0x22);
			int headerColor = (headerAlpha << 24) | (baseColor & 0xFFFFFF);
			guiGraphics.fill(listLeft + 1, hy0, listLeft + listWidth - 1, hy1, headerColor);
		}
	}
}







