package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointConnectionLimit;
import com.wwaypoints.client.WaypointManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

final class WaypointMultiActionService {
	private WaypointMultiActionService() {
	}

	static String commonGroupId(List<Waypoint> selection, WaypointManager manager) {
		String groupId = null;
		for (Waypoint waypoint : selection) {
			String current = manager.getGroupIdForWaypoint(waypoint.getId());
			if (current == null) {
				return null;
			}
			if (groupId == null) {
				groupId = current;
			} else if (!groupId.equals(current)) {
				return null;
			}
		}
		return groupId;
	}

	static String commonFolderId(List<Waypoint> selection, WaypointManager manager) {
		String folderId = null;
		for (Waypoint waypoint : selection) {
			String current = manager.getFolderIdForWaypoint(waypoint.getId());
			if (current == null) {
				return null;
			}
			if (folderId == null) {
				folderId = current;
			} else if (!folderId.equals(current)) {
				return null;
			}
		}
		return folderId;
	}

	static List<Waypoint> selectedWaypoints(Set<String> selectedIds, WaypointManager manager) {
		return selectedWaypoints(selectedIds, manager, List.of());
	}

	static List<Waypoint> sharingSelection(Waypoint primary, Set<String> selectedIds,
		WaypointManager manager, List<ListEntry> visibleEntries) {
		if (selectedIds != null && !selectedIds.isEmpty()) return selectedWaypoints(selectedIds, manager, visibleEntries);
		return primary != null ? List.of(primary) : List.of();
	}

	static List<Waypoint> selectedWaypoints(Set<String> selectedIds, WaypointManager manager, List<ListEntry> visibleEntries) {
		List<Waypoint> out = new ArrayList<>();
		if (selectedIds == null || selectedIds.isEmpty() || manager == null) return out;
		Set<String> emitted = new HashSet<>();
		if (visibleEntries != null) {
			for (ListEntry entry : visibleEntries) {
				String id = entry != null && entry.waypoint != null ? entry.waypoint.getId() : null;
				if (id == null || !selectedIds.contains(id) || !emitted.add(id)) continue;
				Waypoint waypoint = manager.getById(id);
				if (waypoint != null) out.add(waypoint);
			}
		}
		for (Waypoint waypoint : manager.getWaypoints()) {
			String id = waypoint != null ? waypoint.getId() : null;
			if (id != null && selectedIds.contains(id) && emitted.add(id)) out.add(waypoint);
		}
		return out;
	}

	static boolean isDeathsFolderId(String folderId, WaypointManager manager) {
		if (folderId == null) {
			return false;
		}
		Waypoint folder = manager.getById(folderId);
		return folder != null && folder.getType() == Waypoint.Type.FOLDER && WaypointsClient.isSystemDeathsFolder(folder);
	}

	static boolean isHopliteFolderId(String folderId, WaypointManager manager) {
		if (folderId == null) {
			return false;
		}
		Waypoint folder = manager.getById(folderId);
		return folder != null && folder.getType() == Waypoint.Type.FOLDER && WaypointsClient.isSystemHopliteFolder(folder);
	}

