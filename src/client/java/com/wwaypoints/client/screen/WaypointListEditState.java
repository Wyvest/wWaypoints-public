package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointCreationStyle;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointLabelPresetService;

import java.util.List;

final class WaypointListEditState {
	private WaypointListEditState() {
	}

	static boolean isCustomSortOrder() {
		return WaypointListRules.isCustomSortOrder(WaypointsClient.getConfig());
	}

	static WaypointCreationStyle newCreationStyle() {
		return WaypointCreationStyle.fromPreset(com.wwaypoints.client.label.preset.LabelPresetStore.defaultPreset());
	}

	static WaypointCreationStyle createDraftStyle(WaypointListScreen screen) {
		if (screen.selected != null) {
			return null;
		}
		if (screen.createDraftStyle == null) {
			screen.createDraftStyle = WaypointCreationStyleUtil.copyStyle(newCreationStyle());
		}
		return screen.createDraftStyle;
	}

	static String getCurrentEditIconId(WaypointListScreen screen) {
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor != null) {
			String id = anchor.getIconId();
			return (id == null || id.isBlank()) ? WaypointListScreen.DEFAULT_ICON_ID : id;
		}
		WaypointCreationStyle d = screen.createDraftStyle();
		if (d == null || d.iconId == null || d.iconId.isBlank()) {
			return WaypointListScreen.DEFAULT_ICON_ID;
		}
		return d.iconId;
	}

	static List<Waypoint> currentBulkEditSelection(WaypointListScreen screen) {
		if (screen.multiSelectedIds.size() <= 1) {
			return List.of();
		}
		return WaypointMultiActionService.selectedWaypoints(screen.multiSelectedIds, WaypointsClient.waypointManager, screen.listEntries);
	}

	static EditCollection classifyBulkEditCollection(List<Waypoint> selection) {
		return WaypointBulkEditModel.classifyCollection(selection);
	}

	static EditCollection currentBulkEditCollection(WaypointListScreen screen) {
		return classifyBulkEditCollection(screen.currentBulkEditSelection());
	}

	static boolean isBulkEditActive(WaypointListScreen screen) {
		return screen.currentBulkEditCollection() != null;
	}

	static BulkEditProfile currentBulkEditProfile(WaypointListScreen screen) {
		return WaypointBulkEditModel.profile(screen.currentBulkEditSelection());
	}

	static boolean bulkSelectionSupportsLabels(WaypointListScreen screen) {
		return WaypointBulkEditModel.supportsLabels(screen.currentBulkEditProfile());
	}

	static boolean bulkSelectionSupportsBlocks(WaypointListScreen screen) {
		return WaypointBulkEditModel.supportsBlocks(screen.currentBulkEditProfile());
	}

	static boolean mixedSelectionWideLabelEditorActive(WaypointListScreen screen) {
		return WaypointBulkEditModel.wideLabelEditorActive(screen.currentBulkEditProfile());
	}

	static boolean commonBulkFieldsEditorActive(WaypointListScreen screen) {
		return WaypointBulkEditModel.commonFieldsEditorActive(screen.currentBulkEditProfile());
	}

	static boolean groupEditorActive(WaypointListScreen screen) {
		EditCollection bulkCollection = screen.currentBulkEditCollection();
		if (bulkCollection != null) {
			return bulkCollection == EditCollection.GROUPS;
		}
		return screen.selected != null && screen.selected.getType() == Waypoint.Type.GROUP;
	}

	static boolean isWaypointLockedIncludingContainers(Waypoint waypoint) {
		return WaypointListLockActions.isLockedIncludingContainers(waypoint, WaypointsClient.waypointManager);
	}

	static boolean isCurrentEditLocked(WaypointListScreen screen) {
		EditCollection bulkCollection = screen.currentBulkEditCollection();
		if (bulkCollection != null) {
			return WaypointListLockActions.anyLockedIncludingContainers(screen.currentBulkEditSelection(), WaypointsClient.waypointManager);
		}
		return screen.isSelectedLockedIncludingContainers();
	}

	static boolean bulkSelectionAllType(WaypointListScreen screen, Waypoint.Type type) {
		return WaypointBulkEditModel.allType(screen.currentBulkEditSelection(), type);
	}

	static Waypoint currentEditAnchor(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && screen.currentBulkEditCollection() != null) {
			return bulkSelection.get(0);
		}
		return screen.selected;
	}

	static void applyCreationPreset(Waypoint waypoint, WaypointCreationStyle defaults) {
		WaypointLabelPresetService.applyCreationPreset(waypoint, defaults);
	}
}







