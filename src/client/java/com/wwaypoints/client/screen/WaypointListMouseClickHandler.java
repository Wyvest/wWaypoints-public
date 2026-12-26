package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

interface WaypointMouseClickFallback {
	boolean mouseClicked(MouseButtonEvent event, boolean doubleClick);
}

final class WaypointListMouseClickHandler {
	private WaypointListMouseClickHandler() {
	}

	static boolean mouseClicked(WaypointListScreen screen, MouseButtonEvent event, boolean doubleClick, WaypointMouseClickFallback fallback) {
		if (event == null) {
			return false;
		}
		if (WaypointListTickController.refreshIfSelectionReplaced(screen)) return true;
		if (screen.isUiInputBlockedNow()) {
			// Prevent double-actions during short confirm/commit animations.
			return true;
		}
		event = WaypointListScaleAnimation.scaleMouseEvent(screen, event);
        if (UiDropdown.handleGlobalClick(event, doubleClick)) return true;
		if (event.button() == 0) UiTextInputFocus.blurOutside(screen, event.x(), event.y());
		if (WaypointListNavigationActions.handleMouseNavigationButton(screen, event.button())) {
			return true;
		}
		if (screen.colorPickerExpanded && WaypointListColorPickerController.handleColorPickerOverlayClick(screen, event)) {
			return true;
		}
		WaypointListBlockOpacityController.unfocusOpacityFieldsIfClickAway(screen, event.x(), event.y());
		if (screen.contextMenuOpen) {
			if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && screen.handleContextMenuClick(event.x(), event.y())) {
				return true;
			}
			boolean overAny = screen.isMouseOverContextMenu(event.x(), event.y());
			if (!overAny) {
				screen.closeContextMenu();
				return true; // capture click (no click-through)
			}
			if (screen.isMouseOverContextMenu(event.x(), event.y())) {
				return true;
			}
		}

