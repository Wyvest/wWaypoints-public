package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointTemplates;

/** Deep copies group appearance without changing captured template geometry. */
final class TemplateGroupAppearance {
    private TemplateGroupAppearance() {}
	static WaypointTemplates.Group copy(WaypointTemplates.Group g) {
		WaypointTemplates.Group out = new WaypointTemplates.Group();
		if (g == null) {
			return out;
		}
		out.colorRgb = g.colorRgb;
		out.hueDeg = g.hueDeg;
		out.saturation = g.saturation;
		out.value = g.value;
		out.iconId = g.iconId;
		out.collapsedIconId = g.collapsedIconId;
		out.collapsed = g.collapsed;
		out.displayMode = g.displayMode;
		out.labelType = g.labelType;
		out.iconLabelMode = g.iconLabelMode;
		out.locked = g.locked;
		out.renderThroughWallsOverride = g.renderThroughWallsOverride;
		out.outlineOpacityPercentOverride = g.outlineOpacityPercentOverride;
		out.fillOpacityPercentOverride = g.fillOpacityPercentOverride;
		out.outlineThicknessOverride = g.outlineThicknessOverride;
		out.iconScaleOverride = g.iconScaleOverride;
		out.showDistanceOverride = g.showDistanceOverride;
		out.labelFadeStartBlocksOverride = g.labelFadeStartBlocksOverride;
		out.labelFadeEndBlocksOverride = g.labelFadeEndBlocksOverride;
		out.sourcePresetId = g.sourcePresetId;
		out.labelComposition = g.labelComposition != null ? com.wwaypoints.client.label.compose.LabelCompositions.deepCopy(g.labelComposition) : null;
		out.labelGlobals = g.labelGlobals != null ? com.wwaypoints.client.label.preset.LabelGlobals.copy(g.labelGlobals) : null;
		out.pendingBlockIconResolution = g.pendingBlockIconResolution;
		return out;
	}

}
