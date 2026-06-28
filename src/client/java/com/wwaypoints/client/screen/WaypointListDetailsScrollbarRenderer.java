package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

final class WaypointListDetailsScrollbarRenderer {
	private WaypointListDetailsScrollbarRenderer() {
	}

	static void render(
		GuiGraphics guiGraphics,
		DetailsScrollState detailsScrollState,
		int detailsScrollLeft,
		int detailsScrollWidth,
		int detailsScrollTop,
		int detailsScrollBottom,
		int detailsScrollContentHeight,
		double detailsScroll
	) {
		if (detailsScrollState.isEmpty() || detailsScrollWidth <= 0) {
			return;
		}
		int viewportH = detailsScrollBottom - detailsScrollTop;
		if (!WaypointListViewportModel.detailsCanScroll(detailsScrollContentHeight, detailsScrollTop, detailsScrollBottom)) {
			return;
		}
		int trackX = detailsScrollLeft + detailsScrollWidth + 2;
		int trackTop = detailsScrollTop;
		int trackBottom = detailsScrollBottom;
		int trackH = trackBottom - trackTop;
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(trackTop, trackH, viewportH, detailsScrollContentHeight, detailsScroll, 18);
		if (thumb == null) {
			return;
		}
		guiGraphics.fill(trackX, trackTop, trackX + 2, trackBottom, 0x3FFFFFFF);
		guiGraphics.fill(trackX, thumb.y(), trackX + 2, thumb.y() + thumb.height(), 0xB0FFFFFF);
	}
}







