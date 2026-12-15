package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointCreationStyle;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIconDropdownService;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class WaypointListLabelStyleActions {
	private WaypointListLabelStyleActions() {
	}

	static void setEditLabelType(WaypointListScreen screen, Waypoint.LabelType type) {
		Waypoint.LabelType next = (type != null && type != Waypoint.LabelType.NONE) ? type : Waypoint.LabelType.INITIAL;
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
				waypoint.setLabelType(next);
				if (next == Waypoint.LabelType.ICON) {
					waypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
					String currentIconId = waypoint.getIconId();
					if (waypoint.getType() == Waypoint.Type.CLUMP) {
						ClumpIconChoice choice = screen.mostCommonBlockIconForClump(waypoint.getId(), currentIconId);
						if (choice != null && WaypointListRules.isDefaultIconId(currentIconId)) {
							waypoint.setIconId(choice.iconId);
						}
						WaypointsClient.waypointManager.syncClumpMembersAppearance(waypoint.getId(), waypoint.getColor(), waypoint.getIconId());
					} else if (WaypointListRules.isDefaultIconId(currentIconId)) {
						String worldIconId = screen.iconIdForWorldBlock(waypoint.getPosition());
						if (worldIconId != null && !worldIconId.isBlank()) {
							waypoint.setIconId(worldIconId);
						}
					}
				}
			}
			screen.markDirty();
		} else if (screen.selected != null) {
			if (screen.isSelectedLockedIncludingContainers()) {
				screen.updateActionButtons();
				return;
			}
			if (screen.selected.getLabelType() != next) {
				screen.pushUndoState();
			}
			screen.selected.setLabelType(next);
			// 0.0.6+: Icon labels are always "block icon" (no per-waypoint mode toggle).
			if (next == Waypoint.LabelType.ICON) {
				screen.selected.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
				String currentIconId = screen.selected.getIconId();
				if (screen.selected.getType() == Waypoint.Type.CLUMP) {
					ClumpIconChoice choice = screen.mostCommonBlockIconForClump(screen.selected.getId(), currentIconId);
					if (choice != null && WaypointListRules.isDefaultIconId(currentIconId)) {
						screen.selected.setIconId(choice.iconId);
						WaypointsClient.waypointManager.syncClumpMembersAppearance(screen.selected.getId(), screen.selected.getColor(), screen.selected.getIconId());
					}
				} else if (WaypointListRules.isDefaultIconId(currentIconId)) {
					String worldIconId = screen.iconIdForWorldBlock(screen.selected.getPosition());
					if (worldIconId != null && !worldIconId.isBlank()) {
						screen.selected.setIconId(worldIconId);
					}
				}
			}
			screen.markDirty();
		} else {
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d != null) {
				d.labelType = next;
			}
			if (next == Waypoint.LabelType.ICON && WaypointListRules.isDefaultIconId(screen.getCurrentEditIconId())) {
				BlockPos pos = screen.readPosFromFields();
				if (pos == null && screen.minecraftClient() != null && screen.minecraftClient().player != null) {
					pos = WaypointsClient.standingWaypointPos(screen.minecraftClient().player);
				}
				if (d != null) {
					String worldIconId = screen.iconIdForWorldBlock(pos);
					d.iconId = worldIconId != null && !worldIconId.isBlank() ? worldIconId : WaypointListScreen.DEFAULT_BLOCK_ICON_ID;
				}
			}
		}
		screen.updateActionButtons();
	}

	static void setQuickBlockIconId(WaypointListScreen screen, String iconId) {
		if (WaypointListIconDropdownState.isMultipleBlocksDropdownId(iconId)) {
			screen.updateActionButtons();
			return;
		}
		String id = iconId != null && !iconId.isBlank() && !WaypointListIconDropdownState.isDefaultBlockDropdownId(iconId) ? iconId : WaypointListScreen.DEFAULT_BLOCK_ICON_ID;
		if (screen.selected == null && !screen.isBulkEditActive()) {
			LabelComposition draft = WaypointListStyleEditingController.createDraftComposition(screen);
			if (draft != null) {
				draft.icon.source = IconElement.Source.BLOCK;
				draft.icon.iconId = id;
				WaypointCreationStyle d = screen.createDraftStyle();
				if (d != null) {
					d.iconId = id;
					d.labelType = Waypoint.LabelType.STYLIST;
				}
				screen.createDraftLabelTouched = true;
				screen.createDraftStyleTouched = true;
				screen.updateActionButtons();
			}
			return;
		}
		List<Waypoint> targets = WaypointListStyleEditingController.currentEditableStyleTargets(screen);
		if (targets.isEmpty()) {
			return;
		}
		screen.pushUndoStateForEditIfNeeded("bulk-label-block-icon");
		for (Waypoint waypoint : targets) {
			Waypoint target = WaypointListLabelStyleActions.ensureWaypointCustomStyleSnapshot(screen, waypoint);
			IconElement icon = WaypointListLabelStyleActions.ensureWaypointCustomIconElement(screen, target);
			if (icon == null) {
				continue;
			}
			icon.source = IconElement.Source.BLOCK;
			if (WaypointListRules.isDefaultIconId(id)) {
				String resolved = target != null ? screen.iconIdForWorldBlock(target.getPosition()) : null;
				icon.iconId = WaypointListScreen.DEFAULT_BLOCK_ICON_ID;
				if (resolved != null && !resolved.isBlank()) {
					target.setIconId(resolved);
					target.clearPendingBlockIconResolution();
				} else {
					target.setPendingBlockIconResolution(true);
				}
			} else {
				icon.iconId = id;
				target.setIconId(id);
				target.clearPendingBlockIconResolution();
			}
		}
		WaypointListLabelStyleActions.saveWaypointCustomStyleChange(screen);
	}

	static void setQuickCustomIconFile(WaypointListScreen screen, String filename) {
		if (WaypointListIconDropdownState.isMultipleCustomIconsDropdownId(filename)) {
			screen.updateActionButtons();
			return;
		}
		String name = filename != null ? filename.trim() : "";
		if (screen.selected == null && !screen.isBulkEditActive()) {
			LabelComposition draft = WaypointListStyleEditingController.createDraftComposition(screen);
			if (draft != null) {
				draft.icon.source = IconElement.Source.CUSTOM;
				draft.icon.customIconFile = name;
				WaypointCreationStyle d = screen.createDraftStyle();
				if (d != null) {
					d.labelType = Waypoint.LabelType.STYLIST;
				}
				screen.createDraftLabelTouched = true;
				screen.createDraftStyleTouched = true;
				screen.updateActionButtons();
			}
			return;
		}
		List<Waypoint> targets = WaypointListStyleEditingController.currentEditableStyleTargets(screen);
		if (targets.isEmpty()) {
			return;
		}
		screen.pushUndoStateForEditIfNeeded("bulk-label-custom-icon");
		for (Waypoint waypoint : targets) {
			Waypoint target = WaypointListLabelStyleActions.ensureWaypointCustomStyleSnapshot(screen, waypoint);
			IconElement icon = WaypointListLabelStyleActions.ensureWaypointCustomIconElement(screen, target);
			if (icon == null) {
				continue;
			}
			icon.source = IconElement.Source.CUSTOM;
			icon.customIconFile = name;
		}
		WaypointListLabelStyleActions.saveWaypointCustomStyleChange(screen);
	}

	static Waypoint ensureWaypointCustomStyleSnapshot(WaypointListScreen screen) {
		Waypoint waypoint = WaypointListStyleEditingController.singleEditableStyleTarget(screen);
		return ensureWaypointCustomStyleSnapshot(screen, waypoint);
	}

	static Waypoint ensureWaypointCustomStyleSnapshot(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint == null) return null;
		ensureWaypointSourcePresetId(screen, waypoint);
		if (!waypoint.hasLabelComposition()) {
			waypoint.setLabelComposition(LabelCompositions.deepCopy(WaypointListStyleEditingController.effectiveStyleComposition(waypoint)));
		}
		if (!waypoint.hasLabelGlobals()) {
			waypoint.setLabelGlobals(LabelGlobals.copy(WaypointListStyleEditingController.effectiveStyleGlobals(waypoint)));
		}
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		return waypoint;
	}

	static void ensureWaypointSourcePresetId(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint == null || waypoint.hasSourcePresetId()) return;
		if (waypoint.getType() == Waypoint.Type.FOLDER || waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || WaypointsClient.isAutoPickWaypoint(waypoint)) return;
		String id = WaypointListStyleEditingController.effectiveSourcePresetId(screen, waypoint);
		if (id != null) {
			waypoint.setSourcePresetId(id);
		}
	}

	static IconElement ensureWaypointCustomIconElement(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint == null) return null;
		ensureWaypointSourcePresetId(screen, waypoint);
		LabelComposition comp = waypoint.getLabelComposition();
		if (comp == null) {
			waypoint.setLabelComposition(LabelCompositions.deepCopy(WaypointListStyleEditingController.effectiveStyleComposition(waypoint)));
			comp = waypoint.getLabelComposition();
		}
		if (comp == null) return null;
		if (comp.icon == null) {
			comp.icon = new IconElement();
		}
		comp.icon.visible = true;
		return comp.icon;
	}

	static void saveWaypointCustomStyleChange(WaypointListScreen screen) {
		screen.markDirty();
		WaypointsClient.saveWaypoints();
		WaypointOverlayLabelRenderer.clearSpriteCache();
		screen.updateActionButtons();
	}

	static void setQuickIconSource(WaypointListScreen screen, IconElement.Source source) {
		IconElement.Source next = source != null ? source : IconElement.Source.FIRST_LETTER;
		if (screen.selected == null && !screen.isBulkEditActive()) {
			LabelComposition draft = WaypointListStyleEditingController.createDraftComposition(screen);
			if (draft == null) return;
			IconElement.Source previous = draft.icon.source != null ? draft.icon.source : IconElement.Source.FIRST_LETTER;
			draft.icon.source = next;
			draft.icon.iconId = WaypointIconDropdownService.iconIdAfterSourceChange(
				previous,
				next,
				draft.icon.iconId,
				WaypointListScreen.DEFAULT_BLOCK_ICON_ID,
				WaypointListRules::isDefaultIconId
			);
			WaypointCreationStyle d = screen.createDraftStyle();
			if (d != null) {
				d.labelType = Waypoint.LabelType.STYLIST;
				d.iconId = draft.icon.iconId != null && !draft.icon.iconId.isBlank() ? draft.icon.iconId : WaypointListScreen.DEFAULT_ICON_ID;
			}
			screen.createDraftLabelTouched = true;
			screen.createDraftStyleTouched = true;
			screen.updateActionButtons();
			return;
		}
		List<Waypoint> targets = WaypointListStyleEditingController.currentEditableStyleTargets(screen);
		if (targets.isEmpty()) return;
		screen.pushUndoStateForEditIfNeeded("bulk-label-icon-source");
		for (Waypoint waypoint : targets) {
			Waypoint target = ensureWaypointCustomStyleSnapshot(screen, waypoint);
			IconElement icon = ensureWaypointCustomIconElement(screen, target);
			if (icon == null) continue;
			IconElement.Source previous = icon.source != null ? icon.source : IconElement.Source.FIRST_LETTER;
			icon.source = next;
			icon.iconId = WaypointIconDropdownService.iconIdAfterSourceChange(
				previous,
				next,
				icon.iconId,
				WaypointListScreen.DEFAULT_BLOCK_ICON_ID,
				WaypointListRules::isDefaultIconId
			);
		}
		saveWaypointCustomStyleChange(screen);
	}

	static void openQuickIconValuePicker(WaypointListScreen screen) {
		if (screen.minecraftClient() == null) return;
		if (screen.selected == null && !screen.isBulkEditActive()) {
			LabelComposition draft = WaypointListStyleEditingController.createDraftComposition(screen);
			IconElement icon = draft != null ? draft.icon : null;
			if (icon == null) return;
			if (icon.source == IconElement.Source.BLOCK) {
				String current = icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : WaypointListIconDropdownState.currentBlockIconId(screen);
				if (current == null || current.isBlank()) {
					current = WaypointListScreen.DEFAULT_BLOCK_ICON_ID;
				}
				screen.resumeCreateMode = true;
				ScreenPopupHost.open(screen, new IconPickerScreen(screen, id -> WaypointListLabelStyleActions.setQuickBlockIconId(screen, id), true, current, null));
			} else if (icon.source == IconElement.Source.CUSTOM) {
				String current = icon.customIconFile != null ? icon.customIconFile : "";
				screen.resumeCreateMode = true;
				ScreenPopupHost.open(screen, new CustomIconPickerScreen(screen, name -> {
					LabelComposition nextDraft = WaypointListStyleEditingController.createDraftComposition(screen);
					if (nextDraft == null || nextDraft.icon == null) return;
					nextDraft.icon.source = IconElement.Source.CUSTOM;
					nextDraft.icon.customIconFile = name != null ? name : "";
					screen.createDraftLabelTouched = true;
					screen.createDraftStyleTouched = true;
					screen.updateActionButtons();
				}, current));
			}
			return;
		}
		Waypoint waypoint = ensureWaypointCustomStyleSnapshot(screen);
		IconElement icon = ensureWaypointCustomIconElement(screen, waypoint);
		if (waypoint == null || icon == null) return;
		String returnId = waypoint.getId();
		if (icon.source == IconElement.Source.BLOCK) {
			String current = icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : screen.iconIdForWorldBlock(waypoint.getPosition());
			screen.resumeSelectedId = returnId;
			ScreenPopupHost.open(screen, new IconPickerScreen(screen, id -> {
				screen.resumeSelectedId = returnId;
				WaypointListLabelStyleActions.setQuickBlockIconId(screen, id);
			}, false, current, returnId));
		} else if (icon.source == IconElement.Source.CUSTOM) {
			String current = WaypointListIconDropdownState.currentCustomIconPreviewFile(screen);
			screen.resumeSelectedId = returnId;
			ScreenPopupHost.open(screen, new CustomIconPickerScreen(screen, name -> {
				screen.resumeSelectedId = returnId;
				WaypointListLabelStyleActions.setQuickCustomIconFile(screen, name);
			}, current));
		}
	}

	static Component quickIconValueLabel(WaypointListScreen screen) {
		Waypoint waypoint = WaypointListStyleEditingController.singleDisplayedStyleTarget(screen);
		IconElement icon = waypoint != null ? WaypointListStyleEditingController.effectiveIconElement(waypoint) : null;
		if (icon == null && screen.selected == null) {
			LabelComposition draft = WaypointListStyleEditingController.createDraftComposition(screen);
			icon = draft != null ? draft.icon : null;
		}
		if (icon == null) {
			LabelPreset preset = WaypointListStyleEditingController.currentSourcePreset(screen);
			icon = preset != null && preset.composition != null ? preset.composition.icon : null;
		}
		String initial = waypoint != null ? WaypointListRules.initialFor(waypoint) : "W";
		return WaypointListDisplayText.quickIconValueLabel(icon, initial, WaypointListScreen.DEFAULT_ICON_ID);
	}

	static void openWaypointLabelCustomize(WaypointListScreen screen) {
		if (screen.minecraftClient() == null) return;
		if (screen.selected == null && !screen.isBulkEditActive()) {
			Waypoint draftWaypoint = WaypointListStylistPresetActions.createDraftStylistWaypoint(screen);
			ScreenPopupHost.open(screen, SettingsScreen.waypointLabelStylist(screen, draftWaypoint, () -> {
				WaypointListStylistPresetActions.copyDraftStylistWaypoint(screen, draftWaypoint);
				screen.updateActionButtons();
				screen.rebuildList();
			}));
			return;
		}
		Waypoint waypoint = ensureWaypointCustomStyleSnapshot(screen);
		if (waypoint == null) return;
		saveWaypointCustomStyleChange(screen);
		ScreenPopupHost.open(screen, SettingsScreen.waypointLabelStylist(screen, waypoint, () -> {
			screen.markDirty();
			screen.updateActionButtons();
			screen.rebuildList();
		}));
	}

	static void toggleIcon(WaypointListScreen screen) {
		if (screen.getCurrentEditLabelType() != Waypoint.LabelType.ICON) {
			return;
		}
		if (screen.minecraftClient() == null) {
			return;
		}
		Waypoint anchor = screen.currentEditAnchor();
		ScreenPopupHost.open(screen, new IconPickerScreen(
			screen,
			iconId -> setEditIconId(screen, iconId),
			anchor == null,
			screen.getCurrentEditIconId(),
			anchor != null ? anchor.getId() : null
		));
	}

	private static void setEditIconId(WaypointListScreen screen, String iconId) {
		if (iconId == null || iconId.isBlank()) {
			return;
		}
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && screen.currentBulkEditCollection() != null) {
			if (screen.isCurrentEditLocked()) {
				return;
			}
			screen.pushUndoStateForEditIfNeeded("icon");
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null) {
					continue;
				}
				waypoint.setIconId(iconId);
				if (waypoint.getType() == Waypoint.Type.CLUMP) {
					WaypointsClient.waypointManager.syncClumpMembersAppearance(waypoint.getId(), waypoint.getColor(), waypoint.getIconId());
				}
			}
			screen.markDirty();
		} else if (screen.selected != null) {
			if (screen.isSelectedLockedIncludingContainers()) {
				return;
			}
			screen.pushUndoStateForEditIfNeeded("icon");
			screen.selected.setIconId(iconId);
			if (screen.selected.getType() == Waypoint.Type.CLUMP) {
				WaypointsClient.waypointManager.syncClumpMembersAppearance(screen.selected.getId(), screen.selected.getColor(), screen.selected.getIconId());
			}
			screen.markDirty();
		} else {
			WaypointCreationStyle defaults = screen.createDraftStyle();
			if (defaults != null) {
				defaults.iconId = iconId;
			}
		}
		screen.updateActionButtons();
	}
}







