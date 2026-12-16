package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointDetailsScrollRenderer {
	private WaypointDetailsScrollRenderer() {
	}

	static void render(
		WaypointListScreen screen,
		GuiGraphics guiGraphics,
		DetailsScrollState detailsScrollState,
		int detailsScrollLeft,
		int detailsScrollWidth,
		int detailsScrollTop,
		int detailsScrollBottom,
		int mouseX,
		int mouseY,
		float delta,
		Runnable beforeWidgets
	) {
		if (detailsScrollState.isEmpty() || detailsScrollWidth <= 0 || detailsScrollBottom <= detailsScrollTop) {
			return;
		}
		int clipLeft = detailsScrollLeft;
		int clipTop = WaypointListDetailsScrollCoordinator.viewportTop(screen);
		int clipRight = detailsScrollLeft + Math.max(0, detailsScrollWidth);
		int clipBottom = detailsScrollBottom;
		guiGraphics.enableScissor(screen.sc(clipLeft), screen.sc(clipTop), screen.scCeil(clipRight), screen.scCeil(clipBottom));
		if (beforeWidgets != null) {
			beforeWidgets.run();
		}
		for (AbstractWidget widget : detailsScrollState.widgets()) {
			if (widget != null && WidgetVisibility.get(widget)) {
				com.wwaypoints.client.compat.GuiCompat.render(widget, guiGraphics, mouseX, mouseY, delta);
			}
		}
		guiGraphics.disableScissor();
	}

}







