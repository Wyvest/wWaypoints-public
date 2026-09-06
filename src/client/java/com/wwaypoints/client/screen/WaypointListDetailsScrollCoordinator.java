package com.wwaypoints.client.screen;

import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointListDetailsScrollCoordinator {
	private WaypointListDetailsScrollCoordinator() {
	}

	static int viewportTop(WaypointListScreen screen) {
		return screen.sharedFolderEditor != null ? screen.sharedFolderEditor.viewportTop() : screen.detailsScrollTop;
	}

	static boolean isMouseOverDetailsScrollArea(WaypointListScreen screen, double mouseX, double mouseY) {
		return WaypointListViewportModel.detailsScrollAreaContains(
			screen.detailsScrollState.isEmpty(),
			mouseX,
			mouseY,
			screen.detailsScrollLeft,
			viewportTop(screen),
			screen.detailsScrollWidth,
			screen.detailsScrollBottom
		);
	}

	static double clampDetailsScroll(WaypointListScreen screen, double value) {
		return WaypointListViewportModel.clampDetailsScroll(value, screen.detailsScrollContentHeight, viewportTop(screen), screen.detailsScrollBottom);
	}

	static void registerDetailsScrollWidget(WaypointListScreen screen, AbstractWidget widget, DetailsColumn column) {
		if (widget == null) {
			return;
		}
		screen.detailsScrollState.add(widget, column, screen.detailsScrollTop);
	}

	static void layoutPropertiesWidgets(WaypointListScreen screen) {
		screen.propertiesPanelBottom = WaypointDetailsPropertiesLayout.layout(
			screen.propertiesPanelLeft,
			screen.propertiesPanelTop,
			screen.propertiesPanelWidth,
			screen.settingsRowGap,
			screen.propertiesHeaderWidget,
			screen.openClumpToggleButton,
			screen.deleteOnArrivalToggleButton
		);
	}

	static void snapshotDetailsDesiredVisibility(WaypointListScreen screen) {
		if (screen.sharedFolderEditor != null) screen.sharedFolderEditor.updateVisibility();
		screen.detailsScrollState.snapshotDesiredState();
	}

	static void layoutDetailsScrollWidgets(WaypointListScreen screen) {
		WaypointListDetailsPanelController.layoutDetailsScrollWidgets(screen);
	}

	static void updateDetailsScrollPositions(WaypointListScreen screen) {
		if (screen.sharedFolderEditor != null && screen.sharedFolderEditor.active()) {
			screen.sharedFolderEditor.layout();
			return;
		}
		screen.detailsScrollState.applyScrollPositions(screen.detailsScroll, screen.detailsScrollTop, screen.detailsScrollBottom);
	}
}







