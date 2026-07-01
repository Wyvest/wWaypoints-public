package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.util.Mth;

import java.util.List;

final class SettingsComposerLayerActions {
	private SettingsComposerLayerActions() {
	}

	static void moveLayer(SettingsScreen screen, ModConfig cfg, String kind, int delta) {
		if (cfg != null && cfg.defaultLabelComposition != null && kind != null && !kind.isBlank() && delta != 0) {
			LabelComposition comp = cfg.defaultLabelComposition;
			List<String> kinds = screen.composerKinds(comp);
			int idx = kinds.indexOf(kind);
			if (idx >= 0) {
				int next;
				if (delta == Integer.MAX_VALUE) {
					next = kinds.size() - 1;
				} else if (delta == Integer.MIN_VALUE) {
					next = 0;
				} else {
					next = Mth.clamp(idx + Integer.signum(delta), 0, kinds.size() - 1);
				}

				if (next != idx) {
					SettingsComposerChangeCoordinator.reorderPreservingY(screen, cfg, comp, () -> {
						kinds.remove(idx);
						kinds.add(next, kind);
						comp.layerOrder.clear();
						comp.layerOrder.addAll(kinds);
					});
					SettingsComposerChangeCoordinator.save(screen, cfg, comp);
				}
			}
		}
	}

	static boolean moveLayerToIndexNoSave(SettingsScreen screen, ModConfig cfg, String kind, int targetIdx) {
		if (cfg != null && cfg.defaultLabelComposition != null && kind != null && !kind.isBlank()) {
			LabelComposition comp = cfg.defaultLabelComposition;
			List<String> kinds = screen.composerKinds(comp);
			int idx = kinds.indexOf(kind);
			if (idx < 0) {
				return false;
			} else {
				int target = Mth.clamp(targetIdx, 0, kinds.size() - 1);
				if (target == idx) {
					return false;
				} else {
					SettingsComposerChangeCoordinator.reorderPreservingY(screen, cfg, comp, () -> {
						kinds.remove(idx);
						kinds.add(target, kind);
						comp.layerOrder.clear();
						comp.layerOrder.addAll(kinds);
					});
					return true;
				}
			}
		} else {
			return false;
		}
	}

	static boolean canvasContains(SettingsScreen screen, double mouseX, double mouseY) {
		return SettingsComposerPanelGeometry.contains(screen.composerCanvasX, screen.composerCanvasY, screen.composerCanvasW, screen.composerCanvasH, mouseX, mouseY);
	}

	static int layerIndexAt(SettingsScreen screen, double mouseY) {
		return SettingsComposerPanelGeometry.layerIndexAt(screen.composerLayersPanelY, screen.composerRowH, mouseY);
	}

	static int blockRenderRowY(SettingsScreen screen, LabelComposition comp) {
		return SettingsComposerPanelGeometry.blockRenderRowY(
			screen.composerLayersPanelY,
			screen.composerLayersPanelH,
			screen.composerRowH,
			screen.composerKinds(comp).size()
		);
	}

	static boolean blockRenderAvailable(SettingsScreen screen) {
		return screen != null && !screen.detachedStylistActive() && screen.activeLabelPreset != null;
	}

	static boolean blockRenderRowContains(SettingsScreen screen, LabelComposition comp, double mouseX, double mouseY) {
		if (!blockRenderAvailable(screen)) return false;
		return SettingsComposerPanelGeometry.blockRenderRowContains(
			screen.composerLayersPanelX,
			screen.composerLayersPanelW,
			screen.composerRowH,
			blockRenderRowY(screen, comp),
			mouseX,
			mouseY
		);
	}

	static boolean currentBlockRender(SettingsScreen screen) {
		if (screen.detachedStylistActive()) {
			Waypoint waypoint = screen.detachedStylistWaypoint;
			return waypoint != null && waypoint.getDisplayMode() != null && waypoint.getDisplayMode().includesBlock();
		}
		LabelPreset preset = screen.activeLabelPreset;
		return preset == null || preset.blockRender;
	}

	static void setBlockRender(SettingsScreen screen, boolean visible) {
		if (screen.detachedStylistActive()) {
			Waypoint waypoint = screen.detachedStylistWaypoint;
			if (waypoint == null) return;
			Waypoint.DisplayMode current = waypoint.getDisplayMode() != null ? waypoint.getDisplayMode() : Waypoint.DisplayMode.BOTH;
			boolean labelVisible = current.includesLabel();
			waypoint.setDisplayMode(visible ? (labelVisible ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.BLOCK_ONLY) : (labelVisible ? Waypoint.DisplayMode.LABEL_ONLY : Waypoint.DisplayMode.HIDDEN));
			WaypointsClient.saveWaypoints();
			if (screen.detachedStylistOnSave != null) {
				screen.detachedStylistOnSave.run();
			}
		} else {
			LabelPreset preset = screen.activeLabelPreset;
			if (preset == null) return;
			preset.blockRender = visible;
			preset.lastModifiedMs = System.currentTimeMillis();
			LabelPresetStore.save();
			screen.activeLabelPreset = LabelPresetStore.findById(preset.id);
		}
	}

	static void openBlockProperties(SettingsScreen screen) {
		if (screen == null || screen.detachedStylistActive()) {
			return;
		}
		LabelPreset preset = screen.activeLabelPreset;
		if (preset == null || preset.id == null || preset.id.isBlank()) {
			return;
		}
		ScreenPopupHost.open(screen, new PresetBlockPropertiesScreen(screen, preset.id));
	}

	static boolean isOverLayerPanel(SettingsScreen screen, double mouseX, double mouseY) {
		return SettingsComposerPanelGeometry.contains(
			screen.composerLayersPanelX,
			screen.composerLayersPanelY,
			screen.composerLayersPanelW,
			screen.composerLayersPanelH,
			mouseX,
			mouseY
		);
	}

	static String layerKindAtRow(SettingsScreen screen, LabelComposition comp, int displayIdx) {
		return SettingsComposerSelectionModel.layerKindAtRow(screen.composerKinds(comp), displayIdx);
	}

	static int dataIdxFromDisplay(SettingsScreen screen, LabelComposition comp, int displayIdx) {
		return SettingsComposerSelectionModel.dataIdxFromDisplay(screen.composerKinds(comp), displayIdx);
	}
}







