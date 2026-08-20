package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

final class WaypointListHsvPickerRenderer {
	private WaypointListHsvPickerRenderer() {
	}

	static void render(WaypointListScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (screen.multiSelectedIds.size() > 1 && !screen.isBulkEditActive()) {
			screen.outlineOpacityHeaderW = 0;
			screen.outlineOpacityHeaderH = 0;
			screen.fillOpacityHeaderW = 0;
			screen.fillOpacityHeaderH = 0;
			return;
		}
		if (screen.hsvSquareSize <= 0) {
			return;
		}
		guiGraphics.enableScissor(
			screen.sc(screen.detailsScrollLeft),
			screen.sc(screen.detailsScrollTop),
			screen.scCeil(screen.detailsScrollLeft + Math.max(0, screen.detailsScrollWidth)),
			screen.scCeil(screen.detailsScrollBottom)
		);
		WaypointListColorPickerController.renderColorSwatches(screen, guiGraphics);
		WaypointListBlockOpacityControls.render(screen, guiGraphics);
		guiGraphics.disableScissor();
		if (!screen.colorPickerExpanded && screen.colorHexField != null) {
			WaypointListColorPickerController.hideAndUnfocusColorHexField(screen);
		}
	}
}







