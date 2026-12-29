package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import java.util.Collection;
import java.util.Map;
import net.minecraft.client.Minecraft;

final class SettingsComposerChangeCoordinator {
	private SettingsComposerChangeCoordinator() {
	}

	static void reorderPreservingY(SettingsScreen screen, ModConfig cfg, LabelComposition comp, Runnable mutate) {
		SettingsComposerTransformModel.reorderPreservingY(comp, () -> screen.composerLayout(cfg, comp), mutate);
	}

	static Map<String, Float> naturalYWorld(SettingsScreen screen, ModConfig cfg, LabelComposition comp) {
		return SettingsComposerTransformModel.naturalYWorld(() -> screen.composerLayout(cfg, comp));
	}

	static boolean centerElementKindsBounds(SettingsScreen screen, ModConfig cfg, LabelComposition comp, Collection<String> kinds, boolean horizontal, boolean vertical) {
		if (cfg == null || comp == null || kinds == null || kinds.isEmpty() || (!horizontal && !vertical)) {
			return false;
		}
		return SettingsComposerTransformModel.centerElementKindsBounds(
			comp,
			kinds,
			() -> screen.composerLayout(cfg, comp),
			horizontal,
			vertical,
			() -> SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp)
		);
	}

	static boolean elementNeedsCentering(SettingsScreen screen, ModConfig cfg, LabelComposition comp, Collection<String> kinds, boolean horizontal, boolean vertical) {
		if (cfg == null || comp == null || kinds == null || kinds.isEmpty() || (!horizontal && !vertical)) {
			return false;
		}
		return SettingsComposerTransformModel.elementNeedsCentering(kinds, () -> screen.composerLayout(cfg, comp), horizontal, vertical);
	}

	static void mutatePreservingCenters(SettingsScreen screen, ModConfig cfg, LabelComposition comp, Runnable mutate) {
		if (cfg == null || comp == null || mutate == null) {
			if (mutate != null) {
				mutate.run();
			}
			return;
		}
		SettingsComposerTransformModel.mutatePreservingCenters(comp, () -> screen.composerLayout(cfg, comp), screen::composerKindForIndex, mutate);
	}

	static void save(SettingsScreen screen, ModConfig cfg, LabelComposition comp) {
		SettingsDetachedStylistState.takeOthersChanges(screen, cfg);
		history(screen, cfg).recordIfChanged(SettingsComposerUndoModel.State.of(cfg, comp));
		if (screen.detachedStylistActive()) {
			screen.persistDetachedWaypointStyle(cfg, comp);
		} else if (screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
			screen.persistActiveLabelPreset(cfg, comp);
		}
		SettingsComposerPresetActions.refreshActionButtons(screen, cfg, comp);
		SettingsStylistPreviewColorController.saveAfterStylistChange(screen);
	}

	private static SettingsComposerUndoModel history(SettingsScreen screen, ModConfig cfg) {
		if (screen.specialStylistActive()) {
			return screen.composerUndoModel.forTarget("special:" + screen.specialStylistKind);
		}
		Waypoint waypoint = screen.detachedStylistWaypoint;
		if (screen.detachedStylistActive() && waypoint != null) {
			return screen.composerUndoModel.forTarget("waypoint:" + waypoint.getId() + ":" + waypoint.getSourcePresetId());
		}
		// The same preset that persistActiveLabelPreset would write to.
		String presetId = screen.activeLabelPreset != null ? screen.activeLabelPreset.id
			: cfg != null ? cfg.activeLabelPresetId : null;
		return screen.composerUndoModel.forTarget("preset:" + presetId);
	}

	static void beginUndoTransaction(SettingsScreen screen, ModConfig cfg) {
		LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
		history(screen, cfg).beginTransaction(SettingsComposerUndoModel.State.of(cfg, comp));
	}

	static void endUndoTransaction(SettingsScreen screen, ModConfig cfg) {
		LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
		history(screen, cfg).endTransaction(SettingsComposerUndoModel.State.of(cfg, comp));
	}

	static boolean undo(SettingsScreen screen, ModConfig cfg) {
		if (cfg == null || cfg.defaultLabelComposition == null) {
			return false;
		}
		SettingsDetachedStylistState.takeOthersChanges(screen, cfg);
		var previous = history(screen, cfg).undo(SettingsComposerUndoModel.State.of(cfg, cfg.defaultLabelComposition));
		if (previous == null) {
			return false;
		}
		previous.applyTo(cfg);
		if (screen.detachedStylistActive()) {
			screen.persistDetachedWaypointStyle(cfg, cfg.defaultLabelComposition);
		} else if (screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
			screen.persistActiveLabelPreset(cfg, cfg.defaultLabelComposition);
		}
		SettingsComposerPresetActions.refreshActionButtons(screen, cfg, cfg.defaultLabelComposition);
		SettingsStylistPreviewColorController.saveAfterStylistChange(screen);
		return true;
	}

	static boolean redo(SettingsScreen screen, ModConfig cfg) {
		if (cfg == null || cfg.defaultLabelComposition == null) {
			return false;
		}
		SettingsDetachedStylistState.takeOthersChanges(screen, cfg);
		var next = history(screen, cfg).redo(SettingsComposerUndoModel.State.of(cfg, cfg.defaultLabelComposition));
		if (next == null) {
			return false;
		}
		next.applyTo(cfg);
		if (screen.detachedStylistActive()) {
			screen.persistDetachedWaypointStyle(cfg, cfg.defaultLabelComposition);
		} else if (screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
			screen.persistActiveLabelPreset(cfg, cfg.defaultLabelComposition);
		}
		SettingsComposerPresetActions.refreshActionButtons(screen, cfg, cfg.defaultLabelComposition);
		SettingsStylistPreviewColorController.saveAfterStylistChange(screen);
		return true;
	}

	static void beginUndoTransactionForActiveScreen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(mc) instanceof SettingsScreen screen && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && !screen.isSearchActive()) {
			beginUndoTransaction(screen, WaypointsClient.getConfig());
		}
	}

	static void endUndoTransactionForActiveScreen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(mc) instanceof SettingsScreen screen && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && !screen.isSearchActive()) {
			endUndoTransaction(screen, WaypointsClient.getConfig());
		}
	}
}







