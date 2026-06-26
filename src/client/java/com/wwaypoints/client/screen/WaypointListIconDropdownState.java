package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointLabelPresetService;
import com.wwaypoints.client.label.CustomIcons;
import com.wwaypoints.client.label.compose.IconElement;

import java.util.List;

final class WaypointListIconDropdownState {
	private WaypointListIconDropdownState() {
	}

	static List<String> pinnedBlockIconValues(WaypointListScreen screen) {
		ModConfig cfg = WaypointsClient.getConfig();
		return WaypointListIconDropdownModel.pinnedBlockIconValues(
			WaypointListScreen.DEFAULT_BLOCK_DROPDOWN_ID,
			WaypointListScreen.MULTIPLE_BLOCKS_DROPDOWN_ID,
			currentBlockIconDropdownValue(screen),
			cfg != null ? cfg.pinnedBlockIcons : null
		);
	}

	static String currentBlockIconDropdownValue(WaypointListScreen screen) {
		return WaypointListIconDropdownModel.blockDropdownValue(
			currentMixedBulkBlockIconDropdownValue(screen),
			currentQuickBlockIconElement(screen),
			WaypointListScreen.DEFAULT_BLOCK_DROPDOWN_ID
		);
	}

	static String blockIconDropdownLabel(WaypointListScreen screen, String iconId) {
		return WaypointListDisplayText.blockIconDropdownLabel(
			iconId,
			WaypointListScreen.MULTIPLE_BLOCKS_DROPDOWN_ID,
			WaypointListScreen.DEFAULT_BLOCK_DROPDOWN_ID,
			() -> currentDefaultBlockPreviewIconId(screen),
			WaypointListScreen.DEFAULT_ICON_ID
		);
	}

	static String resolveBlockDropdownIconId(WaypointListScreen screen, String iconId) {
		return WaypointListIconDropdownModel.resolveBlockDropdownIconId(
			iconId,
			WaypointListScreen.MULTIPLE_BLOCKS_DROPDOWN_ID,
			WaypointListScreen.DEFAULT_BLOCK_DROPDOWN_ID,
			currentMixedBulkBlockPreviewIconId(screen),
			currentDefaultBlockPreviewIconId(screen),
			WaypointListScreen.DEFAULT_ICON_ID
		);
	}

	static boolean isDefaultBlockDropdownId(String iconId) {
		return WaypointListIconDropdownModel.isDefaultBlock(iconId, WaypointListScreen.DEFAULT_BLOCK_DROPDOWN_ID);
	}

	static boolean isMultipleBlocksDropdownId(String iconId) {
		return WaypointListIconDropdownModel.isMultipleBlock(iconId, WaypointListScreen.MULTIPLE_BLOCKS_DROPDOWN_ID);
	}

	static String currentMixedBulkBlockIconDropdownValue(WaypointListScreen screen) {
		return WaypointListIconDropdownModel.mixedBulkBlockDropdownValue(
			screen.currentBulkEditSelection(),
			screen.currentBulkEditCollection() != null,
			WaypointListStyleEditingController::effectiveIconElement,
			WaypointListScreen.MULTIPLE_BLOCKS_DROPDOWN_ID
		);
	}

	static String currentMixedBulkBlockPreviewIconId(WaypointListScreen screen) {
		return WaypointListIconDropdownModel.mixedBulkBlockPreviewIconId(
			screen.currentBulkEditSelection(),
			screen.currentBulkEditCollection() != null,
			WaypointListStyleEditingController::effectiveIconElement,
			WaypointListScreen.DEFAULT_ICON_ID
		);
	}

	static IconElement currentQuickBlockIconElement(WaypointListScreen screen) {
		Waypoint waypoint = WaypointListStyleEditingController.singleDisplayedStyleTarget(screen);
		return WaypointListIconDropdownModel.quickBlockIconElement(
			waypoint,
			screen.selected == null,
			WaypointListStyleEditingController::effectiveIconElement,
			() -> WaypointListStyleEditingController.createDraftComposition(screen),
			() -> WaypointListStyleEditingController.currentSourcePreset(screen)
		);
	}

	static List<String> pinnedCustomIconValues(WaypointListScreen screen) {
		ModConfig cfg = WaypointsClient.getConfig();
		return WaypointListIconDropdownModel.pinnedCustomIconValues(
			WaypointListScreen.MULTIPLE_CUSTOM_ICONS_DROPDOWN_ID,
			currentCustomIconDropdownValue(screen),
			CustomIcons.listAvailable(),
			cfg != null ? cfg.pinnedCustomIcons : null
		);
	}

	static String currentCustomIconDropdownValue(WaypointListScreen screen) {
		return WaypointListIconDropdownModel.customDropdownValue(
			currentMixedBulkCustomIconDropdownValue(screen),
			currentCustomIconFile(screen)
		);
	}

	static String customIconDropdownLabel(String name) {
		return WaypointListDisplayText.customIconDropdownLabel(name, WaypointListScreen.MULTIPLE_CUSTOM_ICONS_DROPDOWN_ID);
	}

	static boolean isMultipleCustomIconsDropdownId(String name) {
		return WaypointListIconDropdownModel.isMultipleCustom(name, WaypointListScreen.MULTIPLE_CUSTOM_ICONS_DROPDOWN_ID);
	}

