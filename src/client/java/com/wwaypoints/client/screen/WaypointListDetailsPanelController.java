package com.wwaypoints.client.screen;

final class WaypointListDetailsPanelController {
	private WaypointListDetailsPanelController() {
	}

	static void layoutDetailsScrollWidgets(WaypointListScreen screen) {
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
		context.hsvSquareX = screen.hsvSquareX;
		context.hsvSquareY = screen.hsvSquareY;
		context.hsvSquareSize = screen.hsvSquareSize;
		context.colorSwatchSize = WaypointListColorPickerController.colorSwatchSize(screen);
		context.detailsScrollContentHeight = screen.detailsScrollContentHeight;
		context.detailsScroll = screen.detailsScroll;
		context.wideEditor = WaypointListDetailsStateController.wideCollectionEditorActive(screen);
		context.commonBulkEditor = screen.commonBulkFieldsEditorActive();
		context.folderEditor = WaypointListDetailsStateController.folderEditorActive(screen);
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
		context.lockedToggleRow = screen.lockedToggleRow;
		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);
		screen.hsvSquareX = result.hsvSquareX();
		screen.hsvSquareY = result.hsvSquareY();
		screen.detailsScrollContentHeight = result.detailsScrollContentHeight();
		screen.detailsScroll = result.detailsScroll();
	}
}







