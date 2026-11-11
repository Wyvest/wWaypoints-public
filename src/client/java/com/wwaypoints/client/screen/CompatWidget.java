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
		/*if (widget instanceof AbstractWidgetAccessor accessor) {
			accessor.wwaypoints$setHeight(height);
			return;
		}
		setHeightWithoutMixins(widget, height);
		*///?}
	}

	//? if <1.20.2 {
	/*// AbstractWidget.height is protected before 1.20.2, so in game the accessor
	// mixin above is what sets it. Mixins are not applied in a plain unit-test JVM,
	// where the widget does not implement the accessor at all, and the unconditional
	// cast this replaces threw there: every test that builds a settings row died on
	// it, because setHeight is reached from a dozen places in the settings UI.
	//
	// Reach the field directly in that case. Which path runs in game is unchanged.
	private static void setHeightWithoutMixins(AbstractWidget widget, int height) {
		try {
			java.lang.reflect.Field field = AbstractWidget.class.getDeclaredField("height");
			field.setAccessible(true);
			field.setInt(widget, height);
		} catch (ReflectiveOperationException | RuntimeException unavailable) {
			throw new IllegalStateException("Cannot set a widget's height on this version", unavailable);
		}
	}
	*///?}
}
