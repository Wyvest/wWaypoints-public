package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;

final class WaypointListBlockOpacityControls {
	private WaypointListBlockOpacityControls() {
	}

	static void render(WaypointListScreen screen, GuiGraphics guiGraphics) {
		if (guiGraphics == null || screen.throughWallsRow == null || !WidgetVisibility.get(screen.throughWallsRow) || screen.blockHeaderWidget == null || !WidgetVisibility.get(screen.blockHeaderWidget)) {
			screen.outlineOpacityHeaderW = 0;
			screen.outlineOpacityHeaderH = 0;
			screen.fillOpacityHeaderW = 0;
			screen.fillOpacityHeaderH = 0;
			WaypointListBlockOpacityController.hideInlineOpacityFields(screen);
			return;
		}
		boolean enabled = WaypointListBlockOpacityController.blockOpacityControlsEnabled(screen);
		int fillPct = WaypointListBlockOpacityController.getFillOpacityHeaderPercent(screen);
		int outlinePct = WaypointListBlockOpacityController.getOutlineOpacityHeaderPercent(screen);
		WaypointListColorPickerRenderer.OpacityRowsLayout layout = WaypointListColorPickerRenderer.renderBlockOpacityRows(
			guiGraphics,
			screen.waypointListFont(),
			screen.throughWallsRow,
			fillPct,
			outlinePct,
			enabled,
			screen.fillOpacityPercentField,
			screen.outlineOpacityPercentField
		);
		applyHorizontalOpacityRowLayout(screen, layout.fill(), false, fillPct, enabled);
		applyHorizontalOpacityRowLayout(screen, layout.outline(), true, outlinePct, enabled);
	}

	private static void applyHorizontalOpacityRowLayout(WaypointListScreen screen, WaypointListColorPickerRenderer.OpacityRowLayout layout, boolean outline, int pct, boolean enabled) {
		EditBox field = outline ? screen.outlineOpacityPercentField : screen.fillOpacityPercentField;
		if (outline) {
			screen.outlineOpacityHeaderX = layout.headerX();
			screen.outlineOpacityHeaderY = layout.headerY();
			screen.outlineOpacityHeaderW = layout.headerW();
			screen.outlineOpacityHeaderH = layout.headerH();
		} else {
			screen.fillOpacityHeaderX = layout.headerX();
			screen.fillOpacityHeaderY = layout.headerY();
			screen.fillOpacityHeaderW = layout.headerW();
			screen.fillOpacityHeaderH = layout.headerH();
		}
		if (outline) {
			screen.outlineOpacityValueX = layout.valueX();
			screen.outlineOpacityValueY = layout.valueY();
			screen.outlineOpacityValueW = layout.valueW();
			screen.outlineOpacityValueH = layout.valueH();
		} else {
			screen.fillOpacityValueX = layout.valueX();
			screen.fillOpacityValueY = layout.valueY();
			screen.fillOpacityValueW = layout.valueW();
			screen.fillOpacityValueH = layout.valueH();
		}
		if (field != null) {
			WaypointListBlockOpacityController.syncOpacityPercentField(screen, field, pct);
			field.setX(layout.valueX());
			field.setY(layout.valueY());
			field.setWidth(layout.valueW());
			CompatWidget.setHeight(field, layout.valueH());
			WidgetVisibility.set(field, true);
			field.active = enabled;
		}
	}
}







