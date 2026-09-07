package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.LabelPresetColorService;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointColors;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.sharing.SharedFolderDraftService;
import com.wwaypoints.client.sharing.SharingAuthService;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.sharing.PartyNewWaypointPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.function.Consumer;

final class WaypointListCreateActions {
	private static final int DEFAULT_FOLDER_PALETTE_INDEX = 4;

	private WaypointListCreateActions() {
	}

	static void createFolderFromContext(
		WaypointManager manager,
		String folderName,
		String parentFolderId,
		Consumer<String> showStatusToast,
		Runnable pushUndoState,
		Runnable applySearchFilter,
		Runnable rebuildList,
		Consumer<Waypoint> selectWaypoint
	) {
		Waypoint parent = parentFolderId != null ? manager.getById(parentFolderId) : null;
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canCreateIn(parent);
		if (!permission.allowed()) {
			showStatusToast.accept(permission.reason());
			return;
		}
		pushUndoState.run();
		int folderRgb = WaypointColors.presetRgb(true, DEFAULT_FOLDER_PALETTE_INDEX);
		float[] folderHsv = ColorUtil.rgbToHsv(folderRgb);
		String name = folderName != null && !folderName.isBlank() ? folderName.trim() : "New Folder";
		Waypoint folder = manager.createEmptyFolder(name, folderRgb);
		folder.setColorHsv(folderHsv[0], folderHsv[1], folderHsv[2]);
		if (parentFolderId != null) {
			if (parent == null || !manager.addMemberToFolder(parent, folder)) {
				manager.removeWaypoint(folder);
				return;
			}
		}
		WaypointsClient.saveWaypoints();
		applySearchFilter.run();
		rebuildList.run();
		selectWaypoint.accept(folder);
	}

	static void createEmptyGroup(WaypointListScreen screen) {
		if (screen == null) {
			return;
		}
		if (!requireEditableCreationScope(screen)) return;
		Minecraft minecraft = screen.minecraftClient();
		BlockPos pos = minecraft != null && minecraft.player != null
			? WaypointsClient.standingWaypointPos(minecraft.player)
			: BlockPos.ZERO;
		screen.pushUndoState();
		Waypoint group = WaypointsClient.waypointManager.createEmptyGroup("New Group", pos, 0xAAAAAA);
		WaypointMultiActionService.applyGroupDefaults(
			group,
			WaypointsClient.getConfig(),
			screen::applyDefaultLabelPreset
		);
		screen.maybeAddWaypointToActiveScope(group);
		WaypointsClient.saveWaypoints();
		screen.applySearchFilter();
		screen.rebuildList();
		screen.selectWaypoint(group);
	}

	static void createEmptySharedFolder(WaypointListScreen screen) {
		if (screen == null) return;
		SharingAuthService.Snapshot account = SharingAuthService.get().snapshot();
		if (!SharedFolderDraftService.canCreate(account)) {
			screen.showStatusToast("Connect Patreon in Sharing settings before creating a shared folder.");
			return;
		}
		screen.pushUndoState();
		int folderRgb = SharedFolderDraftService.defaultColor();
		float[] folderHsv = ColorUtil.rgbToHsv(folderRgb);
		Waypoint folder = WaypointsClient.waypointManager.createEmptyFolder("Shared Folder", folderRgb);
		folder.setColorHsv(folderHsv[0], folderHsv[1], folderHsv[2]);
		SharedFolderDraftService.mark(folder);
		WaypointsClient.saveWaypoints();
		screen.applySearchFilter();
		screen.rebuildList();
		screen.selectWaypoint(folder);
	}

	static void applyCommonTypeDefaultOverrides(Waypoint waypoint, ModConfig.TypeDefaults defaults, ModConfig config) {
		if (waypoint == null || defaults == null) {
			return;
		}
		if (defaults.outlineOpacityPercent >= 0) waypoint.setOutlineOpacityPercentOverride(defaults.outlineOpacityPercent);
		if (defaults.fillOpacityPercent >= 0) waypoint.setFillOpacityPercentOverride(defaults.fillOpacityPercent);
		if (defaults.outlineThickness != null && Float.isFinite(defaults.outlineThickness)) waypoint.setOutlineThicknessOverride(defaults.outlineThickness);
		if (config != null && defaults.blockThroughWalls != config.renderThroughWalls) waypoint.setRenderThroughWallsOverride(defaults.blockThroughWalls);
	}

