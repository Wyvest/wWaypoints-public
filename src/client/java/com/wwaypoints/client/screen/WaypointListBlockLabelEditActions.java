package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointCreationStyle;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointFadeDefaults;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

final class WaypointListBlockLabelEditActions {
	private WaypointListBlockLabelEditActions() {
	}

	static void setEditDisplayMode(WaypointListScreen screen, Waypoint.DisplayMode mode) {
		Waypoint.DisplayMode next = WaypointListRules.normalizeDisplayMode(mode);
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && screen.currentBulkEditCollection() != null) {
			if (screen.isCurrentEditLocked()) {
				screen.updateActionButtons();
				return;
			}
			screen.pushUndoState();
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null) {
					continue;
				}
				waypoint.setDisplayMode(next);
				if (next.includesLabel() && waypoint.getLabelType() == Waypoint.LabelType.NONE) {
					waypoint.setLabelType(Waypoint.LabelType.INITIAL);
				}
			}
			screen.markDirty();
		} else if (screen.selected != null) {
			if (screen.isSelectedLockedIncludingContainers()) {
				screen.updateActionButtons();
				return;
			}
			if (screen.selected.getDisplayMode() != next) {
				screen.pushUndoState();
			}
			screen.selected.setDisplayMode(next);
			if (next.includesLabel() && screen.selected.getLabelType() == Waypoint.LabelType.NONE) {
				screen.selected.setLabelType(Waypoint.LabelType.INITIAL);
			}
			screen.markDirty();
		} else {
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d != null) {
				screen.createDraftStyleTouched = true;
				d.displayMode = next;
				if (next.includesLabel() && (d.labelType == null || d.labelType == Waypoint.LabelType.NONE)) {
					d.labelType = Waypoint.LabelType.INITIAL;
				}
			}
		}
		screen.updateActionButtons();
	}

	static void toggleBlockEnabled(WaypointListScreen screen) {
		if (isDynamicYLocked(screen)) {
			screen.updateActionButtons();
			return;
		}
		Waypoint.DisplayMode dm = screen.getCurrentEditDisplayMode();
		boolean labelEnabled = dm.includesLabel();
		boolean blockEnabled = dm.includesBlock();
		setEditDisplayMode(screen, WaypointListRules.displayModeFromBooleans(labelEnabled, !blockEnabled));
	}

	static void toggleLabelEnabled(WaypointListScreen screen) {
		Waypoint.DisplayMode dm = screen.getCurrentEditDisplayMode();
		boolean labelEnabled = dm.includesLabel();
		boolean blockEnabled = dm.includesBlock();
		setEditDisplayMode(screen, WaypointListRules.displayModeFromBooleans(!labelEnabled, blockEnabled));
	}

	static boolean isBlockEnabled(WaypointListScreen screen) {
		return !isDynamicYLocked(screen) && screen.getCurrentEditDisplayMode().includesBlock();
	}

	static boolean isLabelEnabled(WaypointListScreen screen) {
		return screen.getCurrentEditDisplayMode().includesLabel();
	}

	static boolean isDynamicYLocked(WaypointListScreen screen) {
		if (screen == null) {
			return false;
		}
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor != null) {
			return anchor.getType() == Waypoint.Type.NORMAL && anchor.isDynamicY();
		}
		return WaypointListCoordinateFields.isDynamicYValue(screen.yField);
	}

	static boolean getCurrentEditRenderThroughWallsEffective(WaypointListScreen screen) {
		if (isDynamicYLocked(screen)) {
			return false;
		}
		boolean global = WaypointsClient.getConfig().renderThroughWalls;
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor != null) {
			return anchor.hasRenderThroughWallsOverride()
				? Boolean.TRUE.equals(anchor.getRenderThroughWallsOverride())
				: global;
		}
		WaypointCreationStyle d = screen.createDraftStyle();
		return d != null ? d.blockThroughWalls : global;
	}

	static boolean getCurrentEditShowDistanceEffective(WaypointListScreen screen) {
		boolean global = WaypointsClient.getConfig().showDistance;
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor != null) {
			return anchor.hasShowDistanceOverride()
				? Boolean.TRUE.equals(anchor.getShowDistanceOverride())
				: global;
		}
		WaypointCreationStyle d = screen.createDraftStyle();
		return d != null ? d.showDistance : global;
	}

	static float globalLabelFadeStart() {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null || cfg.labelFadeStartBlocks == null || !Float.isFinite(cfg.labelFadeStartBlocks)) {
			return 0.0f;
		}
		return Math.max(0.0f, cfg.labelFadeStartBlocks);
	}

	static float globalLabelFadeEnd() {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null || cfg.labelFadeEndBlocks == null || !Float.isFinite(cfg.labelFadeEndBlocks)) {
			return 0.0f;
		}
		return Math.max(0.0f, cfg.labelFadeEndBlocks);
	}

	static float defaultLabelFadeStartForSelected(WaypointListScreen screen) {
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor == null) {
			return globalLabelFadeStart();
		}
		if (anchor.isAutoSupplyDrop()) {
			return (float) WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_START_BLOCKS;
		}
		if (anchor.isDeathWaypoint()) {
			return (float) WaypointFadeDefaults.DEATH_LABEL_FADE_START_BLOCKS;
		}
		return globalLabelFadeStart();
	}

	static float defaultLabelFadeEndForSelected(WaypointListScreen screen) {
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor == null) {
			return globalLabelFadeEnd();
		}
		if (anchor.isAutoSupplyDrop()) {
			return (float) WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_END_BLOCKS;
		}
		if (anchor.isDeathWaypoint()) {
			return (float) WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS;
		}
		return globalLabelFadeEnd();
	}

	static Float getCurrentEditLabelFadeStartEffective(WaypointListScreen screen) {
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor == null) {
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d != null && d.labelFadeStartBlocks != null && Float.isFinite(d.labelFadeStartBlocks)) {
				return Math.max(0.0f, d.labelFadeStartBlocks);
			}
			return globalLabelFadeStart();
		}
		if (anchor.getType() == Waypoint.Type.GROUP) {
			return 0.0f;
		}
		if (anchor.hasLabelFadeRangeOverride()) {
			return anchor.getLabelFadeStartBlocksOverride();
		}
		return defaultLabelFadeStartForSelected(screen);
	}

	static Float getCurrentEditLabelFadeEndEffective(WaypointListScreen screen) {
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor == null) {
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d != null && d.labelFadeEndBlocks != null && Float.isFinite(d.labelFadeEndBlocks)) {
				return Math.max(0.0f, d.labelFadeEndBlocks);
			}
			return globalLabelFadeEnd();
		}
		if (anchor.getType() == Waypoint.Type.GROUP) {
			return 0.0f;
		}
		if (anchor.hasLabelFadeRangeOverride()) {
			return anchor.getLabelFadeEndBlocksOverride();
		}
		return defaultLabelFadeEndForSelected(screen);
	}

	static void setCurrentEditLabelFadeRange(WaypointListScreen screen, Float startBlocks, Float endBlocks) {
		float start = startBlocks != null ? startBlocks : 0.0f;
		float end = endBlocks != null ? endBlocks : 0.0f;
		start = Math.max(0.0f, start);
		end = Math.max(0.0f, end);
		if (start < end) {
			float tmp = start;
			start = end;
			end = tmp;
		}

		float defStart = defaultLabelFadeStartForSelected(screen);
		float defEnd = defaultLabelFadeEndForSelected(screen);
		boolean matchesDefault = Math.abs(start - defStart) < 0.05f && Math.abs(end - defEnd) < 0.05f;
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		EditCollection bulkCollection = screen.currentBulkEditCollection();
		if (bulkCollection != null) {
			if (bulkCollection != EditCollection.WAYPOINTS || screen.isCurrentEditLocked()) {
				return;
			}
			screen.pushUndoStateForEditIfNeeded("label-fade");
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null || waypoint.getType() == Waypoint.Type.GROUP || waypoint.getType() == Waypoint.Type.FOLDER) {
					continue;
				}
				if (matchesDefault) {
					waypoint.clearLabelFadeRangeOverride();
				} else {
					waypoint.setLabelFadeRangeOverride(start, end);
				}
			}
			WaypointsClient.saveWaypoints();
			screen.updateActionButtons();
			return;
		}

		if (screen.selected == null) {
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d == null) {
				return;
			}
			screen.createDraftStyleTouched = true;
			if (matchesDefault) {
				d.labelFadeStartBlocks = null;
				d.labelFadeEndBlocks = null;
			} else {
				d.labelFadeStartBlocks = start;
				d.labelFadeEndBlocks = end;
			}
			screen.updateActionButtons();
			return;
		}

		if (screen.selected.getType() == Waypoint.Type.GROUP || screen.selected.getType() == Waypoint.Type.FOLDER || screen.isSelectedLockedIncludingContainers()) {
			return;
		}
		screen.pushUndoStateForEditIfNeeded("label-fade");
		if (matchesDefault) {
			screen.selected.clearLabelFadeRangeOverride();
		} else {
			screen.selected.setLabelFadeRangeOverride(start, end);
		}
		WaypointsClient.saveWaypoints();
		screen.updateActionButtons();
	}

	static Component labelFadeRangeLabel(WaypointListScreen screen) {
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor != null && anchor.getType() == Waypoint.Type.GROUP) {
			return Component.literal("Label Fade Range: N/A");
		}
		if (!isLabelEnabled(screen)) {
			return Component.literal("Label Fade Range: Disabled");
		}
		float start = getCurrentEditLabelFadeStartEffective(screen);
		float end = getCurrentEditLabelFadeEndEffective(screen);
		if (anchor == null) {
			WaypointCreationStyle d = screen.createDraftStyle();
			boolean overridden = d != null && d.labelFadeStartBlocks != null && d.labelFadeEndBlocks != null;
			if (!overridden) {
				float ds = defaultLabelFadeStartForSelected(screen);
				float de = defaultLabelFadeEndForSelected(screen);
				return Component.literal(String.format(Locale.ROOT, "Label Fade Range: Default (%.1f \u2192 %.1f)", ds, de));
			}
			return Component.literal(String.format(Locale.ROOT, "Label Fade Range: %.1f \u2192 %.1f", start, end));
		}
		boolean overridden = anchor.hasLabelFadeRangeOverride();
		if (!overridden) {
			float ds = defaultLabelFadeStartForSelected(screen);
			float de = defaultLabelFadeEndForSelected(screen);
			return Component.literal(String.format(Locale.ROOT, "Label Fade Range: Default (%.1f \u2192 %.1f)", ds, de));
		}
		return Component.literal(String.format(Locale.ROOT, "Label Fade Range: %.1f \u2192 %.1f", start, end));
	}

	static Component outlineThicknessLabel(WaypointListScreen screen, float value) {
		float global = WaypointsClient.getConfig().outlineThickness;
		WaypointCreationStyle d = screen.createDraftStyle();
		Waypoint anchor = screen.currentEditAnchor();
		boolean overridden = anchor != null ? anchor.hasOutlineThicknessOverride() : (d != null && d.outlineThickness != null);
		return WaypointListDisplayText.outlineThicknessLabel(global, value, overridden);
	}

	static Component labelScaleOverrideLabel(WaypointListScreen screen, float value) {
		float global = WaypointsClient.getConfig().iconScale;
		WaypointCreationStyle d = screen.createDraftStyle();
		Waypoint anchor = screen.currentEditAnchor();
		boolean overridden = anchor != null ? anchor.hasIconScaleOverride() : (d != null && d.iconScale != null);
		return WaypointListDisplayText.labelScaleOverrideLabel(global, value, overridden);
	}

	static void toggleShowDistance(WaypointListScreen screen) {
		ModConfig cfg = WaypointsClient.getConfig();
		boolean global = cfg != null && cfg.showDistance;
		boolean cur;
		if (screen.isBulkEditActive()) {
			List<Waypoint> selection = screen.currentBulkEditSelection();
			cur = !selection.isEmpty() && selection.stream().allMatch(waypoint ->
				waypoint.hasShowDistanceOverride() ? Boolean.TRUE.equals(waypoint.getShowDistanceOverride()) : global
			);
		} else {
			cur = screen.selected != null
				? (screen.selected.hasShowDistanceOverride() ? Boolean.TRUE.equals(screen.selected.getShowDistanceOverride()) : global)
				: getCurrentEditShowDistanceEffective(screen);
		}
		boolean next = !cur;
		if (screen.isBulkEditActive()) {
			if (screen.isCurrentEditLocked()) {
				screen.updateActionButtons();
				return;
			}
			screen.pushUndoState();
			for (Waypoint waypoint : screen.currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (next == global) {
					waypoint.clearShowDistanceOverride();
				} else {
					waypoint.setShowDistanceOverride(next);
				}
			}
			WaypointsClient.saveWaypoints();
		} else if (screen.selected != null) {
			if (screen.isSelectedLockedIncludingContainers()) {
				screen.updateActionButtons();
				return;
			}
			screen.pushUndoState();
			if (next == global) {
				screen.selected.clearShowDistanceOverride();
			} else {
				screen.selected.setShowDistanceOverride(next);
			}
			WaypointsClient.saveWaypoints();
		}
		if (screen.selected == null) {
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d != null) {
				screen.createDraftStyleTouched = true;
				d.showDistance = next;
			}
		}
		screen.updateActionButtons();
	}

	static void toggleRenderThroughBlocks(WaypointListScreen screen) {
		ModConfig cfg = WaypointsClient.getConfig();
		boolean global = cfg != null && cfg.renderThroughWalls;
		boolean cur;
		if (screen.isBulkEditActive()) {
			List<Waypoint> selection = screen.currentBulkEditSelection();
			cur = !selection.isEmpty() && selection.stream().allMatch(waypoint ->
				waypoint.hasRenderThroughWallsOverride() ? Boolean.TRUE.equals(waypoint.getRenderThroughWallsOverride()) : global
			);
		} else {
			cur = screen.selected != null
				? (screen.selected.hasRenderThroughWallsOverride() ? Boolean.TRUE.equals(screen.selected.getRenderThroughWallsOverride()) : global)
				: getCurrentEditRenderThroughWallsEffective(screen);
		}
		boolean next = !cur;
		if (screen.isBulkEditActive()) {
			if (screen.isCurrentEditLocked()) {
				screen.updateActionButtons();
				return;
			}
			screen.pushUndoState();
			for (Waypoint waypoint : screen.currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (next == global) {
					waypoint.clearRenderThroughWallsOverride();
				} else {
					waypoint.setRenderThroughWallsOverride(next);
				}
			}
			WaypointsClient.saveWaypoints();
		} else if (screen.selected != null) {
			if (screen.isSelectedLockedIncludingContainers()) {
				screen.updateActionButtons();
				return;
			}
			screen.pushUndoState();
			if (next == global) {
				screen.selected.clearRenderThroughWallsOverride();
			} else {
				screen.selected.setRenderThroughWallsOverride(next);
			}
			WaypointsClient.saveWaypoints();
		}
		if (screen.selected == null) {
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d != null) {
				screen.createDraftStyleTouched = true;
				d.blockThroughWalls = next;
			}
		}
		screen.updateActionButtons();
	}

	static float getSelectedOutlineThickness(WaypointListScreen screen) {
		float global = WaypointsClient.getConfig().outlineThickness;
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor == null) {
			WaypointCreationStyle d = screen.createDraftStyle();
			return (d != null && d.outlineThickness != null && Float.isFinite(d.outlineThickness)) ? d.outlineThickness : global;
		}
		return anchor.hasOutlineThicknessOverride() ? anchor.getOutlineThicknessOverride() : global;
	}

	static void setSelectedOutlineThickness(WaypointListScreen screen, float value) {
		float global = WaypointsClient.getConfig().outlineThickness;
		if (screen.selected == null && !screen.isBulkEditActive()) {
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d != null) {
				screen.createDraftStyleTouched = true;
				d.outlineThickness = Math.abs(value - global) < 0.0001f ? null : value;
			}
			return;
		}
		if (screen.isBulkEditActive()) {
			if (screen.isCurrentEditLocked()) {
				screen.updateActionButtons();
				return;
			}
			screen.pushUndoStateForEditIfNeeded("outline-thickness");
			for (Waypoint waypoint : screen.currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (Math.abs(value - global) < 0.0001f) {
					waypoint.clearOutlineThicknessOverride();
				} else {
					waypoint.setOutlineThicknessOverride(value);
				}
			}
			WaypointsClient.saveWaypoints();
			return;
		}
		if (screen.isSelectedLockedIncludingContainers()) {
			screen.updateActionButtons();
			return;
		}
		screen.pushUndoStateForEditIfNeeded("outline-thickness");
		if (Math.abs(value - global) < 0.0001f) {
			screen.selected.clearOutlineThicknessOverride();
		} else {
			screen.selected.setOutlineThicknessOverride(value);
		}
		WaypointsClient.saveWaypoints();
	}

	static float getSelectedIconScale(WaypointListScreen screen) {
		float global = WaypointsClient.getConfig().iconScale;
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor == null) {
			WaypointCreationStyle d = screen.createDraftStyle();
			return (d != null && d.iconScale != null && Float.isFinite(d.iconScale)) ? d.iconScale : global;
		}
		return anchor.hasIconScaleOverride() ? anchor.getIconScaleOverride() : global;
	}

	static void setSelectedIconScale(WaypointListScreen screen, float value) {
		float global = WaypointsClient.getConfig().iconScale;
		if (screen.selected == null && !screen.isBulkEditActive()) {
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d != null) {
				screen.createDraftStyleTouched = true;
				d.iconScale = Math.abs(value - global) < 0.0001f ? null : value;
			}
			return;
		}
		if (screen.isBulkEditActive()) {
			if (screen.isCurrentEditLocked()) {
				screen.updateActionButtons();
				return;
			}
			screen.pushUndoStateForEditIfNeeded("icon-scale");
			for (Waypoint waypoint : screen.currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (Math.abs(value - global) < 0.0001f) {
					waypoint.clearIconScaleOverride();
				} else {
					waypoint.setIconScaleOverride(value);
				}
			}
			WaypointsClient.saveWaypoints();
			return;
		}
		if (screen.isSelectedLockedIncludingContainers()) {
			screen.updateActionButtons();
			return;
		}
		screen.pushUndoStateForEditIfNeeded("icon-scale");
		if (Math.abs(value - global) < 0.0001f) {
			screen.selected.clearIconScaleOverride();
		} else {
			screen.selected.setIconScaleOverride(value);
		}
		WaypointsClient.saveWaypoints();
	}
}







