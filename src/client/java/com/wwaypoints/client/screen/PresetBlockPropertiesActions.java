package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.util.List;
import java.util.Objects;

/** Shared bulk-edit rules for both preset block-property editors. */
final class PresetBlockPropertiesActions {
	/** Block Display and Render Through Walls reset to these in every preset block-properties editor. */
	static final boolean DEFAULT_BLOCK_DISPLAY = true;
	static final boolean DEFAULT_THROUGH_WALLS = false;

	private PresetBlockPropertiesActions() {}

	static boolean canApply(LabelPreset source, List<LabelPreset> targets, ModConfig config) {
		if (source == null) return false;
		return targets.stream().anyMatch(target -> eligible(source, target) && !matches(source, target, config));
	}

	static boolean apply(LabelPreset source, List<LabelPreset> targets, ModConfig config) {
		if (source == null) return false;
		boolean changed = false;
		for (LabelPreset target : targets) {
			if (!eligible(source, target) || matches(source, target, config)) continue;
			target.blockRender = LabelPresetStore.isBlockOnlyPreset(target) || enabled(source);
			target.blockThroughWalls = source.blockThroughWalls;
			target.fillOpacityPercent = source.fillOpacityPercent;
			target.outlineOpacityPercent = source.outlineOpacityPercent;
			target.outlineThickness = source.outlineThickness;
			target.lastModifiedMs = System.currentTimeMillis();
			changed = true;
		}
		return changed;
	}

	private static boolean eligible(LabelPreset source, LabelPreset target) {
		return target != null && target != source && (source.id == null || !Objects.equals(source.id, target.id));
	}

	private static boolean enabled(LabelPreset preset) {
		return LabelPresetStore.isBlockOnlyPreset(preset) || preset.blockRender;
	}

	private static boolean matches(LabelPreset source, LabelPreset target, ModConfig config) {
		return (LabelPresetStore.isBlockOnlyPreset(target) || enabled(source)) == enabled(target)
			&& source.blockThroughWalls == target.blockThroughWalls
			&& opacity(source.fillOpacityPercent, config.fillOpacityPercent) == opacity(target.fillOpacityPercent, config.fillOpacityPercent)
			&& opacity(source.outlineOpacityPercent, config.outlineOpacityPercent) == opacity(target.outlineOpacityPercent, config.outlineOpacityPercent)
			&& Float.compare(thickness(source, config), thickness(target, config)) == 0;
	}

	private static int opacity(int value, int fallback) { return value >= 0 ? value : fallback; }
	private static float thickness(LabelPreset preset, ModConfig config) {
		return preset.outlineThickness != null && Float.isFinite(preset.outlineThickness) ? preset.outlineThickness : config.outlineThickness;
	}
}