	static void applyLabelFadeRangeDefaultOverride(Waypoint waypoint, ModConfig.TypeDefaults defaults, float defaultStart, float defaultEnd) {
		if (waypoint == null || defaults == null || defaults.labelFadeStartBlocks == null || defaults.labelFadeEndBlocks == null) {
			return;
		}
		if (!Float.isFinite(defaults.labelFadeStartBlocks) || !Float.isFinite(defaults.labelFadeEndBlocks)) {
			return;
		}
		float start = Math.max(0.0f, defaults.labelFadeStartBlocks);
		float end = Math.max(0.0f, defaults.labelFadeEndBlocks);
		if (start < end) {
			float tmp = start;
			start = end;
			end = tmp;
		}
		boolean matchesDefault = Math.abs(start - defaultStart) < 0.05f && Math.abs(end - defaultEnd) < 0.05f;
		if (!matchesDefault) {
			waypoint.setLabelFadeRangeOverride(start, end);
		}
	}

	static void createWaypoint(WaypointListScreen screen) {
		if (!requireEditableCreationScope(screen)) return;
		ModConfig cfg = WaypointsClient.getConfig();
		boolean usingDraft = screen.createDraftDefaults != null;
		ModConfig.TypeDefaults d = usingDraft ? screen.createDraftDefaults : WaypointTypeDefaultsUtil.copyDefaults(screen.quickDefaultsForType(Waypoint.Type.NORMAL));
		BlockPos pos = screen.readPosFromFields();
		if (pos == null) {
			return;
		}
		boolean dynamicY = WaypointListCoordinateFields.isDynamicYValue(screen.yField);
		double dynamicYOffset = dynamicY ? WaypointListCoordinateFields.dynamicYOffset(screen.yField) : 0.0;

		Waypoint existing = WaypointsClient.waypointManager.getWaypointAt(pos);
		if (existing != null) {
			screen.selectWaypoint(existing);
			return;
		}

		screen.pushUndoState();
		Waypoint absorbed = dynamicY ? null : WaypointsClient.waypointManager.tryAbsorbIntoAdjacentOpenClump(pos, screen.nameField.getValue() != null ? screen.nameField.getValue().trim() : "");
		if (absorbed != null) {
			WaypointsClient.saveWaypoints();
			screen.closeAfterCreate();
			return;
		}

		String name = screen.nameField.getValue() != null ? screen.nameField.getValue().trim() : "";
		Waypoint.DisplayMode dm = d != null && d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.BOTH;
		boolean overrideLabelStylist = d != null && d.overrideLabelStylist;
		boolean allowLabelOverrides = usingDraft || overrideLabelStylist;
		Waypoint.LabelType lt = usingDraft
			? (d != null ? WaypointListRules.normalizeLabelType(d.labelType) : Waypoint.LabelType.INITIAL)
			: ((!overrideLabelStylist && cfg != null) ? WaypointListRules.normalizeLabelType(cfg.defaultLabelType) : (d != null ? WaypointListRules.normalizeLabelType(d.labelType) : Waypoint.LabelType.INITIAL));
		String iconId = d != null ? d.iconId : WaypointListScreen.DEFAULT_ICON_ID;
		if (lt == Waypoint.LabelType.ICON && WaypointListRules.isDefaultIconId(iconId)) {
			String worldIconId = screen.iconIdForWorldBlock(pos);
			iconId = worldIconId != null && !worldIconId.isBlank() ? worldIconId : WaypointListScreen.DEFAULT_BLOCK_ICON_ID;
		}
		Waypoint created = WaypointsClient.waypointManager.createWaypoint(pos, name, screen.currentColorRgb, iconId, false, Waypoint.Type.NORMAL);
		created.setDynamicY(dynamicY);
		created.setDynamicYOffset(dynamicYOffset);
		created.setColorHsv(screen.currentHueDeg, screen.currentSaturation, screen.currentValue);
		created.setDisplayMode(dm);
		created.setLabelType(lt);
		if (lt == Waypoint.LabelType.ICON) {
			created.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		}
		if (d != null) {
			screen.applyDefaultLabelPreset(created, d);
			LabelPreset preset = created.hasSourcePresetId() ? LabelPresetStore.findById(created.getSourcePresetId()) : WaypointListStyleEditingController.currentSourcePreset(screen);
			if (WaypointListStyleEditingController.createDraftLabelDiffersFromPreset(screen, preset)) {
				if (screen.createDraftComposition != null) {
					created.setLabelComposition(LabelCompositions.deepCopy(screen.createDraftComposition));
				}
				created.setLabelGlobals(screen.createDraftGlobals != null ? LabelGlobals.copy(screen.createDraftGlobals) : null);
				created.setLabelType(Waypoint.LabelType.STYLIST);
				IconElement icon = screen.createDraftComposition != null ? screen.createDraftComposition.icon : null;
				if (icon != null && icon.iconId != null && !icon.iconId.isBlank() && !WaypointListRules.isDefaultIconId(icon.iconId)) {
					created.setIconId(icon.iconId);
				}
			}
			applyCommonTypeDefaultOverrides(created, d, cfg);
			created.setDisplayMode(dm);
		}
		screen.maybeAddWaypointToActiveScope(created);
		PartyNewWaypointPlacement.placeCurrent(WaypointsClient.waypointManager, cfg, created);
		screen.maybeExitDeathsFolderAfterWaypointCreated(created);
		screen.maybeNavigateToContainerAfterWaypointCreated(created);

		WaypointsClient.saveWaypoints();
		screen.closeAfterCreate();
	}

