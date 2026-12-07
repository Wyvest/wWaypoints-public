package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

interface WaypointMouseDragFallback {
	boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY);
}

interface WaypointMouseReleaseFallback {
	boolean mouseReleased(MouseButtonEvent event);
}

final class WaypointListMouseDragHandler {
	private WaypointListMouseDragHandler() {
	}

	static boolean mouseDragged(
		WaypointListScreen screen,
		MouseButtonEvent event,
		double deltaX,
		double deltaY,
		WaypointMouseDragFallback fallback
	) {
		if (event == null) {
			return false;
		}
		float renderScaleX = WaypointListScaleAnimation.renderScaleX(screen);
		float renderScaleY = WaypointListScaleAnimation.renderScaleY(screen);
		event = WaypointListScaleAnimation.scaleMouseEvent(screen, event);
		if (UiDropdown.handleGlobalDrag(event)) return true;
		deltaX = deltaX / renderScaleX;
		deltaY = deltaY / renderScaleY;
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			if (WaypointListScrollbarInput.mouseDragged(screen, event)) {
				return true;
			}
			boolean allowDetailsEditing = (screen.multiSelectedIds.size() <= 1 || screen.isBulkEditActive()) && !screen.isCurrentEditLocked();
			if (allowDetailsEditing) {
				if (screen.outlineOpacityHeaderDrag) {
					screen.opacityDragMouseX = event.x();
					WaypointListBlockOpacityController.updateOutlineOpacityFromHeader(screen, event.y(), false);
					return true;
				}
				if (screen.fillOpacityHeaderDrag) {
					screen.opacityDragMouseX = event.x();
					WaypointListBlockOpacityController.updateFillOpacityFromHeader(screen, event.y(), false);
					return true;
				}
				if (screen.hsvDragSv) {
					if (screen.colorPresetEditMode) {
						WaypointListColorPickerController.updateColorPresetHsvFromSquare(screen, event.x(), event.y());
					} else {
						WaypointListColorPickerController.updateHsvFromSquare(screen, event.x(), event.y(), screen.selected != null || screen.isBulkEditActive());
					}
					WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
					return true;
				}
				if (screen.hsvDragHue) {
					if (screen.colorPresetEditMode) {
						WaypointListColorPickerController.updateColorPresetHueFromSlider(screen, event.y());
					} else {
						WaypointListColorPickerController.updateHueFromSlider(screen, event.y(), screen.selected != null || screen.isBulkEditActive());
					}
					WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
					return true;
				}
			} else {
				screen.outlineOpacityHeaderDrag = false;
				screen.fillOpacityHeaderDrag = false;
				screen.hsvDragSv = false;
				screen.hsvDragHue = false;
			}
			if (screen.pendingListBlankClick) {
				if (WaypointListRules.shouldStartBlankListMarquee(
					screen.pendingListBlankClick,
					screen.pendingListBlankX,
					screen.pendingListBlankY,
					event.x(),
					event.y()
				)) {
					screen.pendingListBlankClick = false;
					WaypointListMarqueeController.start(screen, screen.pendingListBlankX, screen.pendingListBlankY);
					WaypointListMarqueeController.update(screen, event.x(), event.y());
					return true;
				}
			}
		}
		if (screen.marqueeActive) {
			WaypointListMarqueeController.update(screen, event.x(), event.y());
			return true;
		}
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && screen.draggingEntry != null) {
			if (!screen.draggingActive) {
				int dist = Math.abs((int) event.x() - screen.draggingStartX) + Math.abs((int) event.y() - screen.draggingStartY);
				if (dist > 3) {
					screen.draggingActive = true;
					screen.pendingMultiSelectClick = false;
					screen.pendingMultiSelectId = null;
					screen.dragSortWarningShown = false;
					int index = screen.listEntries.indexOf(screen.draggingEntry);
					int rowY = index >= 0 ? screen.rowTopForIndex(index) : (int) Math.round(event.y() - screen.listRowHeight / 2.0);
					int rowX = screen.listLeft;
					screen.dragClickOffsetX = (int) Math.round(event.x() - rowX);
					screen.dragClickOffsetY = (int) Math.round(event.y() - rowY);
					screen.captureDragSelection();
					screen.beginDragCollapseForSelection();
				}
			}
			if (screen.draggingActive) {
				return true;
			}
		}
		return fallback.mouseDragged(event, deltaX, deltaY);
	}

	static boolean mouseReleased(WaypointListScreen screen, MouseButtonEvent event, WaypointMouseReleaseFallback fallback) {
		if (event == null) {
			return false;
		}
		if (UiDropdown.handleGlobalRelease(event)) {
            WaypointListScrollbarInput.mouseReleased(screen, event);
            if (screen.draggingActive) screen.restoreDragCollapsedContainers();
            screen.draggingActive = false; screen.draggingEntry = null;
            screen.clearDragSelection();
            screen.marqueeActive = false; screen.marqueeDragging = false;
            screen.pendingListBlankClick = false; screen.pendingMultiSelectClick = false;
            screen.pendingMultiSelectId = null;
            screen.outlineOpacityHeaderDrag = false; screen.fillOpacityHeaderDrag = false;
            screen.hsvDragSv = false; screen.hsvDragHue = false;
            screen.setDragging(false);
            return true;
        }
        event = WaypointListScaleAnimation.scaleMouseEvent(screen, event);
		if (WaypointListScrollbarInput.mouseReleased(screen, event)) {
			return true;
		}
		if (screen.finishDetailsDrag(event)) {
			return true;
		}
		if (WaypointListRules.isBlankListClickRelease(screen.pendingListBlankClick, event.button())) {
			screen.pendingListBlankClick = false;
			screen.clearMultiSelection();
			if (screen.selected != null) {
				screen.enterCreateMode(false);
			}
			return true;
		}
		if (screen.marqueeActive && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			WaypointListMarqueeController.finish(screen);
			return true;
		}
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && screen.draggingEntry != null) {
			if (screen.finishListDrag(event)) {
				return true;
			}
		}
		if (screen.pendingMultiSelectClick && !screen.draggingActive) {
			screen.pendingMultiSelectClick = false;
			String id = screen.pendingMultiSelectId;
			screen.pendingMultiSelectId = null;
			screen.clearMultiSelection();
			if (id != null) {
				Waypoint wp = WaypointsClient.waypointManager.getById(id);
				if (wp != null) {
					screen.selectWaypoint(wp);
				}
			}
		}
		return fallback.mouseReleased(event);
	}
}