	static List<MultiAction> availableActions(List<Waypoint> selection) {
		if (selection.isEmpty()) {
			return List.of();
		}
		if (selection.stream().anyMatch(w -> w != null && w.isDeathWaypoint())) {
			return List.of();
		}
		boolean allNormal = true;
		boolean allNormalOrClump = true;
		for (Waypoint waypoint : selection) {
			if (waypoint.getType() != Waypoint.Type.NORMAL) {
				allNormal = false;
			}
			if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) {
				allNormalOrClump = false;
			}
		}
		List<MultiAction> actions = new ArrayList<>();
		if (selection.size() == 2 && allNormal && closeEnoughToConnect(selection.get(0), selection.get(1))) {
			actions.add(MultiAction.CONNECT);
		}
		if (selection.size() >= 2 && allNormalOrClump) {
			actions.add(MultiAction.GROUP);
		}
		return actions;
	}

	static Waypoint applyAction(
		MultiAction action,
		List<Waypoint> selection,
		WaypointManager manager,
		ModConfig config,
		BiConsumer<Waypoint, ModConfig.TypeDefaults> applyDefaultLabelPreset,
		Consumer<String> showStatusToast
	) {
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(manager, selection, true);
		if (!permission.allowed()) {
			showStatusToast.accept(permission.reason());
			return null;
		}
		List<MultiAction> options = availableActions(selection);
		if (options.isEmpty() || selection.isEmpty()) {
			return null;
		}
		if (!options.contains(action)) {
			action = options.get(0);
		}

		String commonGroupId = commonGroupId(selection, manager);
		Waypoint result = null;
		if (action == MultiAction.CONNECT && selection.size() == 2) {
			result = manager.connectWaypoints(selection.get(0), selection.get(1));
		} else if (action == MultiAction.GROUP) {
			result = manager.createGroup("", selection);
		}

		if (result == null) {
			return null;
		}
		applyGroupDefaults(result, config, applyDefaultLabelPreset);
		if (commonGroupId != null && action != MultiAction.GROUP) {
			Waypoint group = manager.getById(commonGroupId);
			if (group != null && group.getType() == Waypoint.Type.GROUP) {
				manager.addMemberToGroup(group, result);
			}
		}
		return result;
	}

	static Waypoint combineClumps(List<Waypoint> selection, WaypointManager manager, Consumer<String> showStatusToast) {
		if (selection == null || selection.size() < 2) return null;
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(manager, selection, true);
		if (!permission.allowed()) {
			showStatusToast.accept(permission.reason());
			return null;
		}
		return manager.combineClumps(selection);
	}

	private static boolean closeEnoughToConnect(Waypoint aWaypoint, Waypoint bWaypoint) {
		return WaypointConnectionLimit.withinLimit(aWaypoint.getPosition(), bWaypoint.getPosition());
	}

	static void applyGroupDefaults(
		Waypoint result,
		ModConfig config,
		BiConsumer<Waypoint, ModConfig.TypeDefaults> applyDefaultLabelPreset
	) {
		if (result.getType() == Waypoint.Type.GROUP && config != null && config.groupDefaults != null) {
			ModConfig.TypeDefaults defaults = config.groupDefaults;
			result.setDisplayMode(defaults.displayMode != null ? defaults.displayMode : Waypoint.DisplayMode.LABEL_ONLY);
			boolean useStylist = !defaults.overrideLabelStylist;
			Waypoint.LabelType labelType = useStylist
				? ((config.defaultLabelType != null && config.defaultLabelType != Waypoint.LabelType.NONE) ? config.defaultLabelType : Waypoint.LabelType.INITIAL)
				: ((defaults.labelType != null && defaults.labelType != Waypoint.LabelType.NONE) ? defaults.labelType : Waypoint.LabelType.TEXT);
			result.setLabelType(labelType);
			if (useStylist) {
				result.clearShowDistanceOverride();
			}
			result.setRenderThroughWallsOverride(defaults.blockThroughWalls);
			if (defaults.outlineOpacityPercent >= 0) result.setOutlineOpacityPercentOverride(defaults.outlineOpacityPercent); else result.clearOutlineOpacityPercentOverride();
			if (defaults.fillOpacityPercent >= 0) result.setFillOpacityPercentOverride(defaults.fillOpacityPercent); else result.clearFillOpacityPercentOverride();
			if (defaults.outlineThickness != null && Float.isFinite(defaults.outlineThickness)) {
				result.setOutlineThicknessOverride(defaults.outlineThickness);
			} else {
				result.clearOutlineThicknessOverride();
			}
			result.clearIconScaleOverride();
			applyDefaultLabelPreset.accept(result, defaults);
			result.setColor(WaypointsClient.pickNewWaypointColor(Waypoint.Type.GROUP));
		}
	}
}
