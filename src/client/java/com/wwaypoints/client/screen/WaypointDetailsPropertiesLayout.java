package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointDetailsPropertiesLayout {
	private WaypointDetailsPropertiesLayout() {
	}

	static int layout(
		int x,
		int y,
		int width,
		int gap,
		AbstractWidget propertiesHeaderWidget,
		AbstractWidget openClumpToggleButton,
		AbstractWidget deleteOnArrivalToggleButton
	) {
		int w = Math.max(0, width);
		int currentY = y;
		int rowGap = Math.max(0, gap);
		boolean any = (propertiesHeaderWidget != null && WidgetVisibility.get(propertiesHeaderWidget))
			|| (openClumpToggleButton != null && WidgetVisibility.get(openClumpToggleButton))
			|| (deleteOnArrivalToggleButton != null && WidgetVisibility.get(deleteOnArrivalToggleButton));
		if (!any || w <= 0) {
			positionAtTop(propertiesHeaderWidget, x, y, w);
			positionAtTop(openClumpToggleButton, x, y, w);
			positionAtTop(deleteOnArrivalToggleButton, x, y, w);
			return y;
		}
		if (propertiesHeaderWidget != null) {
			propertiesHeaderWidget.setX(x);
			propertiesHeaderWidget.setY(currentY);
			propertiesHeaderWidget.setWidth(w);
			currentY += propertiesHeaderWidget.getHeight() + Math.max(4, rowGap);
		}
		if (openClumpToggleButton != null && WidgetVisibility.get(openClumpToggleButton)) {
			openClumpToggleButton.setX(x);
			openClumpToggleButton.setY(currentY);
			openClumpToggleButton.setWidth(w);
			currentY += openClumpToggleButton.getHeight() + rowGap;
		}
		if (deleteOnArrivalToggleButton != null && WidgetVisibility.get(deleteOnArrivalToggleButton)) {
			deleteOnArrivalToggleButton.setX(x);
			deleteOnArrivalToggleButton.setY(currentY);
			deleteOnArrivalToggleButton.setWidth(w);
			currentY += deleteOnArrivalToggleButton.getHeight() + rowGap;
		}
		return Math.max(y, currentY - rowGap);
	}

	private static void positionAtTop(AbstractWidget widget, int x, int y, int width) {
		if (widget != null) {
			widget.setX(x);
			widget.setY(y);
			widget.setWidth(width);
		}
	}
}







