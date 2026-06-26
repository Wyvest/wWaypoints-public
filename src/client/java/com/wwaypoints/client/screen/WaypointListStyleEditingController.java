package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointLabelPresetService;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.List;

final class WaypointListStyleEditingController {
	private WaypointListStyleEditingController() {
	}

	static LabelPreset currentSourcePreset(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		ModConfig.TypeDefaults defaults = screen.createDraftDefaults != null ? screen.createDraftDefaults : screen.quickDefaultsForType(Waypoint.Type.NORMAL);
		return WaypointListStyleStatus.currentSourcePreset(
			bulkSelection,
			screen.currentBulkEditCollection(),
			screen.selected,
			defaults,
			screen.createDraftDefaults != null,
			waypoint -> effectiveSourcePresetId(screen, waypoint)
		);
	}

	static String effectiveSourcePresetId(WaypointListScreen screen, Waypoint waypoint) {
		return WaypointListStyleStatus.effectiveSourcePresetId(
			waypoint,
			screen::quickDefaultsForType,
			WaypointsClient::isAutoPickWaypoint
		);
	}

	static String labelPresetDropdownText(WaypointListScreen screen, LabelPreset preset) {
		String bulkStatus = currentBulkWaypointStyleStatus(screen);
		Waypoint waypoint = WaypointListStylistPresetActions.representativeStyleTarget(screen);
		return WaypointListDisplayText.labelPresetDropdownText(
			preset,
			WaypointListStyleStatus.waypointStyleStatus(bulkStatus, waypoint, currentSourcePreset(screen), WaypointsClient::isAutoPickWaypoint)
		);
	}

	static List<LabelPreset> visibleLabelPresetChoices() {
		return WaypointLabelPresetService.visibleLabelPresetChoices();
	}

	static String currentBulkWaypointStyleStatus(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		return WaypointListStyleStatus.bulkWaypointStyleStatus(
			bulkSelection,
			screen.currentBulkEditCollection(),
			WaypointListEditState.bulkSelectionSupportsLabels(screen),
			waypoint -> effectiveSourcePresetId(screen, waypoint),
			WaypointsClient::isAutoPickWaypoint
		);
	}

	static boolean representativeUsesLockedSpecialPreset(WaypointListScreen screen) {
		return WaypointListStyleStatus.specialPresetLabel(WaypointListStylistPresetActions.representativeStyleTarget(screen), WaypointsClient::isAutoPickWaypoint) != null;
	}

	static Waypoint singleEditableStyleTarget(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		return WaypointListStyleTargets.singleEditable(
			bulkSelection,
			screen.currentBulkEditCollection(),
			screen.isCurrentEditLocked(),
			WaypointListEditState.bulkSelectionSupportsLabels(screen),
			WaypointListStylistPresetActions.representativeStyleTarget(screen),
			screen.selected,
			screen.isSelectedLockedIncludingContainers()
		);
	}

	static Waypoint singleDisplayedStyleTarget(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		return WaypointListStyleTargets.singleDisplayed(
			bulkSelection,
			screen.currentBulkEditCollection(),
			WaypointListEditState.bulkSelectionSupportsLabels(screen),
			WaypointListStylistPresetActions.representativeStyleTarget(screen),
			screen.selected
		);
	}

	static List<Waypoint> currentEditableStyleTargets(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		return WaypointListStyleTargets.editableList(
			bulkSelection,
			screen.currentBulkEditCollection(),
			screen.isCurrentEditLocked(),
			WaypointListEditState.bulkSelectionSupportsLabels(screen),
			singleEditableStyleTarget(screen)
		);
	}

	static LabelComposition createDraftComposition(WaypointListScreen screen) {
		if (screen.selected != null) {
			return null;
		}
		if (screen.createDraftComposition == null) {
			LabelPreset preset = currentSourcePreset(screen);
			if (preset != null && preset.composition != null) {
				screen.createDraftComposition = LabelCompositions.deepCopy(preset.composition);
			}
			if (screen.createDraftComposition == null) {
				screen.createDraftComposition = LabelCompositions.defaultComposition();
			}
		}
		if (screen.createDraftComposition.icon == null) {
			screen.createDraftComposition.icon = new IconElement();
		}
		screen.createDraftComposition.icon.visible = true;
		return screen.createDraftComposition;
	}

	static boolean createDraftLabelDiffersFromPreset(WaypointListScreen screen, LabelPreset preset) {
		return WaypointLabelPresetService.draftLabelDiffersFromPreset(
			screen.createDraftLabelTouched,
			screen.createDraftComposition,
			screen.createDraftGlobals,
			preset
		);
	}

	static LabelComposition effectiveStyleComposition(Waypoint waypoint) {
		return WaypointLabelPresetService.effectiveStyleComposition(waypoint, WaypointsClient.getConfig());
	}

	static LabelGlobals effectiveStyleGlobals(Waypoint waypoint) {
		return WaypointLabelPresetService.effectiveStyleGlobals(waypoint, WaypointsClient.getConfig());
	}

	static boolean hasVisibleCurrentStyleIconLayer(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint != null) {
			return WaypointLabelPresetService.hasVisibleIconLayer(effectiveStyleComposition(waypoint));
		}
		if (screen.selected == null) {
			LabelComposition draft = createDraftComposition(screen);
			return WaypointLabelPresetService.hasVisibleIconLayer(draft);
		}
		LabelPreset preset = currentSourcePreset(screen);
		return WaypointLabelPresetService.hasVisiblePresetIconLayer(preset);
	}

	static IconElement effectiveIconElement(Waypoint waypoint) {
		return WaypointLabelPresetService.effectiveIconElement(waypoint, WaypointsClient.getConfig());
	}

	static void openPresetLibrary(WaypointListScreen screen) {
		if (screen.minecraftClient() != null) {
			screen.minecraftClient().setScreen(new PresetLibraryScreen(screen));
		}
	}

	static void openPresetForEditing(WaypointListScreen screen, String presetId) {
		if (screen.minecraftClient() != null) {
			screen.minecraftClient().setScreen(SettingsScreen.labelPresetStylist(screen, presetId));
		}
	}

	static IconElement.Source rowIconSource(WaypointListScreen screen, Waypoint waypoint) {
		return WaypointListRowIconModel.source(waypoint, target -> effectiveSourcePresetId(screen, target), WaypointListStyleEditingController::effectiveIconElement);
	}

	static String rowBlockIconId(WaypointListScreen screen, Waypoint waypoint) {
		return WaypointListRowIconModel.blockIconId(
			waypoint,
			WaypointListStyleEditingController::effectiveIconElement,
			target -> WaypointListIconDropdownState.currentWorldBlockIconId(screen, target),
			WaypointListScreen.DEFAULT_BLOCK_ICON_ID
		);
	}

	static String rowCustomIconFile(Waypoint waypoint) {
		return WaypointListRowIconModel.customIconFile(waypoint, WaypointListStyleEditingController::effectiveIconElement);
	}
}




