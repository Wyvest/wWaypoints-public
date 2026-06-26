package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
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

	static boolean centerElementKindsIndividuallyX(SettingsScreen screen, ModConfig cfg, LabelComposition comp, Collection<String> kinds) {
		if (kinds == null || kinds.isEmpty()) {
			return false;
		}
		boolean changed = false;
		for (String kind : new ArrayList<>(kinds)) {
			changed |= centerElementKindsBounds(screen, cfg, comp, List.of(kind), true, false);
		}
		return changed;
	}

	static boolean centerAllElementKindsX(SettingsScreen screen, ModConfig cfg, LabelComposition comp) {
		return centerElementKindsIndividuallyX(screen, cfg, comp, screen.composerKinds(comp));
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
		screen.composerUndoModel.recordIfChanged(comp);
		if (screen.detachedStylistActive()) {
			screen.persistDetachedWaypointStyle(cfg, comp);
		} else if (screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
			screen.persistActiveLabelPreset(cfg, comp);
		}
		SettingsComposerPresetActions.refreshActionButtons(screen, cfg, comp);
		SettingsStylistPreviewColorController.saveAfterStylistChange(screen);
	}

	static void beginUndoTransaction(SettingsScreen screen, ModConfig cfg) {
		LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
		screen.composerUndoModel.beginTransaction(comp);
	}

	static void endUndoTransaction(SettingsScreen screen, ModConfig cfg) {
		LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
		screen.composerUndoModel.endTransaction(comp);
	}

	static boolean undo(SettingsScreen screen, ModConfig cfg) {
		if (cfg == null || cfg.defaultLabelComposition == null) {
			return false;
		}
		LabelComposition previous = screen.composerUndoModel.undo(cfg.defaultLabelComposition);
		if (previous == null) {
			return false;
		}
		cfg.defaultLabelComposition = previous;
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
		LabelComposition next = screen.composerUndoModel.redo(cfg.defaultLabelComposition);
		if (next == null) {
			return false;
		}
		cfg.defaultLabelComposition = next;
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
		if (mc != null && mc.screen instanceof SettingsScreen screen && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && !screen.isSearchActive()) {
			beginUndoTransaction(screen, WaypointsClient.getConfig());
		}
	}

	static void endUndoTransactionForActiveScreen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.screen instanceof SettingsScreen screen && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && !screen.isSearchActive()) {
			endUndoTransaction(screen, WaypointsClient.getConfig());
		}
	}
}







