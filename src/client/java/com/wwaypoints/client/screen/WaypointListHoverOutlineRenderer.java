package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;

final class WaypointListHoverOutlineRenderer {
	private WaypointListHoverOutlineRenderer() {
	}

	static void render(
		GuiGraphics guiGraphics,
		Iterable<? extends GuiEventListener> children,
		int mouseX,
		int mouseY,
		float screenScale,
		boolean draggingActive,
		boolean backDropTarget,
		boolean dimensionDropTarget,
		AbstractWidget backButton,
		AbstractWidget dimensionButton,
		AbstractWidget labelTypeDropdown,
		AbstractWidget outlineThicknessSlider,
		AbstractWidget iconScaleSlider,
		AbstractWidget groupCollapseDistanceSlider
	) {
		if (guiGraphics == null) {
			return;
		}
		int thickness = screenScale < 1.0f ? Math.max(1, (int)Math.ceil(1.0f / screenScale)) : 1;
		if (draggingActive && backDropTarget && backButton != null) {
			UiRenderUtil.renderThickOutline(guiGraphics, backButton.getX() - 1, backButton.getY() - 1, backButton.getWidth() + 2, backButton.getHeight() + 2, UiTheme.ACCENT, thickness);
		}
		if (draggingActive) {
			if (dimensionDropTarget && dimensionButton != null) {
				UiRenderUtil.renderThickOutline(guiGraphics, dimensionButton.getX() - 1, dimensionButton.getY() - 1, dimensionButton.getWidth() + 2, dimensionButton.getHeight() + 2, UiTheme.ACCENT, thickness);
			}
			return;
		}
		if (children == null) {
			return;
		}
		for (GuiEventListener child : children) {
			if (!(child instanceof AbstractWidget widget)) {
				continue;
			}
			if (!WidgetVisibility.get(widget) || !widget.active) {
				continue;
			}
			if (!widget.isMouseOver(mouseX, mouseY)) {
				continue;
			}
			if (isSelfRenderingRowWidget(widget, labelTypeDropdown, outlineThicknessSlider, iconScaleSlider, groupCollapseDistanceSlider)) {
				continue;
			}
			UiRenderUtil.renderThickOutline(guiGraphics, widget.getX() - 1, widget.getY() - 1, widget.getWidth() + 2, widget.getHeight() + 2, UiTheme.ACCENT_DIM, thickness);
		}
	}

	private static boolean isSelfRenderingRowWidget(
		AbstractWidget widget,
		AbstractWidget labelTypeDropdown,
		AbstractWidget outlineThicknessSlider,
		AbstractWidget iconScaleSlider,
		AbstractWidget groupCollapseDistanceSlider
	) {
		return widget instanceof ToggleRowWidget
			|| widget instanceof SectionHeaderWidget
			|| widget instanceof SpacerWidget
			|| widget instanceof IconPickerRowWidget
			|| widget == labelTypeDropdown
			|| widget == outlineThicknessSlider
			|| widget == iconScaleSlider
			|| widget == groupCollapseDistanceSlider;
	}
}







