package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointCreationStyle;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.LabelPresetColorService;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointLabelPresetService;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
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
		String name = draftWaypointName(screen.nameField != null ? screen.nameField.getValue() : null);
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

	private static String draftWaypointName(String typedName) {
		return typedName != null && !typedName.isBlank() ? typedName.trim() : "New Waypoint";
	}

	/** What the Stylist left on the temporary waypoint. A missing layout or globals means "follow the preset". */
	record StylistDraft(String name, boolean recolored, LabelComposition composition, LabelGlobals globals, boolean labelTouched) {
		static StylistDraft of(Waypoint waypoint, String typedName, int formRgb, LabelPreset sourcePreset) {
			LabelComposition composition = LabelCompositions.deepCopy(waypoint.getLabelComposition());
			LabelGlobals globals = LabelGlobals.copy(waypoint.getLabelGlobals());
			boolean touched = sourcePreset == null
				? composition != null || globals != null
				: (composition != null && !LabelCompositions.equals(composition, sourcePreset.composition))
					|| (globals != null && !LabelGlobals.equals(globals, sourcePreset.globals));
			// An untouched name keeps the field as typed, so an empty field stays empty.
			String name = draftWaypointName(typedName).equals(waypoint.getName()) ? typedName : waypoint.getName();
			return new StylistDraft(name, waypoint.getColor() != (formRgb & 0xFFFFFF), composition, globals, touched);
		}
	}

	static void copyDraftStylistWaypoint(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint == null) {
			return;
		}
		LabelPreset sourcePreset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
		String typedName = screen.nameField != null ? screen.nameField.getValue() : null;
		StylistDraft draft = StylistDraft.of(waypoint, typedName, screen.currentColorRgb, sourcePreset);
		if (screen.nameField != null && !java.util.Objects.equals(draft.name(), typedName)) {
			screen.nameField.setValue(draft.name() != null ? draft.name() : "");
		}
		if (draft.recolored()) {
			WaypointListColorPickerController.setCurrentHsv(screen, waypoint.getHueDeg(), waypoint.getSaturation(), waypoint.getValue(), false);
			WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
		}
		screen.createDraftComposition = draft.composition();
		screen.createDraftGlobals = draft.globals();
		screen.createDraftLabelTouched = draft.labelTouched();
		WaypointCreationStyle d = screen.createDraftStyle();
		if (d != null) {
			d.labelType = Waypoint.LabelType.STYLIST;
			d.displayMode = waypoint.getDisplayMode();
			IconElement icon = screen.createDraftComposition != null ? screen.createDraftComposition.icon : null;
			if (icon != null && icon.iconId != null && !icon.iconId.isBlank()) {
				d.iconId = icon.iconId;
			}
			d.presetId = waypoint.getSourcePresetId();
		}
		screen.createDraftStyleTouched = true;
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
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d != null) {
				d.presetId = preset.id;
				WaypointLabelPresetService.applyPresetBlockPropertiesToDraft(d, preset);
				int rgb = LabelPresetColorService.assignmentRgb(
					preset,
					() -> WaypointsClient.pickNewWaypointColor(Waypoint.Type.NORMAL)
				);
				float[] hsv = ColorUtil.rgbToHsv(rgb);
				WaypointListColorPickerController.setCurrentHsv(screen, hsv[0], hsv[1], hsv[2], false);
				screen.createDraftComposition = null;
				screen.createDraftGlobals = null;
				screen.createDraftLabelTouched = false;
				screen.createDraftStyleTouched = true;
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
			LabelPresetColorService.applyToExistingWaypoint(waypoint, preset);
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







