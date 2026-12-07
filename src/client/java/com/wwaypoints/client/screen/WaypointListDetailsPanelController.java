package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;

final class WaypointListDetailsPanelController {
	private WaypointListDetailsPanelController() {
	}

	static void layoutDetailsScrollWidgets(WaypointListScreen screen) {
		if (screen.sharedFolderEditor != null && screen.sharedFolderEditor.active()) {
			screen.sharedFolderEditor.layout();
			alignPrimaryToggleEdges(screen);
			return;
		}
		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = screen.detailsScrollState;
		context.detailsScrollLeft = screen.detailsScrollLeft;
		context.detailsScrollWidth = screen.detailsScrollWidth;
		context.detailsScrollTop = screen.detailsScrollTop;
		context.detailsScrollBottom = screen.detailsScrollBottom;
		context.settingsRowGap = screen.settingsRowGap;
		context.detailsLeft = screen.detailsLeft;
		context.detailsTop = screen.detailsTop;
		context.propertiesPanelTop = screen.propertiesPanelTop;
		context.advancedPanelTop = WaypointListDetailsStateController.advancedPanelTop(screen);
		context.footerActionLeft = screen.deleteButton != null ? screen.deleteButton.getX() : screen.detailsScrollLeft + screen.detailsScrollWidth;
		context.footerActionTop = screen.deleteButton != null ? screen.deleteButton.getY() : (screen.footerActionY > 0 ? screen.footerActionY : screen.detailsScrollBottom);
		context.hsvSquareX = screen.hsvSquareX;
		context.hsvSquareY = screen.hsvSquareY;
		context.hsvSquareSize = screen.hsvSquareSize;
		context.colorSwatchSize = WaypointListColorPickerController.colorSwatchSize(screen);
		context.detailsScrollContentHeight = screen.detailsScrollContentHeight;
		context.detailsScroll = screen.detailsScroll;
		context.wideEditor = WaypointListDetailsStateController.wideCollectionEditorActive(screen);
		context.commonBulkEditor = screen.commonBulkFieldsEditorActive();
		context.folderEditor = WaypointListDetailsStateController.folderEditorActive(screen);
		context.largeLayout = WaypointListColorPickerController.largeUiScale(screen);
		context.mapEditorOnly = screen.mapEditorOnly;
		EditCollection bulkCollection = screen.currentBulkEditCollection();
		boolean bulkEditing = bulkCollection != null;
		context.lockedAdvancedActive = screen.selected != null || bulkEditing;
		context.clumpAdvancedActive = bulkEditing
			? screen.bulkSelectionAllType(Waypoint.Type.CLUMP)
			: screen.selected != null && screen.selected.getType() == Waypoint.Type.CLUMP;
		context.groupAdvancedActive = bulkEditing
			? bulkCollection == EditCollection.GROUPS
			: screen.selected != null && screen.selected.getType() == Waypoint.Type.GROUP;
		context.advancedSelectionLocked = bulkEditing
			? screen.currentBulkEditSelection().stream().anyMatch(screen::isWaypointLockedIncludingContainers)
			: screen.selected != null && screen.isSelectedLockedIncludingContainers();
		context.nameField = screen.nameField;
		context.colorEyedropperButton = screen.colorEyedropperButton;
		context.managePresetsButton = screen.managePresetsButton;
		context.labelPresetDropdown = screen.labelPresetDropdown;
		context.labelToggleRow = screen.labelToggleRow;
		context.labelHeaderWidget = screen.labelHeaderWidget;
		context.blockToggleRow = screen.blockToggleRow;
		context.blockHeaderWidget = screen.blockHeaderWidget;
		context.settingsGroupSpacer = screen.settingsGroupSpacer;
		context.groupCollapseDistanceSlider = screen.groupCollapseDistanceSlider;
		context.openClumpToggleButton = screen.openClumpToggleButton;
		context.deleteOnArrivalToggleButton = screen.deleteOnArrivalToggleButton;
		context.propertiesHeaderWidget = screen.propertiesHeaderWidget;
		context.throughWallsRow = screen.throughWallsRow;
		context.colorCaptionWidget = screen.colorCaptionWidget;
		context.presetCaptionWidget = screen.presetCaptionWidget;
		context.iconTypeCaptionWidget = screen.iconTypeCaptionWidget;
		context.blockIconCaptionWidget = screen.blockIconCaptionWidget;
		context.labelIconValueButton = screen.labelIconValueButton;
		context.labelCustomizeButton = screen.labelCustomizeButton;
		context.blockIconDropdown = screen.blockIconDropdown;
		context.customIconDropdown = screen.customIconDropdown;
		context.initialIconPreviewAnchor = screen.initialIconPreviewAnchor;
		context.labelIconTypeDropdown = screen.labelIconTypeDropdown;
		context.folderKeybindRow = screen.folderKeybindRow;
		context.lockedToggleRow = screen.lockedToggleRow;
		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);
		screen.hsvSquareX = result.hsvSquareX();
		screen.hsvSquareY = result.hsvSquareY();
		screen.detailsScrollContentHeight = result.detailsScrollContentHeight();
		screen.detailsScroll = result.detailsScroll();
		screen.compactAdvancedBounds = result.compactAdvancedBounds();
		alignPrimaryToggleEdges(screen);
	}

	static int toggleRightEdge(int panelEdge, boolean compactAdvanced, int rowX, int rowWidth) {
		return compactAdvanced && rowX + rowWidth < panelEdge ? rowX + rowWidth - 4 : panelEdge;
	}

	private static void alignPrimaryToggleEdges(WaypointListScreen screen) {
		int switchRightEdge = screen.detailsLeft + screen.detailsWidth - 14;
		if (screen.labelToggleRow != null && screen.labelHeaderWidget != null) {
			screen.labelToggleRow.setSwitchRightEdge(screen.labelHeaderWidget.getX() + screen.labelHeaderWidget.getWidth() - 14);
		}
		for (net.minecraft.client.gui.components.AbstractWidget widget : new net.minecraft.client.gui.components.AbstractWidget[] {
			screen.waypointVisibleToggle,
			screen.blockToggleRow,
			screen.throughWallsRow,
			screen.lockedToggleRow,
			screen.openClumpToggleButton
		}) {
			if (!(widget instanceof ToggleRowWidget toggle)) continue;
			boolean compactAdvanced = !screen.compactAdvancedBounds.isEmpty()
				&& (toggle == screen.lockedToggleRow || toggle == screen.openClumpToggleButton);
			toggle.setSwitchRightEdge(toggleRightEdge(switchRightEdge, compactAdvanced, toggle.getX(), toggle.getWidth()));
		}
	}
}







