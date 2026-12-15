package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import net.minecraft.client.gui.GuiGraphics;

final class WaypointListRenderer {
	private WaypointListRenderer() {
	}

	static void render(WaypointListScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
		int clipLeft = screen.listLeft;
		int clipTop = screen.listTop;
		int clipRight = screen.listLeft + screen.listWidth;
		int clipBottom = screen.listTop + screen.listHeight;
		guiGraphics.enableScissor(screen.sc(clipLeft), screen.sc(clipTop), screen.scCeil(clipRight), screen.scCeil(clipBottom));
		try {
			screen.ensureLayoutCache();
			int contentHeight = (int) Math.round(screen.layoutContentHeight);
			double clamped = screen.clampListScroll(screen.listScroll, contentHeight);
			if (clamped != screen.listScroll) {
				screen.listScroll = clamped;
				screen.ensureLayoutCache();
			}

			boolean multiDragging = screen.draggingActive
				&& screen.draggingEntry != null
				&& screen.draggingEntry.waypoint != null
				&& screen.dragSelectionIds.size() > 1;

			WaypointListListFeedbackRenderer.State feedback = WaypointListListFeedbackRenderer.render(screen, guiGraphics, mouseX, mouseY, multiDragging);
			ResolvedDropTarget resolved = feedback.resolved();
			WaypointListDropFeedbackModel.RenderState dropFeedback = feedback.dropFeedback();
			DropTarget dropTarget = dropFeedback.dropTarget();
			ListEntry dropTargetEntry = dropFeedback.dropTargetEntry();
			boolean showInvalid = dropFeedback.showInvalid();
			boolean showDropInto = dropFeedback.showDropInto();
			boolean showDropIntoIntentOnly = dropFeedback.showDropIntoIntentOnly();
			boolean blockHighlightActive = dropFeedback.blockHighlightActive();
			boolean showPreciseInvalid = dropFeedback.showPreciseInvalid();
			boolean showPreciseMoveInto = dropFeedback.showPreciseMoveInto();
			boolean showMoveIntoLine = dropFeedback.showMoveIntoLine();
			boolean showInsertionLine = dropFeedback.showInsertionLine();
			long nowMs = feedback.nowMs();

			if (screen.layoutRowTops != null) {
				int end = screen.listLayout.endVisible();
				for (int i = screen.listLayout.firstVisible(screen.listRowHeight); i < end; i++) {
					ListEntry entry = screen.listEntries.get(i);
					if (entry == null) {
						continue;
					}
					double baseY = screen.layoutRowTops[i];
					if (baseY + screen.listRowHeight < screen.listTop || baseY > screen.listTop + screen.listHeight) {
						continue;
					}

					float entryAnim = screen.layoutRowReveal != null && i < screen.layoutRowReveal.length ? screen.layoutRowReveal[i] : 1.0f;
					if (!entry.folderHeader && !entry.groupHeader && entryAnim <= 0.0f) {
						continue;
					}
					int drawYForMarquee = (int) Math.round(baseY - (int) Math.round((1.0f - entryAnim) * 6.0f));
					WaypointListRowRenderState.State rowState = WaypointListRowRenderState.create(
						entry,
						baseY,
						entryAnim,
						screen.listRowHeight,
						screen.listLeft,
						screen.listWidth,
						mouseY,
						screen.isMouseOverList(mouseX, mouseY),
						blockHighlightActive,
						screen.selected != null ? screen.selected.getId() : null,
						screen.passiveSelectedId,
						screen.multiSelectedIds,
						screen.draggingActive,
						screen.draggingEntry,
						multiDragging,
						dropTargetEntry,
						showInvalid,
						showDropInto,
						screen.marqueeDragging && WaypointListMarqueeController.rowIntersects(screen, drawYForMarquee),
						nowMs,
						screen.lastDropSuccessAtMs,
						screen.lastDropSuccessIds,
						screen.lastDropRejectedAtMs,
						screen.lastDropRejectedIds,
						screen.lastDimConvertHighlightId,
						screen.lastDimConvertHighlightAtMs
					);
					int drawY = rowState.drawY();
					boolean hovered = rowState.hovered();
					boolean isSelected = rowState.selected();
					boolean isMulti = rowState.multi();
					boolean isDragging = rowState.dragging();
					boolean isDropTarget = rowState.dropTarget();
					boolean showInvalidRow = rowState.invalidRow();
					boolean showDropIntoRow = rowState.dropIntoRow();
					boolean inMarquee = rowState.inMarquee();
					boolean dropSuccess = rowState.dropSuccess();
					boolean dropRejected = rowState.dropRejected();
					int rowLeft = rowState.rowLeft();
					int rowRight = rowState.rowRight();

					double clipRowTop = screen.layoutRowClipTops != null && i < screen.layoutRowClipTops.length ? screen.layoutRowClipTops[i] : clipTop;
					double clipRowBottom = screen.layoutRowClipBottoms != null && i < screen.layoutRowClipBottoms.length ? screen.layoutRowClipBottoms[i] : clipBottom;
					if (clipRowBottom <= clipRowTop) {
						continue;
					}
					int rowClipTop = (int) Math.max(clipRowTop, clipTop);
					int rowClipBottom = (int) Math.min(clipRowBottom, clipBottom);
					boolean clippedRow = rowClipTop > clipTop || rowClipBottom < clipBottom;
					if (clippedRow) {
						guiGraphics.enableScissor(screen.sc(clipLeft), screen.sc(rowClipTop), screen.scCeil(clipRight), screen.scCeil(rowClipBottom));
					}

					if (isDragging) {
						WaypointListRowTransientRenderer.renderDraggingPlaceholder(guiGraphics, rowLeft, rowRight, drawY, screen.listRowHeight, entryAnim);
						if (clippedRow) {
							guiGraphics.disableScissor();
						}
						continue;
					}

					WaypointListDeleteActions.RowAnimationState deleteState = WaypointListDeleteActions.rowAnimationState(
						screen.pendingDeleteCommitAtMs,
						screen.deleteAnimStartAtMs,
						entry.waypoint,
						nowMs
					);
					boolean deleting = WaypointListRowTransientRenderer.pushDeleteTransform(guiGraphics, deleteState, rowLeft, drawY, screen.listWidth, screen.listRowHeight);

					int bg = WaypointListRowBackgroundRenderer.render(
						guiGraphics,
						rowLeft,
						rowRight,
						drawY,
						screen.listRowHeight,
						entry.indent,
						entry.waypoint.getColor(),
						entryAnim,
						showPreciseInvalid,
						showPreciseMoveInto,
						showInvalidRow,
						showDropIntoRow,
						showDropIntoIntentOnly,
						isDropTarget,
						isSelected,
						inMarquee,
						hovered,
						isMulti,
						dropSuccess,
						dropRejected,
						rowState.dimConvertHighlight(),
						nowMs,
						screen.lastDropSuccessAtMs,
						screen.lastDimConvertHighlightAtMs
					);
					boolean mapPanel = screen instanceof WaypointMapListPanel;
					int contentRight = mapPanel ? rowRight - WaypointMapListPanel.EDIT_ZONE_WIDTH : rowRight;
					WaypointListRowContentRenderer.render(
						guiGraphics,
						screen.waypointListFont(),
						entry,
						rowLeft,
						contentRight,
						drawY,
						screen.listRowHeight,
						screen.listInnerPadding,
						bg,
						entryAnim,
						screen.searchBox != null && !screen.searchBox.getValue().isBlank(),
						screen.foldedFolderIds,
						screen.closingFolderIds,
						screen.foldedGroupIds,
						screen.closingGroupIds,
						showDropIntoRow,
						isDropTarget,
						showDropIntoIntentOnly,
						WaypointListScreen.FOLDER_ICON_TEXT_GAP,
						screen::folderIconTexture,
						waypoint -> WaypointListStyleEditingController.rowIconSource(screen, waypoint),
						waypoint -> WaypointListStyleEditingController.rowBlockIconId(screen, waypoint),
						WaypointListStyleEditingController::rowCustomIconFile,
						WaypointsClient.getConfig(),
						mapPanel ? null : WaypointListScreen.LOCK_ICON_TEX,
						WaypointListHoverDistance.label(screen, entry.waypoint,
							hovered && mouseY >= rowClipTop && mouseY < rowClipBottom && !screen.draggingActive)
					);
					if (mapPanel) {
						((WaypointMapListPanel) screen).renderEditStateIcon(guiGraphics, entry.waypoint, rowRight, drawY, screen.listRowHeight, entryAnim);
					}
					if (!deleting && drawY + screen.listRowHeight > rowClipTop && drawY < rowClipBottom) {
						WaypointListArrivalRenderer.render(guiGraphics, entry.waypoint.getId(), rowLeft, rowRight,
							drawY, screen.listRowHeight, entryAnim);
					}
					if (deleting) {
						WaypointListRowTransientRenderer.renderDeleteOverlayAndPop(guiGraphics, deleteState, rowLeft, rowRight, drawY, screen.listRowHeight);
					}
					if (clippedRow) {
						guiGraphics.disableScissor();
					}
				}

				WaypointListInsertionLineRenderer.render(
					guiGraphics,
					showInsertionLine,
					dropTarget,
					resolved,
					showMoveIntoLine,
					screen.listEntries,
					screen.layoutRowTops,
					screen.listLeft,
					screen.listWidth,
					screen.listRowHeight
				);

				if (screen.marqueeDragging) {
					WaypointListMarqueeController.render(screen, guiGraphics);
				}

				if (screen.draggingActive && screen.draggingEntry != null) {
					WaypointListDragPreviewRenderer.renderScreenPreview(
						guiGraphics,
						screen.waypointListFont(),
						mouseX,
						mouseY,
						screen.draggingEntry,
						multiDragging,
						showInvalid,
						screen.dragSelectionIds.isEmpty() ? screen.multiSelectedIds.size() : screen.dragSelectionIds.size(),
						screen.dragClickOffsetX,
						screen.dragClickOffsetY,
						screen.listWidth,
						screen.listInnerPadding,
						screen.listRowHeight,
						() -> WaypointListStyleEditingController.rowIconSource(screen, screen.draggingEntry.waypoint),
						() -> WaypointListStyleEditingController.rowBlockIconId(screen, screen.draggingEntry.waypoint),
						() -> WaypointListStyleEditingController.rowCustomIconFile(screen.draggingEntry.waypoint),
						WaypointListScreen.FOLDER_OPEN_ICON_TEX,
						WaypointListScreen.FOLDER_FOLD_BUTTON_W,
						WaypointListScreen.FOLDER_ICON_TEXT_GAP,
						WaypointListScreen.GROUP_FOLD_BUTTON_W,
						screen::isRectFullyInsideListViewport,
						(g, filename, x, y, w, h) -> WaypointIconPreviewRenderer.renderCustom(g, screen.waypointListFont(), filename, x, y, w, h)
					);
				}
			}

			if (screen.listEntries.isEmpty()) {
				WaypointListRowTransientRenderer.renderEmptyMessage(guiGraphics, screen.waypointListFont(), screen.listLeft, screen.listTop);
			}
		} finally {
			guiGraphics.disableScissor();
		}
		screen.renderListScrollbar(guiGraphics);
	}
}







