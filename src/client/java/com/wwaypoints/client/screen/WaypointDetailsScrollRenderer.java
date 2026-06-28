package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointDetailsScrollRenderer {
	private WaypointDetailsScrollRenderer() {
	}

	static void render(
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
		int clipTop = detailsScrollTop;
		int clipRight = detailsScrollLeft + Math.max(0, detailsScrollWidth);
		int clipBottom = detailsScrollBottom;
		guiGraphics.enableScissor(scFloor(clipLeft), scFloor(clipTop), scCeil(clipRight), scCeil(clipBottom));
		if (beforeWidgets != null) {
			beforeWidgets.run();
		}
		for (AbstractWidget widget : detailsScrollState.widgets()) {
			if (widget != null && widget.visible) {
				widget.render(guiGraphics, mouseX, mouseY, delta);
			}
		}
		guiGraphics.disableScissor();
	}

	private static int scFloor(int value) {
		// GuiGraphics.enableScissor applies the current pose transform, so use unscaled coords here.
		return value;
	}

	private static int scCeil(int value) {
		// GuiGraphics.enableScissor applies the current pose transform, so use unscaled coords here.
		return value;
	}
}