	static void enterCreateMode(WaypointListScreen screen, boolean fillFromPlayer) {
		screen.clearMultiSelection();
		WaypointListSelectionController.setPassiveSelectedId(screen, null);
		screen.selected = null;
		screen.selectedSnapshot = null;
		screen.dirty = false;
		screen.createDraftTouched = false;
		screen.editUndoCaptured = false;
		screen.nameField.setValue("");

		screen.createDraftDefaults = WaypointTypeDefaultsUtil.copyDefaults(screen.quickDefaultsForType(Waypoint.Type.NORMAL));
		screen.createDraftComposition = null;
		screen.createDraftLabelTouched = false;
		screen.createDraftGlobals = null;
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null && screen.createDraftDefaults != null && !screen.createDraftDefaults.overrideLabelStylist) {
			Waypoint.LabelType lt = (cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE) ? cfg.defaultLabelType : Waypoint.LabelType.INITIAL;
			screen.createDraftDefaults.labelType = lt;
			screen.createDraftDefaults.showDistance = cfg.showDistance;
			screen.createDraftDefaults.iconScale = null;
		}

		ModConfig.TypeDefaults d = screen.createDraftDefaults;
		LabelPreset preset = d != null && d.defaultLabelPresetId != null
			? LabelPresetStore.findById(d.defaultLabelPresetId)
			: null;
		int rgb = LabelPresetColorService.assignmentRgb(
			preset,
			() -> WaypointsClient.pickNewWaypointColor(Waypoint.Type.NORMAL)
		);
		float[] hsv = ColorUtil.rgbToHsv(rgb);
		WaypointListColorPickerController.setCurrentHsv(screen, hsv[0], hsv[1], hsv[2], false);
		screen.clearCreateCoordHints();
		screen.suppressFieldUpdates = true;
		screen.xField.setValue("");
		screen.yField.setValue("");
		screen.zField.setValue("");
		screen.suppressFieldUpdates = false;

		if (fillFromPlayer && screen.minecraftClient() != null && screen.minecraftClient().player != null) {
			BlockPos pos = WaypointsClient.standingWaypointPos(screen.minecraftClient().player);
			screen.applyCreateCoordHints(pos);
		}

