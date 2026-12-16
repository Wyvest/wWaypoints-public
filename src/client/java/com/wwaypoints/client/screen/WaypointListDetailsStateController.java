package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.Waypoint;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointListDetailsStateController {
	private WaypointListDetailsStateController() {
	}

	static void applyCustomizeLayoutForSelectedType(WaypointListScreen screen, Waypoint.Type selectedType) {
		screen.hsvSquareX = screen.baseHsvSquareX;
		screen.hsvHueX = screen.baseHsvHueX;
		screen.customizeSettingsX = screen.baseCustomizeSettingsX;
		screen.customizeSettingsW = screen.baseCustomizeSettingsW;
		screen.detailsScrollLeft = screen.baseDetailsScrollLeft;
		screen.detailsScrollWidth = screen.baseDetailsScrollWidth;
	}

	static boolean folderEditorActive(WaypointListScreen screen) {
		EditCollection bulkCollection = screen.currentBulkEditCollection();
		if (bulkCollection != null) {
			return bulkCollection == EditCollection.FOLDERS;
		}
		return screen.selected != null && screen.selected.getType() == Waypoint.Type.FOLDER;
	}

	static boolean wideCollectionEditorActive(WaypointListScreen screen) {
		return WaypointListEditState.groupEditorActive(screen)
			|| folderEditorActive(screen)
			|| WaypointListEditState.mixedSelectionWideLabelEditorActive(screen)
			|| screen.commonBulkFieldsEditorActive();
	}

	static int folderNamePanelBottom(WaypointListScreen screen) {
		if (screen.nameField == null || !WidgetVisibility.get(screen.nameField)) {
			return screen.detailsTop;
		}
		int bottom = screen.nameField.getY() + screen.nameField.getHeight() + 12;
		if ((folderEditorActive(screen) || screen.commonBulkFieldsEditorActive()) && screen.colorEyedropperButton != null && WidgetVisibility.get(screen.colorEyedropperButton)) {
			bottom = Math.max(bottom, screen.hsvSquareY + WaypointListColorPickerController.colorSwatchSize(screen) + 20);
		}
		return bottom;
	}

	static int advancedPanelTop(WaypointListScreen screen) {
		if (folderEditorActive(screen) || screen.commonBulkFieldsEditorActive()) {
			return folderNamePanelBottom(screen) + 10;
		}
		return screen.propertiesPanelTop;
	}

	static void syncBulkNameField(WaypointListScreen screen) {
		if (screen.nameField == null || screen.suppressFieldUpdates) {
			return;
		}
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (bulkSelection.isEmpty() || screen.currentBulkEditCollection() == null) {
			return;
		}
		String value = WaypointBulkNameModel.resolve(bulkSelection).value();
		if (!Objects.equals(screen.nameField.getValue(), value)) {
			screen.suppressFieldUpdates = true;
			screen.nameField.setMaxLength(WaypointListRules.nameFieldMaxLength(value));
			screen.nameField.setValue(value);
			screen.suppressFieldUpdates = false;
		}
		screen.nameField.setSuggestion("");
	}

	static boolean bulkNameFieldHasMixedNames(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (bulkSelection.isEmpty() || screen.currentBulkEditCollection() == null) {
			return false;
		}
		return WaypointBulkNameModel.resolve(bulkSelection).mixed();
	}

	static WaypointDetailsVisibilityApplier.Controls detailsVisibilityControls(WaypointListScreen screen) {
		return new WaypointDetailsVisibilityApplier.Controls(
			screen.createButton,
			screen.deleteButton,
			screen.blockHeaderWidget,
			screen.blockToggleRow,
			screen.settingsGroupSpacer,
			screen.propertiesHeaderWidget,
			screen.labelHeaderWidget,
			screen.labelToggleRow,
			screen.labelPresetDropdown,
			screen.presetCaptionWidget,
			screen.managePresetsButton,
			screen.labelIconTypeDropdown,
			screen.iconTypeCaptionWidget,
			screen.colorEyedropperButton,
			screen.colorCaptionWidget,
			screen.blockIconDropdown,
			screen.customIconDropdown,
			screen.initialIconPreviewAnchor,
			screen.blockIconCaptionWidget,
			screen.labelIconValueButton,
			screen.labelCustomizeButton,
			screen.labelTypeDropdown,
			screen.openClumpToggleButton,
			screen.deleteOnArrivalToggleButton,
			screen.groupCollapseDistanceSlider,
			screen.folderKeybindRow,
			screen.lockedToggleRow,
			screen.iconButton,
			screen.throughWallsRow,
			screen.outlineThicknessSlider,
			screen.iconScaleSlider,
			screen.showDistanceRow,
			screen.labelFadeRangeSlider,
			screen.detailsScrollState
		);
	}

	static void closeColorPickerForLockedSelection(WaypointListScreen screen) {
		screen.colorPickerExpanded = false;
		screen.colorPickerClosing = false;
		WaypointListColorPickerController.closeColorPresetEditor(screen);
	}

	static WaypointDetailsActionLayout.Controls detailsActionControls(WaypointListScreen screen) {
		return new WaypointDetailsActionLayout.Controls(
			screen.nameField,
			screen.xField,
			screen.yField,
			screen.zField,
			screen.copyCoordsButton,
			screen.waypointVisibleToggle,
			screen.createButton,
			screen.deleteButton,
			screen.shareButton,
			screen.stopSharingButton,
			screen.closeButton,
			screen.detailsLeft,
			screen.detailsWidth,
			screen.baseNameFieldX,
			screen.baseNameFieldW
		);
	}

	static void hideDetailsForMultiSelection(WaypointListScreen screen) {
		WaypointDetailsVisibilityApplier.hideForMultiSelection(detailsVisibilityControls(screen));
	}

	static boolean isMouseOverDetailsScrollArea(WaypointListScreen screen, double mouseX, double mouseY) {
		return WaypointListDetailsScrollCoordinator.isMouseOverDetailsScrollArea(screen, mouseX, mouseY);
	}

	static double clampDetailsScroll(WaypointListScreen screen, double value) {
		return WaypointListDetailsScrollCoordinator.clampDetailsScroll(screen, value);
	}

	static void registerDetailsScrollWidget(WaypointListScreen screen, AbstractWidget widget, DetailsColumn column) {
		WaypointListDetailsScrollCoordinator.registerDetailsScrollWidget(screen, widget, column);
	}

	static void layoutPropertiesWidgets(WaypointListScreen screen) {
		WaypointListDetailsScrollCoordinator.layoutPropertiesWidgets(screen);
	}

	static void snapshotDetailsDesiredVisibility(WaypointListScreen screen) {
		WaypointListDetailsScrollCoordinator.snapshotDetailsDesiredVisibility(screen);
	}

	static void layoutDetailsScrollWidgets(WaypointListScreen screen) {
		WaypointListDetailsScrollCoordinator.layoutDetailsScrollWidgets(screen);
	}

	static void updateDetailsScrollPositions(WaypointListScreen screen) {
		WaypointListDetailsScrollCoordinator.updateDetailsScrollPositions(screen);
	}
}


