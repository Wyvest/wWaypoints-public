package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

final class WaypointListScrollbarRenderer {
	private WaypointListScrollbarRenderer() {
	}

	static void render(
		GuiGraphics guiGraphics,
		double layoutContentHeight,
		int listScrollPadding,
		int listHeight,
		int listLeft,
		int listWidth,
		int listTop,
		double listScroll
	) {
		int contentHeight = (int)Math.round(layoutContentHeight);
		int scrollHeight = contentHeight + listScrollPadding;
		if (scrollHeight <= listHeight) {
			return;
		}
		int trackX = listLeft + listWidth - 4;
		int trackTop = listTop + 2;
		int trackBottom = listTop + listHeight - 2;
		int trackHeight = trackBottom - trackTop;
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(trackTop, trackHeight, listHeight, scrollHeight, listScroll, 22);
		if (thumb == null) {
			return;
		}
		guiGraphics.fill(trackX, trackTop, trackX + 2, trackBottom, 0x3FFFFFFF);
		guiGraphics.fill(trackX, thumb.y(), trackX + 2, thumb.y() + thumb.height(), 0xB0FFFFFF);
	}
}







