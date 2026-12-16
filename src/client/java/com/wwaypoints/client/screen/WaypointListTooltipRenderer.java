package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

final class WaypointListTooltipRenderer {
	private WaypointListTooltipRenderer() {
	}

	static void renderCustomizeTooltips(
		WaypointListScreen screen,
		GuiGraphics guiGraphics,
		int mouseX,
		int mouseY,
		int tooltipMouseX,
		int tooltipMouseY
	) {
		if (screen == null || guiGraphics == null) {
			return;
		}
		if (screen.sharedFolderEditor != null && screen.sharedFolderEditor.renderProfileTooltip(
			guiGraphics, mouseX, mouseY, tooltipMouseX, tooltipMouseY)) return;
		if (WaypointSharingAttributionPresenter.renderTooltip(screen, guiGraphics,
			mouseX, mouseY, tooltipMouseX, tooltipMouseY)) return;
		boolean draggingBackDropTarget = screen.draggingActive && screen.isBackDropTarget(mouseX, mouseY);
		boolean folderToggleOpenNow = screen.folderToggleButton != null && WidgetVisibility.get(screen.folderToggleButton) && screen.isFolderToggleOpen();
		boolean folderToggleHasTargets = screen.folderToggleButton != null && WidgetVisibility.get(screen.folderToggleButton) && screen.hasFolderToggleTargets();
		boolean lockedEditActive = screen.selected != null && screen.isCurrentEditLocked() && (screen.multiSelectedIds.size() <= 1 || screen.isBulkEditActive());
		Component lockedTooltip = lockedEditActive ? screen.lockedEditTooltip() : Component.empty();
		boolean lockedColorControlHovered = lockedEditActive
			&& (WaypointListColorPickerController.isMouseOverHsvSquare(screen, mouseX, mouseY) || WaypointListColorPickerController.isMouseOverHsvHue(screen, mouseX, mouseY)
				|| WaypointListBlockOpacityController.isMouseOverOutlineOpacityHeader(screen, mouseX, mouseY)
				|| WaypointListBlockOpacityController.isMouseOverFillOpacityHeader(screen, mouseX, mouseY));
		renderCustomizeTooltips(
			guiGraphics,
			mouseX,
			mouseY,
			tooltipMouseX,
			tooltipMouseY,
			screen.backButton,
			draggingBackDropTarget,
			screen.folderToggleButton,
			folderToggleOpenNow,
			folderToggleHasTargets,
			screen.addWaypointButton,
			lockedEditActive,
			lockedTooltip,
			lockedColorControlHovered,
			screen.detailsScrollState.widgets(),
			screen.createButton,
			screen.deleteButton,
			screen.iconButton,
			screen.folderKeybindRow,
			screen.showDistanceRow,
			screen.throughWallsRow,
			screen.labelTypeDropdown
		);
	}

	static void renderCustomizeTooltips(
		GuiGraphics guiGraphics,
		int mouseX,
		int mouseY,
		int tooltipMouseX,
		int tooltipMouseY,
		AbstractWidget backButton,
		boolean draggingBackDropTarget,
		AbstractWidget folderToggleButton,
		boolean folderToggleOpen,
		boolean folderToggleHasTargets,
		AbstractWidget addWaypointButton,
		boolean lockedEditActive,
		Component lockedEditTooltip,
		boolean lockedColorControlHovered,
		Iterable<AbstractWidget> detailsWidgets,
		AbstractWidget createButton,
		AbstractWidget deleteButton,
		AbstractWidget iconButton,
		AbstractWidget folderKeybindRow,
		AbstractWidget showDistanceRow,
		AbstractWidget throughWallsRow,
		AbstractWidget labelTypeDropdown
	) {
		if (guiGraphics == null) {
			return;
		}
		if (backButton != null && WidgetVisibility.get(backButton) && backButton.isMouseOver(mouseX, mouseY)) {
			String label = draggingBackDropTarget ? "Move back" : "Back";
			com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, Component.literal(label), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (folderToggleButton != null && WidgetVisibility.get(folderToggleButton) && folderToggleButton.isMouseOver(mouseX, mouseY)) {
			String label = folderToggleButton.active ? (folderToggleOpen ? "Collapse all" : "Expand all") : (folderToggleHasTargets ? "Search is active" : "No folders or groups");
			com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, Component.literal(label), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (addWaypointButton != null && WidgetVisibility.get(addWaypointButton) && addWaypointButton.isMouseOver(mouseX, mouseY)) {
			com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, Component.literal("Create…"), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (lockedEditActive) {
			for (AbstractWidget widget : detailsWidgets) {
				if (widget == null || !WidgetVisibility.get(widget) || widget.active) {
					continue;
				}
				if (widget == createButton || widget == deleteButton) {
					continue;
				}
				if (widget.isMouseOver(mouseX, mouseY)) {
					com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, lockedEditTooltip, tooltipMouseX, tooltipMouseY);
					return;
				}
			}
			if (lockedColorControlHovered) {
				com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, lockedEditTooltip, tooltipMouseX, tooltipMouseY);
				return;
			}
		}
		if (iconButton != null && WidgetVisibility.get(iconButton) && iconButton.isHovered()) {
			com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, Component.literal("Choose which block icon to render."), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (folderKeybindRow != null && WidgetVisibility.get(folderKeybindRow) && folderKeybindRow.isHovered()) {
			com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, Component.literal("Press to bind a keyboard shortcut for this folder in this world. Esc, Backspace, or Delete clears it."), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (showDistanceRow != null && WidgetVisibility.get(showDistanceRow) && showDistanceRow.isHovered()) {
			com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, Component.literal("Show Distance: shows compact distance below labels (e.g. \"1.0K\")."), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (labelTypeDropdown != null && WidgetVisibility.get(labelTypeDropdown) && labelTypeDropdown.isHovered()) {
			com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, Component.literal("Label Type: Initial, Text, or Icon."), tooltipMouseX, tooltipMouseY);
			return;
		}
		for (AbstractWidget widget : detailsWidgets) {
			if (widget == null || !WidgetVisibility.get(widget)) {
				continue;
			}
			if (!widget.isMouseOver(mouseX, mouseY)) {
				continue;
			}
			if (UiSliderTooltip.isSliderWidget(widget)) {
				UiSliderTooltip.setHintTooltipForNextFrame(guiGraphics, tooltipMouseX, tooltipMouseY);
				return;
			}
		}
	}
}