	static String currentMixedBulkCustomIconDropdownValue(WaypointListScreen screen) {
		return WaypointListIconDropdownModel.mixedBulkCustomDropdownValue(
			screen.currentBulkEditSelection(),
			screen.currentBulkEditCollection() != null,
			WaypointListStyleEditingController::effectiveIconElement,
			WaypointListScreen.MULTIPLE_CUSTOM_ICONS_DROPDOWN_ID
		);
	}

	static String currentMixedBulkCustomPreviewFile(WaypointListScreen screen) {
		return WaypointListIconDropdownModel.mixedBulkCustomPreviewFile(
			screen.currentBulkEditSelection(),
			screen.currentBulkEditCollection() != null,
			WaypointListStyleEditingController::effectiveIconElement
		);
	}

	static IconElement.Source currentQuickIconSource(WaypointListScreen screen) {
		Waypoint waypoint = WaypointListStyleEditingController.singleDisplayedStyleTarget(screen);
		return WaypointLabelPresetService.currentQuickIconSource(
			waypoint != null ? WaypointListStyleEditingController.effectiveIconElement(waypoint) : null,
			waypoint == null && screen.selected == null ? WaypointListStyleEditingController.createDraftComposition(screen) : null,
			WaypointListStyleEditingController.currentSourcePreset(screen)
		);
	}

	static boolean bulkHasMultipleIconTypes(WaypointListScreen screen) {
		return currentBulkIconSources(screen).size() > 1;
	}

	static List<IconElement.Source> currentBulkIconSources(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (bulkSelection.isEmpty() || screen.currentBulkEditCollection() == null) {
			return List.of();
		}
		return WaypointLabelPresetService.bulkIconSources(bulkSelection, WaypointListStyleEditingController::effectiveIconElement);
	}

	static Waypoint currentBulkIconPreviewWaypoint(WaypointListScreen screen) {
		List<Waypoint> targets = currentBulkIconPreviewTargets(screen);
		return WaypointLabelPresetService.bulkIconPreviewWaypoint(targets, System.currentTimeMillis());
	}

	static List<Waypoint> currentBulkIconPreviewTargets(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (bulkSelection.isEmpty() || screen.currentBulkEditCollection() == null) {
			return List.of();
		}
		return WaypointLabelPresetService.bulkIconPreviewTargets(bulkSelection);
	}

	static String currentBlockIconId(WaypointListScreen screen) {
		String dropdownValue = screen.blockIconDropdown != null ? screen.blockIconDropdown.getValue() : null;
		Waypoint waypoint = WaypointListStyleEditingController.singleDisplayedStyleTarget(screen);
		return WaypointListIconDropdownModel.currentBlockIconId(
			dropdownValue,
			WaypointListScreen.MULTIPLE_BLOCKS_DROPDOWN_ID,
			WaypointListScreen.DEFAULT_BLOCK_DROPDOWN_ID,
			currentMixedBulkBlockPreviewIconId(screen),
			currentDefaultBlockPreviewIconId(screen),
			currentWorldBlockIconId(screen, waypoint),
			currentQuickBlockIconElement(screen),
			WaypointListRules.rememberedBlockIconId(waypoint),
			WaypointListScreen.DEFAULT_BLOCK_ICON_ID
		);
	}

	static String currentDefaultBlockPreviewIconId(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		boolean bulkEditing = !bulkSelection.isEmpty() && screen.currentBulkEditCollection() != null;
		return WaypointListIconDropdownModel.defaultBlockPreviewIconId(
			bulkSelection,
			bulkEditing,
			WaypointListStyleEditingController.singleDisplayedStyleTarget(screen),
			waypoint -> currentWorldBlockIconId(screen, waypoint),
			WaypointListRules::rememberedBlockIconId,
			WaypointListScreen.DEFAULT_BLOCK_ICON_ID
		);
	}

	static String currentCustomIconFile(WaypointListScreen screen) {
		Waypoint waypoint = WaypointListStyleEditingController.singleDisplayedStyleTarget(screen);
		return WaypointListIconDropdownModel.customFile(
			waypoint != null ? WaypointListStyleEditingController.effectiveIconElement(waypoint) : null,
			waypoint == null && screen.selected == null ? () -> WaypointListStyleEditingController.createDraftComposition(screen) : null,
			() -> WaypointListStyleEditingController.currentSourcePreset(screen)
		);
	}

	static String currentCustomIconPreviewFile(WaypointListScreen screen) {
		String dropdownValue = screen.customIconDropdown != null ? screen.customIconDropdown.getValue() : null;
		return WaypointListIconDropdownModel.customPreviewFile(
			dropdownValue,
			WaypointListScreen.MULTIPLE_CUSTOM_ICONS_DROPDOWN_ID,
			() -> currentMixedBulkCustomPreviewFile(screen),
			() -> currentCustomIconFile(screen)
		);
	}

	static String currentWorldBlockIconId(WaypointListScreen screen, Waypoint waypoint) {
		return WaypointWorldBlockIconLookup.currentWorldBlockIconId(
			waypoint,
			screen.selected == null && !screen.isBulkEditActive(),
			screen::currentDraftOrPlayerPosition,
			screen::iconIdForWorldBlock,
			screen::iconIdForWorldBlockIgnoringAir
		);
	}
}







