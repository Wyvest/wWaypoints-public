package com.wwaypoints.client.screen;


import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointDetailsPropertiesLayout {
	private WaypointDetailsPropertiesLayout() {
	}

	static void layout(int x, int y, int width, AbstractWidget openClumpToggleButton) {
		if (openClumpToggleButton != null) {
			openClumpToggleButton.setX(x);
			openClumpToggleButton.setY(y);
			openClumpToggleButton.setWidth(Math.max(0, width));
		}
	}
}
