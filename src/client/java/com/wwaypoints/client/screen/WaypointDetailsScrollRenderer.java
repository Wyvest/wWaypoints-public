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
		float screenScale,
		Runnable beforeWidgets
	) {
		if (detailsScrollState.isEmpty() || detailsScrollWidth <= 0 || detailsScrollBottom <= detailsScrollTop) {
			return;
		}
		int clipLeft = detailsScrollLeft;
		int clipTop = detailsScrollTop;
		int clipRight = detailsScrollLeft + Math.max(0, detailsScrollWidth);
		int clipBottom = detailsScrollBottom;
		guiGraphics.enableScissor(scFloor(clipLeft, screenScale), scFloor(clipTop, screenScale), scCeil(clipRight, screenScale), scCeil(clipBottom, screenScale));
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

	private static int scFloor(int value, float screenScale) {
		return (int)Math.floor(value * (double)screenScale);
	}

	private static int scCeil(int value, float screenScale) {
		return (int)Math.ceil(value * (double)screenScale);
	}
}