		boolean handled = false;
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			if (screen.isMouseOverList(event.x(), event.y())) {
				ListEntry entry = screen.entryAt(event.x(), event.y());
				// Finish a typed value while its own waypoint is still selected, as a left click does.
				screen.clearTextInputFocus();
				if (entry == null) {
					screen.clearMultiSelection();
					if (screen.selected != null) {
						screen.enterCreateMode(false);
					}
				} else if (screen.multiSelectedIds.isEmpty() || !screen.multiSelectedIds.contains(entry.waypoint.getId())) {
					screen.clearMultiSelection();
					screen.selectWaypoint(entry.waypoint);
				}
				screen.openContextMenu(entry, (int) event.x(), (int) event.y());
				return true;
			}
		}
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			if (WaypointListScrollbarInput.mouseClicked(screen, event)) {
				return true;
			}
			if (screen.waypointVisibleToggle != null && WidgetVisibility.get(screen.waypointVisibleToggle) && screen.waypointVisibleToggle.active && screen.waypointVisibleToggle.isMouseOver(event.x(), event.y())) {
				screen.toggleCurrentWaypointVisible();
				return true;
			}
			if (screen.labelHeaderWidget != null && WidgetVisibility.get(screen.labelHeaderWidget) && screen.labelHeaderWidget.active && screen.labelHeaderWidget.isMouseOver(event.x(), event.y())) {
				WaypointListBlockLabelEditActions.toggleLabelEnabled(screen);
				return true;
			}
			if (screen.labelToggleRow != null && WidgetVisibility.get(screen.labelToggleRow) && screen.labelToggleRow.active && screen.labelToggleRow.isMouseOver(event.x(), event.y())) {
				WaypointListBlockLabelEditActions.toggleLabelEnabled(screen);
				return true;
			}
			if (screen.blockHeaderWidget != null && WidgetVisibility.get(screen.blockHeaderWidget) && screen.blockHeaderWidget.active && screen.blockHeaderWidget.isMouseOver(event.x(), event.y())) {
				WaypointListBlockLabelEditActions.toggleBlockEnabled(screen);
				return true;
			}
			if (screen.blockToggleRow != null && WidgetVisibility.get(screen.blockToggleRow) && screen.blockToggleRow.active && screen.blockToggleRow.isMouseOver(event.x(), event.y())) {
				WaypointListBlockLabelEditActions.toggleBlockEnabled(screen);
				return true;
			}
			boolean allowDetailsEditing = (screen.multiSelectedIds.size() <= 1 || screen.isBulkEditActive()) && !screen.isCurrentEditLocked();
			if (allowDetailsEditing) {
				if (WaypointListColorPickerController.handleColorSwatchClick(screen, event.x(), event.y(), doubleClick)) {
					return true;
				}
				if (WaypointListBlockOpacityController.blockOpacityControlsEnabled(screen) && WaypointListBlockOpacityController.isMouseOverOutlineOpacityHeader(screen, event.x(), event.y())) {
					screen.outlineOpacityHeaderDrag = true;
					screen.opacityDragMouseX = event.x();
					WaypointListBlockOpacityController.updateOutlineOpacityFromHeader(screen, event.y(), false);
					return true;
				}
				if (WaypointListBlockOpacityController.blockOpacityControlsEnabled(screen) && WaypointListBlockOpacityController.isMouseOverFillOpacityHeader(screen, event.x(), event.y())) {
					screen.fillOpacityHeaderDrag = true;
					screen.opacityDragMouseX = event.x();
					WaypointListBlockOpacityController.updateFillOpacityFromHeader(screen, event.y(), false);
					return true;
				}
				if (WaypointListColorPickerController.isMouseOverHsvSquare(screen, event.x(), event.y())) {
					screen.hsvDragSv = true;
					WaypointListColorPickerController.updateHsvFromSquare(screen, event.x(), event.y(), screen.selected != null || screen.isBulkEditActive());
					WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
					return true;
				}
				if (WaypointListColorPickerController.isMouseOverHsvHue(screen, event.x(), event.y())) {
					screen.hsvDragHue = true;
					WaypointListColorPickerController.updateHueFromSlider(screen, event.y(), screen.selected != null || screen.isBulkEditActive());
					WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
					return true;
				}
			}

			ListEntry entry = screen.entryAt(event.x(), event.y());
			if (entry == null && screen.isMouseOverList(event.x(), event.y())) {
				screen.pendingMultiSelectClick = false;
				screen.pendingMultiSelectId = null;
				screen.clearTextInputFocus();
				screen.pendingListBlankClick = true;
				screen.pendingListBlankX = (int) event.x();
				screen.pendingListBlankY = (int) event.y();
				screen.draggingEntry = null;
				screen.draggingActive = false;
				return true;
			}
			if (entry != null) {
				screen.pendingListBlankClick = false;
				screen.clearTextInputFocus();
				WaypointListMouseDragHandler.rememberGrabPoint(screen, entry, event.x(), event.y());
				boolean startDrag = WaypointListSelectionController.onListEntryClick(screen, entry, event.x());
				if (doubleClick && !UiInputUtil.isShiftDown() && !screen.isOverFoldControl(entry, event.x())) {
					screen.draggingEntry = null;
					screen.draggingActive = false;
					screen.pendingMultiSelectClick = false;
					screen.pendingMultiSelectId = null;
					handled = screen.handleListEntryDoubleClick(entry);
					return handled || fallback.mouseClicked(event, doubleClick);
				}
				if (WaypointListRules.shouldArmListDrag(startDrag, doubleClick,
					screen.isOverFoldControl(entry, event.x()), screen.isDragStartAllowed(entry, event.x()))) {
					screen.draggingEntry = entry;
					screen.draggingActive = false;
					screen.draggingStartX = (int) event.x();
					screen.draggingStartY = (int) event.y();
				} else {
					screen.draggingEntry = null;
					screen.draggingActive = false;
				}
				handled = true;
			}
		}
		return handled || fallback.mouseClicked(event, doubleClick);
	}
}







