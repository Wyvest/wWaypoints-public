package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

final class WaypointListInsertionLineRenderer {
	private WaypointListInsertionLineRenderer() {
	}

	static void render(
		GuiGraphics guiGraphics,
		boolean showInsertionLine,
		DropTarget dropTarget,
		ResolvedDropTarget resolved,
		boolean showMoveIntoLine,
		List<ListEntry> listEntries,
		double[] layoutRowTops,
		int listLeft,
		int listWidth,
		int rowHeight
	) {
		if (!showInsertionLine || dropTarget == null || resolved == null) {
			return;
		}
		int lineY = dropTarget.dropAfter ? (resolved.rowY + rowHeight) : resolved.rowY;
		if (showMoveIntoLine && dropTarget.entry != null && (dropTarget.entry.folderHeader || dropTarget.entry.groupHeader) && layoutRowTops != null) {
			int targetIndex = listEntries.indexOf(dropTarget.entry);
			if (targetIndex >= 0 && targetIndex < listEntries.size()) {
				int baseIndent = dropTarget.entry.indent;
				int endIndex = targetIndex;
				for (int i = targetIndex + 1; i < listEntries.size(); i++) {
					ListEntry entry = listEntries.get(i);
					if (entry == null || entry.indent <= baseIndent) {
						break;
					}
					endIndex = i;
				}
				lineY = (int) Math.round(layoutRowTops[endIndex] + rowHeight);
			}
		}
		int lineX0 = listLeft + 6;
		int lineX1 = listLeft + listWidth - 6;
		guiGraphics.fill(lineX0, lineY, lineX1, lineY + 1, 0xFF8AD7FF);
		guiGraphics.fill(lineX0, lineY - 1, lineX1, lineY, 0x804C9AFF);
	}
}







