package com.wwaypoints.client.screen;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class WaypointListListFeedbackRenderer {
	private WaypointListListFeedbackRenderer() {
	}

	static State render(WaypointListScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY, boolean multiDragging) {
		ResolvedDropTarget resolved = screen.draggingActive ? screen.computeDropTarget(mouseX, mouseY, multiDragging) : null;
		screen.currentDropTarget = screen.draggingActive ? resolved : null;
		WaypointListDropFeedbackModel.RenderState dropFeedback = WaypointListDropFeedbackModel.renderState(
			resolved,
			screen.isCustomSortOrder(),
			screen.dragSelectionHasFolder,
			screen.isRootScope()
		);
		long nowMs = System.currentTimeMillis();
		if (dropFeedback.blockHighlightActive()) {
			WaypointListDropFeedbackRenderer.renderContainerBlockHighlight(
				guiGraphics,
				screen.listEntries,
				screen.layoutRowTops,
				dropFeedback.blockTargetEntry(),
				dropFeedback.blockInvalid(),
				screen.listLeft,
				screen.listTop,
				screen.listWidth,
				screen.listHeight,
				screen.listRowHeight
			);
		}
		if (WaypointListScreen.DEBUG_FOLDER_TOP_DROP && screen.draggingActive && screen.dragSelectionHasFolder && screen.isRootScope() && screen.layoutRowTops != null) {
			List<Integer> folderIndices = screen.folderIndicesInList();
			if (!folderIndices.isEmpty()) {
				int firstIdx = folderIndices.getFirst();
				double top = screen.layoutRowTops[firstIdx];
				int zone = screen.folderTopDropZonePx();
				int y0 = (int)Math.max(screen.listTop, top - zone);
				int y1 = (int)Math.min(screen.listTop + screen.listHeight, top + zone);
				if (y1 > y0) {
					guiGraphics.fill(screen.listLeft + 1, y0, screen.listLeft + screen.listWidth - 1, y1, 0x2222FF22);
					if (mouseY <= top + zone) {
						guiGraphics.drawString(screen.waypointListFont(), Component.literal("TOP DROP ACTIVE"), screen.listLeft + 6, y0 + 2, 0xFFBFFFBF, false);
					}
				}
			}
		}
		if (WaypointListScreen.DEBUG_DROP_TARGET && screen.draggingActive && resolved != null) {
			String label = resolved.greenActive ? "DROP MODE: INTO" : "DROP MODE: REORDER";
			guiGraphics.drawString(screen.waypointListFont(), Component.literal(label), mouseX + 12, mouseY + 12, 0xFFB7E8FF, false);
		}
		return new State(resolved, dropFeedback, nowMs);
	}

	record State(ResolvedDropTarget resolved, WaypointListDropFeedbackModel.RenderState dropFeedback, long nowMs) {
	}
}







