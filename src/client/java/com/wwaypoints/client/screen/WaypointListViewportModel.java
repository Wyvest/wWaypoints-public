package com.wwaypoints.client.screen;

final class WaypointListViewportModel {
	private WaypointListViewportModel() {
	}

	static int sc(int value) {
		return value;
	}

	static int scCeil(int value) {
		return value;
	}

	static double clampListScroll(double value, int contentHeight, int listHeight, int listScrollPadding) {
		return UiListViewport.clampScroll(value, contentHeight, listHeight, listScrollPadding);
	}

	static int rowTopForIndex(int index, double[] layoutRowTops, int listTop, double listScroll, int listSpacing) {
		if (layoutRowTops == null || index < 0 || index >= layoutRowTops.length) {
			return UiListViewport.rowTopForIndex(listTop, listScroll, listSpacing, index);
		}
		return (int)Math.round(layoutRowTops[index]);
	}

	static boolean detailsScrollAreaContains(
		boolean detailsEmpty,
		double mouseX,
		double mouseY,
		int detailsScrollLeft,
		int detailsScrollTop,
		int detailsScrollWidth,
		int detailsScrollBottom
	) {
		return !detailsEmpty
			&& UiListViewport.containsWithNonNegativeWidth(
				mouseX,
				mouseY,
				detailsScrollLeft,
				detailsScrollTop,
				detailsScrollWidth,
				detailsScrollBottom
			);
	}

	static double clampDetailsScroll(double value, int detailsScrollContentHeight, int detailsScrollTop, int detailsScrollBottom) {
		return UiListViewport.clampScroll(value, detailsScrollContentHeight, detailsScrollBottom - detailsScrollTop, 0);
	}

	static boolean rectFullyInsideListViewport(int x, int y, int w, int h, int listLeft, int listTop, int listWidth, int listHeight) {
		return UiListViewport.fullyContainsRect(x, y, w, h, listLeft, listTop, listWidth, listHeight);
	}

	static boolean rowIntersectsMarquee(
		int rowY,
		int listRowHeight,
		int listLeft,
		int listWidth,
		int marqueeStartX,
		int marqueeStartY,
		int marqueeEndX,
		int marqueeEndY
	) {
		return WaypointMarqueeRenderer.rowIntersects(
			rowY,
			listRowHeight,
			listLeft,
			listWidth,
			marqueeStartX,
			marqueeStartY,
			marqueeEndX,
			marqueeEndY
		);
	}
}







