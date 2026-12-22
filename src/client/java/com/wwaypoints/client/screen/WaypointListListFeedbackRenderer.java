package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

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
		return new State(resolved, dropFeedback, nowMs);
	}

	record State(ResolvedDropTarget resolved, WaypointListDropFeedbackModel.RenderState dropFeedback, long nowMs) {
	}
}







