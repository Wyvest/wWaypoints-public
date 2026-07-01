package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;

final class BlockPropertiesUi {
	static final int MODAL_BG = 0xEE11161C;
	static final int MODAL_HEADER_BG = 0xD0202020;

	private BlockPropertiesUi() {
	}

	static void renderDisabledOverlay(
		ScaledModalScreen screen,
		GuiGraphics graphics,
		boolean blockEnabled,
		AbstractWidget firstDisabledWidget,
		AbstractWidget lastDisabledWidget
	) {
		if (screen == null || graphics == null || blockEnabled) {
			return;
		}
		int x = screen.panelX + screen.padding;
		int y = firstDisabledWidget != null ? firstDisabledWidget.getY() - 3 : screen.panelY + 64;
		int h = lastDisabledWidget != null ? lastDisabledWidget.getY() + lastDisabledWidget.getHeight() + 3 - y : 96;
		graphics.fill(x - 2, y, x + screen.panelWidth - screen.padding * 2 + 2, y + h, 0x30000000);
	}

	static void setActive(
		AbstractWidget blockDisplay,
		boolean blockDisplayActive,
		boolean dependentActive,
		AbstractWidget... dependentWidgets
	) {
		if (blockDisplay != null) {
			blockDisplay.active = blockDisplayActive;
		}
		if (dependentWidgets == null) {
			return;
		}
		for (AbstractWidget widget : dependentWidgets) {
			if (widget != null) {
				widget.active = dependentActive;
			}
		}
	}
}
