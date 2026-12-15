package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

import java.util.List;

final class WaypointListScreenActions {
	private WaypointListScreenActions() {
	}

	static void closeScreen(WaypointListScreen screen) {
		WaypointListDeleteActions.flushPendingDeleteAnimation(screen);
		if (screen.client() != null) {
			WaypointsClient.onWaypointMenuClosed(screen.client());
			screen.client().setScreen(null);
			WaypointsClient.scheduleWaylandCursorRegrab(screen.client());
		}
	}

	static void deleteSelected(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && screen.currentBulkEditCollection() != null) {
			screen.deleteSelection(bulkSelection);
			return;
		}
		if (screen.selected == null) {
			return;
		}
		screen.deleteSelection(List.of(screen.selected));
	}

	static void refreshWaypointsList(WaypointListScreen screen) {
		screen.applySearchFilter();
		screen.rebuildList();
		screen.updateActionButtons();
	}

	static void cancelDetailsDrag(WaypointListScreen screen) {
		screen.outlineOpacityHeaderDrag = false;
		screen.fillOpacityHeaderDrag = false;
		screen.hsvDragSv = false;
		screen.hsvDragHue = false;
	}

	static boolean finishDetailsDrag(WaypointListScreen screen, MouseButtonEvent event) {
		boolean editable = (screen.multiSelectedIds.size() <= 1 || screen.isBulkEditActive()) && !screen.isCurrentEditLocked();
		if (!editable) {
			cancelDetailsDrag(screen);
			return false;
		}
		if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return false;
		}
		if (screen.fillOpacityHeaderDrag) {
			screen.fillOpacityHeaderDrag = false;
			WaypointListBlockOpacityController.updateFillOpacityFromHeader(screen, event.y(), true);
			return true;
		}
		if (screen.outlineOpacityHeaderDrag) {
			screen.outlineOpacityHeaderDrag = false;
			WaypointListBlockOpacityController.updateOutlineOpacityFromHeader(screen, event.y(), true);
			return true;
		}
		if (screen.hsvDragSv || screen.hsvDragHue) {
			screen.hsvDragSv = false;
			screen.hsvDragHue = false;
			return true;
		}
		return false;
	}
}