		screen.updateActionButtons();
	}

	static void enterCreateModeAt(WaypointListScreen screen, BlockPos pos) {
		screen.enterCreateMode(false);
		if (pos == null) {
			return;
		}
		screen.applyCreateCoordHints(pos);
	}

	static void enterCreateModeFromPreset(WaypointListScreen screen, WaypointCreatePreset preset) {
		screen.enterCreateMode(false);
		if (preset == null) {
			return;
		}
		screen.suppressFieldUpdates = true;
		screen.nameField.setValue(preset.name != null ? preset.name : "");
		screen.xField.setValue(Integer.toString(preset.x));
		screen.zField.setValue(Integer.toString(preset.z));
		if (preset.yAsHint) {
			screen.yField.setValue("");
			if (screen.minecraftClient() != null && screen.minecraftClient().player != null) {
				screen.applyCreateCoordHints(WaypointsClient.standingWaypointPos(screen.minecraftClient().player));
			} else {
				screen.applyCreateCoordHints(new BlockPos(preset.x, 64, preset.z));
			}
		} else {
			screen.clearCreateCoordHints();
			int yy = preset.y != null ? preset.y : 64;
			screen.yField.setValue(Integer.toString(yy));
		}
		screen.suppressFieldUpdates = false;
		screen.updateActionButtons();
	}

	static void clearCreateCoordHints(WaypointListScreen screen) {
		WaypointListCoordinateFields.Hints hints = WaypointListCoordinateFields.clearHints(screen.xField, screen.yField, screen.zField);
		screen.createHintsActive = hints.active();
		screen.createHintX = hints.x();
		screen.createHintY = hints.y();
		screen.createHintZ = hints.z();
	}

	static void applyCreateCoordHints(WaypointListScreen screen, BlockPos pos) {
		if (pos == null || screen.xField == null || screen.yField == null || screen.zField == null) {
			return;
		}
		WaypointListCoordinateFields.Hints hints = WaypointListCoordinateFields.hintsFor(pos);
		screen.createHintsActive = hints.active();
		screen.createHintX = hints.x();
		screen.createHintY = hints.y();
		screen.createHintZ = hints.z();
	}

	static boolean isCreateDraftInProgress(WaypointListScreen screen) {
		if (screen.selected != null || !screen.createDraftTouched) {
			return false;
		}
		if (screen.nameField != null && !screen.nameField.getValue().isBlank()) {
			return true;
		}
		if (screen.xField != null && !screen.xField.getValue().isBlank()) {
			return true;
		}
		if (screen.yField != null && !screen.yField.getValue().isBlank()) {
			return true;
		}
		return screen.zField != null && !screen.zField.getValue().isBlank();
	}

	static void primaryAction(WaypointListScreen screen) {
		if (screen.selected == null) {
			screen.createWaypoint();
			return;
		}
		screen.enterCreateMode(true);
		screen.updateActionButtons();
	}

	static void createQuickWaypointFromContext(WaypointListScreen screen, Minecraft minecraft) {
		if (minecraft == null || minecraft.player == null) {
			return;
		}
		if (!requireEditableCreationScope(screen)) return;
		ModConfig cfg = WaypointsClient.getConfig();
		ModConfig.TypeDefaults d = screen.quickDefaultsForType(Waypoint.Type.NORMAL);
		BlockPos pos = WaypointsClient.standingWaypointPos(minecraft.player);
		Waypoint existing = WaypointsClient.waypointManager.getWaypointAt(pos);
		if (existing != null) {
			screen.selectWaypoint(existing);
			return;
		}
		screen.pushUndoState();
		String name = screen.nameField != null ? screen.nameField.getValue().trim() : "";
		Waypoint.DisplayMode dm = d != null && d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.BOTH;
		Waypoint.LabelType lt = d != null ? WaypointListRules.normalizeLabelType(d.labelType) : Waypoint.LabelType.INITIAL;
		String iconId = d != null ? d.iconId : WaypointListScreen.DEFAULT_ICON_ID;
		if (lt == Waypoint.LabelType.ICON && WaypointListRules.isDefaultIconId(iconId)) {
			String worldIconId = screen.iconIdForWorldBlock(pos);
			iconId = worldIconId != null && !worldIconId.isBlank() ? worldIconId : WaypointListScreen.DEFAULT_BLOCK_ICON_ID;
		}
		Waypoint created = WaypointsClient.waypointManager.createWaypoint(pos, name, screen.currentColorRgb, iconId, false, Waypoint.Type.NORMAL);
		created.setColorHsv(screen.currentHueDeg, screen.currentSaturation, screen.currentValue);
		created.setDisplayMode(dm);
		created.setLabelType(lt);
		if (lt == Waypoint.LabelType.ICON) {
			created.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		}
		if (d != null) {
			screen.applyDefaultLabelPreset(created, d);
			applyCommonTypeDefaultOverrides(created, d, cfg);
			applyLabelFadeRangeDefaultOverride(created, d, WaypointListBlockLabelEditActions.globalLabelFadeStart(), WaypointListBlockLabelEditActions.globalLabelFadeEnd());
			created.setDisplayMode(dm);
		}
		Waypoint toSelect = created;
		screen.maybeAddWaypointToActiveScope(created);
		PartyNewWaypointPlacement.placeCurrent(WaypointsClient.waypointManager, cfg, created);
		boolean exitedDeaths = screen.maybeExitDeathsFolderAfterWaypointCreated(created);
		boolean navChanged = screen.maybeNavigateToContainerAfterWaypointCreated(created);
		WaypointsClient.saveWaypoints();
		if (exitedDeaths || navChanged) {
			screen.onNavigationChanged();
		} else {
			screen.applySearchFilter();
		}
		screen.selectWaypoint(toSelect);
	}

	private static boolean requireEditableCreationScope(WaypointListScreen screen) {
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canCreateInActiveScope(screen);
		if (permission.allowed()) return true;
		screen.showStatusToast(permission.reason());
		return false;
	}
}







