package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import java.util.Set;

final class WaypointListMarqueeController {
	private WaypointListMarqueeController() {
	}

	static void start(WaypointListScreen screen, double mouseX, double mouseY) {
		screen.marqueeActive = true;
		screen.marqueeDragging = false;
		screen.marqueeAdditive = UiInputUtil.isShiftDown();
		screen.marqueeStartX = (int)mouseX;
		screen.marqueeStartY = (int)mouseY;
		screen.marqueeEndX = screen.marqueeStartX;
		screen.marqueeEndY = screen.marqueeStartY;
		screen.marqueeStartContentY = (mouseY - screen.listTop) + screen.listScroll;
		screen.marqueeEndContentY = screen.marqueeStartContentY;

		screen.marqueeBaseSelectedIds.clear();
		if (screen.marqueeAdditive) {
			screen.marqueeBaseSelectedIds.addAll(additiveBase(screen.multiSelectedIds, screen.selected));
		} else {
			screen.clearMultiSelection();
		}
	}

	/** A single selected row is kept as the primary row only, so a Shift box starts from it, as Shift-click does. */
	static Set<String> additiveBase(Set<String> markedIds, Waypoint primary) {
		return markedIds.isEmpty() && primary != null ? Set.of(primary.getId()) : markedIds;
	}

	static void update(WaypointListScreen screen, double mouseX, double mouseY) {
		screen.marqueeEndX = (int)mouseX;
		screen.marqueeEndY = (int)mouseY;
		screen.marqueeEndContentY = (mouseY - screen.listTop) + screen.listScroll;
		int dist = Math.abs(screen.marqueeEndX - screen.marqueeStartX) + Math.abs(screen.marqueeEndY - screen.marqueeStartY);
		if (dist > 3) {
			screen.marqueeDragging = true;
		}
		if (screen.marqueeDragging) {
			apply(screen);
		}
	}

	static void finish(WaypointListScreen screen) {
		if (!screen.marqueeDragging) {
			if (!screen.marqueeAdditive) {
				screen.clearMultiSelection();
			}
		} else {
			apply(screen);
			WaypointListSelectionController.promoteSingleSelectionUnlessDrafting(screen);
		}
		screen.marqueeActive = false;
		screen.marqueeDragging = false;
	}

	static void apply(WaypointListScreen screen) {
		int minX = Math.min(screen.marqueeStartX, screen.marqueeEndX);
		int maxX = Math.max(screen.marqueeStartX, screen.marqueeEndX);
		double minY = Math.min(screen.marqueeStartContentY, screen.marqueeEndContentY);
		double maxY = Math.max(screen.marqueeStartContentY, screen.marqueeEndContentY);

		screen.multiSelectedIds.clear();
		screen.multiSelectedIds.addAll(screen.marqueeBaseSelectedIds);
		for (int i = 0; i < screen.listEntries.size(); i++) {
			ListEntry entry = screen.listEntries.get(i);
			if (entry == null) {
				continue;
			}
			Waypoint waypoint = entry.waypoint;
			if (waypoint == null) {
				continue;
			}

			double rowTop = i * (double)screen.listSpacing;
			double rowBottom = rowTop + screen.listRowHeight;
			boolean intersects = maxX >= screen.listLeft && minX <= (screen.listLeft + screen.listWidth) && maxY >= rowTop && minY <= rowBottom;
			if (intersects) {
				screen.multiSelectedIds.add(waypoint.getId());
			}
		}
		screen.updateActionButtons();
	}

	static boolean rowIntersects(WaypointListScreen screen, int rowY) {
		return WaypointListViewportModel.rowIntersectsMarquee(
			rowY,
			screen.listRowHeight,
			screen.listLeft,
			screen.listWidth,
			screen.marqueeStartX,
			screen.marqueeStartY,
			screen.marqueeEndX,
			screen.marqueeEndY
		);
	}

	static void render(WaypointListScreen screen, net.minecraft.client.gui.GuiGraphics guiGraphics) {
		WaypointMarqueeRenderer.render(
			guiGraphics,
			screen.listLeft,
			screen.listTop,
			screen.listWidth,
			screen.listHeight,
			screen.marqueeStartX,
			screen.marqueeStartY,
			screen.marqueeEndX,
			screen.marqueeEndY
		);
	}
}







