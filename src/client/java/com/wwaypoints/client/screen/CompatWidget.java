package com.wwaypoints.client.screen;

import com.wwaypoints.client.mixin.AbstractWidgetAccessor;
import net.minecraft.client.gui.components.AbstractWidget;

/** Widget mutations whose public setters were added during Minecraft 1.20.x. */
final class CompatWidget {
	private CompatWidget() {
	}

	static void setHeight(AbstractWidget widget, int height) {
		if (widget == null) return;
		//? if >=1.20.2 {
		widget.setHeight(height);
		//?} else {
		/*((AbstractWidgetAccessor) widget).wwaypoints$setHeight(height);
		*///?}
	}
}
