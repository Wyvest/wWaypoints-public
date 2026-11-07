package com.wwaypoints.client;

import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;

/** Unsaved style draft for the waypoint editor; creation is initialized from a preset. */
public final class WaypointCreationStyle {
	public Waypoint.DisplayMode displayMode = Waypoint.DisplayMode.BOTH;
	public Waypoint.LabelType labelType = Waypoint.LabelType.INITIAL;
	/** Default block icon id when using ICON labels. */
	public String iconId = WaypointIcons.DEFAULT_BLOCK_ICON_ID;
	/** Selected preset for this unsaved editor draft. */
	public String presetId = "";
	/** Suppress labels in this unsaved draft while retaining the selected preset. */
	public boolean hiddenLabel = false;

	public boolean showDistance = true;
	public boolean blockThroughWalls = false;

	/** -1 means "use global default". */
	public int outlineOpacityPercent = -1;
	/** -1 means "use global default". */
	public int fillOpacityPercent = -1;
	/** Null means "use global default". */
	public Float outlineThickness = null;
	/** Null means "use global default". */
	public Float iconScale = null;
	/** Null means "use global default". */
	public Float labelFadeStartBlocks = null;
	/** Null means "use global default". */
	public Float labelFadeEndBlocks = null;

	public WaypointCreationStyle() {
	}

	public WaypointCreationStyle(WaypointCreationStyle source) {
		copyFrom(source);
	}

	public WaypointCreationStyle copy() {
		return new WaypointCreationStyle(this);
	}

	public void copyFrom(WaypointCreationStyle source) {
		if (source == null || source == this) {
			return;
		}
		displayMode = source.displayMode;
		labelType = source.labelType;
		iconId = source.iconId;
		presetId = source.presetId;
		hiddenLabel = source.hiddenLabel;
		showDistance = source.showDistance;
		blockThroughWalls = source.blockThroughWalls;
		outlineOpacityPercent = source.outlineOpacityPercent;
		fillOpacityPercent = source.fillOpacityPercent;
		outlineThickness = source.outlineThickness;
		iconScale = source.iconScale;
		labelFadeStartBlocks = source.labelFadeStartBlocks;
		labelFadeEndBlocks = source.labelFadeEndBlocks;
	}

	public static WaypointCreationStyle fromPreset(LabelPreset preset) {
		WaypointCreationStyle style = new WaypointCreationStyle();
		if (preset == null) return style;
		style.presetId = preset.id;
		style.labelType = Waypoint.LabelType.STYLIST;
		style.hiddenLabel = LabelPresetStore.isBlockOnlyPreset(preset);
		style.displayMode = style.hiddenLabel ? Waypoint.DisplayMode.BLOCK_ONLY
			: preset.blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY;
		style.showDistance = preset.globals == null || preset.globals.showDistance;
		style.blockThroughWalls = preset.blockThroughWalls;
		style.outlineOpacityPercent = preset.outlineOpacityPercent;
		style.fillOpacityPercent = preset.fillOpacityPercent;
		style.outlineThickness = preset.outlineThickness;
		return style;
	}
}
