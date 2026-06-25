package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelCompositions;

public final class HopliteWaypointStyle {
	private HopliteWaypointStyle() {
	}

	public static void apply(Waypoint waypoint, ModConfig.HopliteAppearance appearance, boolean autoPickLike) {
		if (waypoint == null) {
			return;
		}
		ModConfig.HopliteAppearance a = appearance != null ? appearance : new ModConfig.HopliteAppearance();

		Waypoint.DisplayMode dm = a.displayMode != null ? a.displayMode : Waypoint.DisplayMode.BOTH;
		if (waypoint.isAutoSupplyDrop()) {
			dm = Waypoint.DisplayMode.LABEL_ONLY;
		}
		waypoint.setDisplayMode(dm);

		Waypoint.LabelType lt = (a.labelType != null && a.labelType != Waypoint.LabelType.NONE) ? a.labelType : Waypoint.LabelType.INITIAL;
		com.wwaypoints.client.label.compose.LabelComposition existingComposition = waypoint.hasLabelComposition()
			? LabelCompositions.deepCopy(waypoint.getLabelComposition())
			: null;
		com.wwaypoints.client.label.preset.LabelGlobals existingGlobals = waypoint.hasLabelGlobals()
			? com.wwaypoints.client.label.preset.LabelGlobals.copy(waypoint.getLabelGlobals())
			: null;
		waypoint.clearSourcePresetId();
		waypoint.clearLabelComposition();
		waypoint.clearLabelGlobals();
		boolean specialLabelEditorStyle = waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || autoPickLike;
		if (specialLabelEditorStyle && a.labelComposition != null) {
			if (existingComposition != null && !LabelCompositions.equals(existingComposition, a.labelComposition)) {
				waypoint.setLabelComposition(existingComposition);
			} else {
				waypoint.clearLabelComposition();
			}
			if (existingGlobals != null && !com.wwaypoints.client.label.preset.LabelGlobals.equals(existingGlobals, a.labelGlobals)) {
				waypoint.setLabelGlobals(existingGlobals);
			} else {
				waypoint.clearLabelGlobals();
			}
			lt = Waypoint.LabelType.STYLIST;
		} else if (a.labelComposition != null) {
			waypoint.setLabelComposition(LabelCompositions.deepCopy(a.labelComposition));
			if (a.labelGlobals != null) {
				waypoint.setLabelGlobals(com.wwaypoints.client.label.preset.LabelGlobals.copy(a.labelGlobals));
			}
			lt = Waypoint.LabelType.STYLIST;
		}
		if (dm.includesLabel()) {
			waypoint.setLabelType(lt);
			waypoint.setShowDistanceOverride(a.showDistance);
		} else {
			waypoint.setLabelType(lt);
		}

		if (a.iconId != null && !a.iconId.isBlank()) {
			waypoint.setIconId(a.iconId);
		}
		if (waypoint.getLabelType() == Waypoint.LabelType.ICON) {
			waypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		}
		if (waypoint.getLabelType() == Waypoint.LabelType.STYLIST && a.labelComposition != null && a.labelComposition.icon != null) {
			IconElement icon = a.labelComposition.icon;
			if (icon.source == IconElement.Source.BLOCK && icon.iconId != null && !icon.iconId.isBlank()) {
				waypoint.setIconId(icon.iconId);
			}
		}

		waypoint.setColor(a.fixedColorRgb);

		waypoint.setRenderThroughWallsOverride(a.blockThroughWalls);
		if (a.outlineOpacityPercent >= 0) waypoint.setOutlineOpacityPercentOverride(a.outlineOpacityPercent); else waypoint.clearOutlineOpacityPercentOverride();
		if (a.fillOpacityPercent >= 0) waypoint.setFillOpacityPercentOverride(a.fillOpacityPercent); else waypoint.clearFillOpacityPercentOverride();
		if (a.outlineThickness != null && Float.isFinite(a.outlineThickness)) {
			waypoint.setOutlineThicknessOverride(a.outlineThickness);
		} else {
			waypoint.clearOutlineThicknessOverride();
		}
		if (a.iconScale != null && Float.isFinite(a.iconScale)) {
			waypoint.setIconScaleOverride(a.iconScale);
		} else {
			waypoint.clearIconScaleOverride();
		}
	}
}
