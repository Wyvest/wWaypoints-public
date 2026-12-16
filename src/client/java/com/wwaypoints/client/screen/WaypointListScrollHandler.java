package com.wwaypoints.client.screen;

interface WaypointScrollFallback {
	boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY);
}

final class WaypointListScrollHandler {
	private WaypointListScrollHandler() {
	}

	static boolean mouseScrolled(
		WaypointListScreen screen,
		double mouseX,
		double mouseY,
		double deltaX,
		double deltaY,
		WaypointScrollFallback fallback
	) {
		mouseX = WaypointListScaleAnimation.scaledMouseX(screen, mouseX);
		mouseY = WaypointListScaleAnimation.scaledMouseY(screen, mouseY);
		if (UiDropdown.handleGlobalScroll(mouseX, mouseY, deltaY)) {
			return true;
		}
		if (screen.colorPickerExpanded && WaypointListColorPickerController.isMouseOverColorPickerOverlay(screen, mouseX, mouseY)) {
			return true;
		}
		if (screen.contextMenuOpen) {
			screen.closeContextMenu();
			return true;
		}
		if (screen.isMouseOverList(mouseX, mouseY)) {
			screen.ensureLayoutCache();
			int contentHeight = (int) Math.round(screen.layoutContentHeight);
			double next = screen.clampListScroll(screen.listScroll - deltaY * 12.0, contentHeight);
			if (next != screen.listScroll) {
				screen.listScroll = next;
				if (screen.marqueeActive) {
					WaypointListMarqueeController.update(screen, mouseX, mouseY);
				}
				return true;
			}
		} else if (WaypointListDetailsStateController.isMouseOverDetailsScrollArea(screen, mouseX, mouseY)) {
			double next = WaypointListDetailsStateController.clampDetailsScroll(screen, screen.detailsScroll - deltaY * 12.0);
			if (next != screen.detailsScroll) {
				screen.detailsScroll = next;
				WaypointListDetailsStateController.updateDetailsScrollPositions(screen);
				return true;
			}
		}
		return fallback.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
	}
}







