package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.LabelPresetColorService;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointLabelPresetService;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

final class WaypointListStylistPresetActions {
	private WaypointListStylistPresetActions() {
	}

	static Waypoint createDraftStylistWaypoint(WaypointListScreen screen) {
		BlockPos pos = screen.readPosFromFields();
		Minecraft client = screen.client();
		if (pos == null && client != null && client.player != null) {
			pos = WaypointsClient.standingWaypointPos(client.player);
		}
		if (pos == null) {
			pos = BlockPos.ZERO;
		}
		String name = screen.nameField != null && screen.nameField.getValue() != null && !screen.nameField.getValue().isBlank()
			? screen.nameField.getValue().trim()
			: "New Waypoint";
		Waypoint waypoint = new Waypoint("create-draft", pos, name, screen.currentColorRgb, WaypointListIconDropdownState.currentBlockIconId(screen), false, Waypoint.Type.NORMAL);
		waypoint.setColorHsv(screen.currentHueDeg, screen.currentSaturation, screen.currentValue);
		waypoint.setDisplayMode(screen.getCurrentEditDisplayMode());
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		LabelPreset preset = WaypointListStyleEditingController.currentSourcePreset(screen);
		if (preset != null) {
			waypoint.setSourcePresetId(preset.id);
		}
		if (WaypointListStyleEditingController.createDraftLabelDiffersFromPreset(screen, preset)) {
			if (screen.createDraftComposition != null) {
				waypoint.setLabelComposition(LabelCompositions.deepCopy(screen.createDraftComposition));
			}
			if (screen.createDraftGlobals != null) {
				waypoint.setLabelGlobals(LabelGlobals.copy(screen.createDraftGlobals));
			}
		}
		return waypoint;
	}

	static void copyDraftStylistWaypoint(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint == null) {
			return;
		}
		if (waypoint.getLabelComposition() != null) {
			screen.createDraftComposition = LabelCompositions.deepCopy(waypoint.getLabelComposition());
		}
		if (waypoint.getLabelGlobals() != null) {
			screen.createDraftGlobals = LabelGlobals.copy(waypoint.getLabelGlobals());
		}
		LabelPreset sourcePreset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
		if (sourcePreset == null) {
			screen.createDraftLabelTouched = screen.createDraftComposition != null || screen.createDraftGlobals != null;
		} else {
			screen.createDraftLabelTouched = (screen.createDraftComposition != null && !LabelCompositions.equals(screen.createDraftComposition, sourcePreset.composition))
				|| (screen.createDraftGlobals != null && !LabelGlobals.equals(screen.createDraftGlobals, sourcePreset.globals));
		}
		ModConfig.TypeDefaults d = screen.createDraftDefaults();
		if (d != null) {
			d.labelType = Waypoint.LabelType.STYLIST;
			d.displayMode = waypoint.getDisplayMode();
			IconElement icon = screen.createDraftComposition != null ? screen.createDraftComposition.icon : null;
			if (icon != null && icon.iconId != null && !icon.iconId.isBlank()) {
				d.iconId = icon.iconId;
			}
			d.defaultLabelPresetId = waypoint.getSourcePresetId();
		}
		screen.createDraftTouched = true;
	}

	static void applyPresetToCurrentSelection(WaypointListScreen screen, LabelPreset preset) {
		if (preset == null || preset.composition == null) return;
		List<Waypoint> targets = new ArrayList<>();
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && screen.currentBulkEditCollection() != null) {
			if (screen.isCurrentEditLocked()) {
				screen.updateActionButtons();
				return;
			}
			targets.addAll(bulkSelection);
		} else if (screen.selected != null) {
			if (screen.isSelectedLockedIncludingContainers()) {
				screen.updateActionButtons();
				return;
			}
			targets.add(screen.selected);
		}
		if (screen.selected == null && (bulkSelection == null || bulkSelection.isEmpty())) {
			ModConfig.TypeDefaults d = screen.createDraftDefaults();
			if (d != null) {
				d.defaultLabelPresetId = preset.id;
				WaypointLabelPresetService.applyPresetBlockPropertiesToDefaults(d, preset);
				int rgb = LabelPresetColorService.assignmentRgb(
					preset,
					() -> WaypointsClient.pickNewWaypointColor(Waypoint.Type.NORMAL)
				);
				float[] hsv = ColorUtil.rgbToHsv(rgb);
				WaypointListColorPickerController.setCurrentHsv(screen, hsv[0], hsv[1], hsv[2], false);
				screen.createDraftComposition = null;
				screen.createDraftGlobals = null;
				screen.createDraftLabelTouched = false;
				screen.createDraftTouched = true;
			}
			screen.updateActionButtons();
			return;
		}
		if (targets.isEmpty()) return;
		screen.pushUndoState();
		for (Waypoint waypoint : targets) {
			if (waypoint == null) continue;
			if (waypoint.getType() == Waypoint.Type.FOLDER || waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || WaypointsClient.isAutoPickWaypoint(waypoint)) {
				waypoint.clearSourcePresetId();
				continue;
			}
			waypoint.setSourcePresetId(preset.id);
			LabelPresetColorService.applyToWaypoint(
				waypoint,
				preset,
				() -> WaypointsClient.pickNewWaypointColor(waypoint.getType())
			);
			waypoint.setLabelComposition(LabelCompositions.deepCopy(preset.composition));
			waypoint.clearLabelGlobals();
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
			WaypointLabelPresetService.applyPresetBlockProperties(waypoint, preset);
			waypoint.setDisplayMode(preset.blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY);
		}
		screen.markDirty();
		WaypointsClient.saveWaypoints();
		screen.updateActionButtons();
	}

	static Waypoint representativeStyleTarget(WaypointListScreen screen) {
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && screen.currentBulkEditCollection() != null) {
			return bulkSelection.get(0);
		}
		return screen.selected;
	}
}







