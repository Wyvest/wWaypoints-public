package com.wwaypoints.client.compat;

import net.minecraft.client.gui.components.AbstractWidget;

public final class WidgetVisibility {
	private WidgetVisibility() { }

	public static boolean get(AbstractWidget widget) {
		//? if >=26.4
		//return widget.isVisible();
		//? if <26.4
		return widget.visible;
	}

	public static void set(AbstractWidget widget, boolean visible) {
		//? if >=26.4
		//widget.setVisible(visible);
		//? if <26.4
		widget.visible = visible;
	}
}
