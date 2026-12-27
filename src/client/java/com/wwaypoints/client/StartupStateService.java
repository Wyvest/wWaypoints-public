package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;

public final class StartupStateService {
	private StartupStateService() {
	}

	public static ModConfig load(ModConfig config) {
		ModConfig loadedConfig = config != null ? config : ConfigStorage.load();
		runPresetMigrations(loadedConfig);
		syncActivePresetGlobals(loadedConfig);
		WaypointTemplates.load();
		return loadedConfig;
	}

	private static void runPresetMigrations(ModConfig config) {
		if (config == null) {
			return;
		}
		// (Older destructive preset migrations intentionally removed.)
		// Targeted built-in preset retune: normalizes shipping built-in copies, then updates
		// scale-curve fields for any remaining built-in-tagged presets.
		if (!config.scaleCurvesTunedV3) {
			LabelPresetStore.retuneScaleCurvesFromBuiltIns();
			config.scaleCurvesTunedV3 = true;
			ConfigStorage.save(config);
		}
		// Install anchor arrays on untouched built-in copies.
		if (!config.scaleAnchorsInstalledV1 || !config.scaleAnchorsInstalledV2) {
			LabelPresetStore.retuneScaleCurvesFromBuiltIns();
			config.scaleAnchorsInstalledV1 = true;
			config.scaleAnchorsInstalledV2 = true;
			ConfigStorage.save(config);
		}
	}

	private static void syncActivePresetGlobals(ModConfig config) {
		if (config == null) {
			return;
		}
		LabelPreset active = resolveActivePreset(config);
		if (active != null && active.globals != null) {
			LabelGlobals.copy(active.globals).applyToConfig(config);
			ConfigStorage.save(config);
		}
	}

	static void syncActivePresetState(ModConfig config) {
		if (config == null) {
			return;
		}
		LabelPreset active = resolveActivePreset(config);
		if (active != null) {
			if (active.composition != null) {
				config.defaultLabelComposition = LabelCompositions.deepCopy(active.composition);
			}
			if (active.globals != null) {
				LabelGlobals.copy(active.globals).applyToConfig(config);
			}
			ConfigStorage.save(config);
		}
	}

	private static LabelPreset resolveActivePreset(ModConfig config) {
		LabelPreset defaultPreset = LabelPresetStore.defaultPreset();
		if (defaultPreset != null) {
			if (config.activeLabelPresetId == null || config.activeLabelPresetId.isBlank()
				|| LabelPresetStore.findById(config.activeLabelPresetId) == null) {
				config.activeLabelPresetId = defaultPreset.id;
			}
		}
		return LabelPresetStore.findById(config.activeLabelPresetId);
	}
}
