package com.wwaypoints.client;

import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.function.IntSupplier;

public final class LabelPresetColorService {
	public static final int RANDOM_PREVIEW_RGB = 0x4CAEFF;

	private LabelPresetColorService() {
	}

	public static ModConfig.DefaultColorRule normalizedRule(LabelPreset preset) {
		if (preset == null || preset.colorRule == null || preset.colorRule == ModConfig.DefaultColorRule.INHERIT) {
			return ModConfig.DefaultColorRule.RANDOM;
		}
		return preset.colorRule;
	}

	public static boolean ensureColorOrigin(LabelPreset preset) {
		if (preset == null) return false;
		boolean changed = false;
		if (preset.originColorRule == null || preset.originColorRule == ModConfig.DefaultColorRule.INHERIT) {
			preset.originColorRule = preset.isBuiltIn() && (preset.originPresetId == null || preset.originPresetId.isBlank())
				? ModConfig.DefaultColorRule.RANDOM : normalizedRule(preset);
			changed = true;
		}
		if (preset.originFixedColorRgb == null) {
			preset.originFixedColorRgb = preset.isBuiltIn() && (preset.originPresetId == null || preset.originPresetId.isBlank())
				? 0xFFFFFF : preset.fixedColorRgb & 0xFFFFFF;
			changed = true;
		}
		return changed;
	}

	public static boolean differsFromColorOrigin(LabelPreset preset) {
		return preset != null && (normalizedRule(preset) != preset.originColorRule
			// Random assignment does not use the remembered fixed color.
			|| normalizedRule(preset) == ModConfig.DefaultColorRule.FIXED
				&& (preset.originFixedColorRgb == null
					|| (preset.fixedColorRgb & 0xFFFFFF) != (preset.originFixedColorRgb & 0xFFFFFF)));
	}

	public static int previewRgb(LabelPreset preset) {
		return normalizedRule(preset) == ModConfig.DefaultColorRule.FIXED
			? fixedRgb(preset)
			: RANDOM_PREVIEW_RGB;
	}

	public static int assignmentRgb(LabelPreset preset, IntSupplier randomColorSupplier) {
		if (normalizedRule(preset) == ModConfig.DefaultColorRule.FIXED) {
			return fixedRgb(preset);
		}
		return randomColorSupplier != null ? randomColorSupplier.getAsInt() & 0xFFFFFF : RANDOM_PREVIEW_RGB;
	}

	public static void applyToExistingWaypoint(Waypoint waypoint, LabelPreset preset) {
		if (waypoint != null && normalizedRule(preset) == ModConfig.DefaultColorRule.FIXED) {
			waypoint.setColor(fixedRgb(preset));
		}
	}

	private static int fixedRgb(LabelPreset preset) {
		return preset != null ? preset.fixedColorRgb & 0xFFFFFF : 0xFFFFFF;
	}
}
