package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import java.lang.Iterable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointListDetailsRowDividers {
	private WaypointListDetailsRowDividers() {
	}

	static void render(
		GuiGraphics guiGraphics,
		int detailsScrollWidth,
		Iterable<AbstractWidget> widgets,
		AbstractWidget lockedToggleRow,
		AbstractWidget folderKeybindRow,
		AbstractWidget openClumpToggleButton,
		AbstractWidget groupCollapseDistanceSlider
	) {
		if (guiGraphics == null || detailsScrollWidth <= 0 || widgets == null) {
			return;
		}
		// Draw subtle 1px dividers between visible rows. Row widgets do their own backgrounds.
		for (AbstractWidget widget : widgets) {
			if (widget == null || !WidgetVisibility.get(widget)) {
				continue;
			}
			if (widget instanceof SpacerWidget || widget instanceof SectionHeaderWidget || widget instanceof CaptionWidget
				|| widget == lockedToggleRow || widget == folderKeybindRow || widget == openClumpToggleButton || widget == groupCollapseDistanceSlider) {
				continue;
			}
			int x = widget.getX();
			int y = widget.getY();
			int w = widget.getWidth();
			int h = widget.getHeight();
			if (w <= 0 || h <= 0) {
				continue;
			}
			UiStyle.drawRowDivider(guiGraphics, x + 1, y + h - 1, w - 2);
		}
	}
}







