package com.wwaypoints.client.screen;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

final class WaypointListScrollbarInput {
	private enum Target {
		LIST,
		DETAILS
	}

	private static final class DragState {
		Target target;
		double grabOffset;
	}

	private static final Map<WaypointListScreen, DragState> DRAGS = new WeakHashMap<>();

	private WaypointListScrollbarInput() {
	}

	static boolean mouseClicked(WaypointListScreen screen, MouseButtonEvent event) {
		if (screen == null || event == null || event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return false;
		}
		if (startListDrag(screen, event.x(), event.y())) {
			return true;
		}
		return startDetailsDrag(screen, event.x(), event.y());
	}

	static boolean mouseDragged(WaypointListScreen screen, MouseButtonEvent event) {
		DragState drag = DRAGS.get(screen);
		if (screen == null || event == null || drag == null || event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return false;
		}
		if (drag.target == Target.LIST) {
			scrollListToMouse(screen, event.y(), drag.grabOffset);
			return true;
		}
		scrollDetailsToMouse(screen, event.y(), drag.grabOffset);
		return true;
	}

	static boolean mouseReleased(WaypointListScreen screen, MouseButtonEvent event) {
		if (screen == null || event == null || event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT || !DRAGS.containsKey(screen)) {
			return false;
		}
		DRAGS.remove(screen);
		return true;
	}

	private static boolean startListDrag(WaypointListScreen screen, double mouseX, double mouseY) {
		screen.ensureLayoutCache();
		int contentHeight = (int)Math.round(screen.layoutContentHeight);
		int scrollHeight = contentHeight + screen.listScrollPadding;
		if (scrollHeight <= screen.listHeight) {
			return false;
		}
		int trackX = screen.listLeft + screen.listWidth - 4;
		int trackTop = screen.listTop + 2;
		int trackH = Math.max(0, screen.listHeight - 4);
		if (!UiListViewport.scrollbarTrackContains(mouseX, mouseY, trackX, trackTop, trackH, 5)) {
			return false;
		}
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(trackTop, trackH, screen.listHeight, scrollHeight, screen.listScroll, 22);
		if (thumb == null) {
			return false;
		}
		DragState drag = new DragState();
		drag.target = Target.LIST;
		if (mouseY >= thumb.y() && mouseY <= thumb.y() + thumb.height()) {
			drag.grabOffset = mouseY - thumb.y();
		} else {
			drag.grabOffset = thumb.height() / 2.0;
			scrollListToMouse(screen, mouseY, drag.grabOffset);
		}
		DRAGS.put(screen, drag);
		return true;
	}

	private static boolean startDetailsDrag(WaypointListScreen screen, double mouseX, double mouseY) {
		if (screen.detailsScrollState.isEmpty() || screen.detailsScrollWidth <= 0) {
			return false;
		}
		int viewportTop = WaypointListDetailsScrollCoordinator.viewportTop(screen);
		int viewportH = screen.detailsScrollBottom - viewportTop;
		if (!WaypointListViewportModel.detailsCanScroll(screen.detailsScrollContentHeight, viewportTop, screen.detailsScrollBottom)) {
			return false;
		}
		int trackX = screen.detailsScrollLeft + screen.detailsScrollWidth + 2;
		int trackTop = viewportTop;
		int trackH = viewportH;
		if (!UiListViewport.scrollbarTrackContains(mouseX, mouseY, trackX, trackTop, trackH, 5)) {
			return false;
		}
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(trackTop, trackH, viewportH, screen.detailsScrollContentHeight, screen.detailsScroll, 18);
		if (thumb == null) {
			return false;
		}
		DragState drag = new DragState();
		drag.target = Target.DETAILS;
		if (mouseY >= thumb.y() && mouseY <= thumb.y() + thumb.height()) {
			drag.grabOffset = mouseY - thumb.y();
		} else {
			drag.grabOffset = thumb.height() / 2.0;
			scrollDetailsToMouse(screen, mouseY, drag.grabOffset);
		}
		DRAGS.put(screen, drag);
		return true;
	}

	private static void scrollListToMouse(WaypointListScreen screen, double mouseY, double grabOffset) {
		int contentHeight = (int)Math.round(screen.layoutContentHeight);
		int scrollHeight = contentHeight + screen.listScrollPadding;
		int trackTop = screen.listTop + 2;
		int trackH = Math.max(0, screen.listHeight - 4);
		double scroll = UiListViewport.scrollForScrollbarClick(mouseY, grabOffset, trackTop, trackH, screen.listHeight, scrollHeight, 22);
		screen.listScroll = screen.clampListScroll(scroll, contentHeight);
		if (screen.marqueeActive) {
			WaypointListMarqueeController.update(screen, screen.lastScaledMouseX, screen.lastScaledMouseY);
		}
	}

	private static void scrollDetailsToMouse(WaypointListScreen screen, double mouseY, double grabOffset) {
		int viewportTop = WaypointListDetailsScrollCoordinator.viewportTop(screen);
		int viewportH = screen.detailsScrollBottom - viewportTop;
		double scroll = UiListViewport.scrollForScrollbarClick(
			mouseY,
			grabOffset,
			viewportTop,
			viewportH,
			viewportH,
			screen.detailsScrollContentHeight,
			18
		);
		screen.detailsScroll = WaypointListDetailsStateController.clampDetailsScroll(screen, scroll);
		WaypointListDetailsStateController.updateDetailsScrollPositions(screen);
	}
}
