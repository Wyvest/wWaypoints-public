package com.wwaypoints.client;

import net.minecraft.core.BlockPos;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class WaypointDefaultsService {
	private WaypointDefaultsService() {
	}

	public static void applyDefaultsToNewWaypoint(
		BlockPos pos,
		Waypoint waypoint,
		ModConfig config,
		WaypointManager waypointManager,
		Function<BlockPos, String> worldIconResolver,
		BiConsumer<BlockPos, Waypoint> randomColorApplier,
		Runnable saveConfig
	) {
		if (waypoint == null) {
			return;
		}
		if (waypoint.getType() == Waypoint.Type.FOLDER) {
			waypoint.clearSourcePresetId();
			waypoint.clearLabelComposition();
			waypoint.clearLabelGlobals();
			return;
		}
		ModConfig.TypeDefaults defaults = config != null ? config.singleWaypointDefaults : null;
		if (defaults == null) {
			defaults = new ModConfig.TypeDefaults();
		}

		Waypoint.DisplayMode displayMode = defaults.hiddenLabel ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH;
		waypoint.setDisplayMode(displayMode);

		boolean useLabelStylistDefaults = config != null && !defaults.overrideLabelStylist;
		Waypoint.LabelType stylistLabelType = (config != null && config.defaultLabelType != null && config.defaultLabelType != Waypoint.LabelType.NONE)
			? config.defaultLabelType
			: Waypoint.LabelType.INITIAL;

		Waypoint.LabelType labelType = useLabelStylistDefaults
			? stylistLabelType
			: ((defaults.labelType != null && defaults.labelType != Waypoint.LabelType.NONE) ? defaults.labelType : Waypoint.LabelType.INITIAL);
		waypoint.setLabelType(labelType);

		String name = waypoint.getName();
		if (name == null || name.isBlank()) {
			String defaultName = config != null ? config.labelTextDefaultName : "";
			if (defaultName != null && !defaultName.isBlank()) {
				waypoint.setName(defaultName);
			}
		}

		if (useLabelStylistDefaults) {
			waypoint.clearShowDistanceOverride();
		} else {
			waypoint.setShowDistanceOverride(defaults.showDistance);
		}
		waypoint.setRenderThroughWallsOverride(defaults.blockThroughWalls);
		if (defaults.outlineOpacityPercent >= 0) waypoint.setOutlineOpacityPercentOverride(defaults.outlineOpacityPercent);
		if (defaults.fillOpacityPercent >= 0) waypoint.setFillOpacityPercentOverride(defaults.fillOpacityPercent);
		if (defaults.outlineThickness != null && Float.isFinite(defaults.outlineThickness)) {
			waypoint.setOutlineThicknessOverride(defaults.outlineThickness);
		}
		if (useLabelStylistDefaults) {
			waypoint.clearIconScaleOverride();
		} else if (defaults.iconScale != null && Float.isFinite(defaults.iconScale)) {
			waypoint.setIconScaleOverride(defaults.iconScale);
		} else {
			waypoint.clearIconScaleOverride();
		}

		if (waypoint.getType() != Waypoint.Type.GROUP) {
			if (defaults.overrideLabelStylist
				&& defaults.labelFadeStartBlocks != null
				&& defaults.labelFadeEndBlocks != null
				&& Float.isFinite(defaults.labelFadeStartBlocks)
				&& Float.isFinite(defaults.labelFadeEndBlocks)) {
				float start = Math.max(0.0f, defaults.labelFadeStartBlocks);
				float end = Math.max(0.0f, defaults.labelFadeEndBlocks);
				if (start < end) {
					float tmp = start;
					start = end;
					end = tmp;
				}
				waypoint.setLabelFadeRangeOverride(start, end);
			} else {
				waypoint.clearLabelFadeRangeOverride();
			}
		}

		ModConfig.DefaultColorRule rule = defaults.colorRule != null ? defaults.colorRule : ModConfig.DefaultColorRule.RANDOM;
		if (rule == ModConfig.DefaultColorRule.FIXED) {
			waypoint.setColor(defaults.fixedColorRgb);
		} else if (rule == ModConfig.DefaultColorRule.RANDOM && randomColorApplier != null) {
			randomColorApplier.accept(pos, waypoint);
		}

		if (waypoint.getType() == Waypoint.Type.CLUMP && config != null && waypointManager != null) {
			waypointManager.setClumpOpen(waypoint.getId(), config.clumpEditDefault);
		}

		if (waypoint.getLabelType() == Waypoint.LabelType.ICON) {
			Waypoint.IconLabelMode mode = config != null && config.defaultIconLabelMode != null ? config.defaultIconLabelMode : Waypoint.IconLabelMode.BLOCK;
			waypoint.setIconLabelMode(mode);
		}
		if (pos != null && worldIconResolver != null) {
			String worldIconId = worldIconResolver.apply(pos);
			if (worldIconId != null && !worldIconId.isBlank()) {
				waypoint.setIconId(worldIconId);
			}
		}

		String presetId = defaults.defaultLabelPresetId;
		if (presetId == null || presetId.isBlank()
			|| com.wwaypoints.client.label.preset.LabelPresetStore.findById(presetId) == null) {
			presetId = com.wwaypoints.client.label.preset.LabelPresetStore.defaultPresetId();
			defaults.defaultLabelPresetId = presetId != null ? presetId : "";
			if (saveConfig != null) {
				saveConfig.run();
			}
		}
		if (presetId != null && !presetId.isBlank()
			&& com.wwaypoints.client.label.preset.LabelPresetStore.findById(presetId) != null
			&& waypoint.getType() != Waypoint.Type.FOLDER) {
			boolean blockRender = com.wwaypoints.client.label.preset.LabelPresetStore.blockRenderForPresetId(presetId);
			waypoint.setSourcePresetId(presetId);
			waypoint.clearLabelComposition();
			waypoint.clearLabelGlobals();
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
			waypoint.setDisplayMode(defaults.hiddenLabel ? Waypoint.DisplayMode.BLOCK_ONLY : (blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY));
		}
	}
}
