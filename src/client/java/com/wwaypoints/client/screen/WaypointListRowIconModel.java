package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.IconElement;

import java.util.function.Function;

final class WaypointListRowIconModel {
	private WaypointListRowIconModel() {
	}

	static IconElement.Source source(
		Waypoint waypoint,
		Function<Waypoint, String> effectiveSourcePresetId,
		Function<Waypoint, IconElement> effectiveIconElement
	) {
		if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
			return null;
		}
		String effectivePresetId = effectiveSourcePresetId.apply(waypoint);
		if (waypoint.getLabelType() == Waypoint.LabelType.STYLIST || waypoint.hasSourcePresetId() || waypoint.hasLabelComposition() || effectivePresetId != null) {
			IconElement icon = effectiveIconElement.apply(waypoint);
			if (icon == null || !icon.visible) {
				return null;
			}
			return icon.source != null ? icon.source : IconElement.Source.FIRST_LETTER;
		}
		Waypoint.LabelType labelType = waypoint.getLabelType();
		if (labelType == Waypoint.LabelType.NONE) {
			labelType = Waypoint.LabelType.INITIAL;
		}
		return switch (labelType) {
			case ICON -> waypoint.getIconLabelMode() == Waypoint.IconLabelMode.BLOCK ? IconElement.Source.BLOCK : IconElement.Source.FIRST_LETTER;
			case INITIAL -> IconElement.Source.FIRST_LETTER;
			default -> null;
		};
	}

	static String blockIconId(
		Waypoint waypoint,
		Function<Waypoint, IconElement> effectiveIconElement,
		Function<Waypoint, String> currentWorldBlockIconId,
		String defaultBlockIconId
	) {
		IconElement icon = waypoint != null ? effectiveIconElement.apply(waypoint) : null;
		if (waypoint == null) {
			return defaultBlockIconId;
		}
		String iconId = icon != null ? icon.iconId : null;
		if (iconId != null && !iconId.isBlank() && !WaypointListRules.isDefaultIconId(iconId)) {
			return iconId;
		}
		String worldBlock = currentWorldBlockIconId.apply(waypoint);
		if (worldBlock != null && !worldBlock.isBlank()) {
			return worldBlock;
		}
		String rememberedBlock = WaypointListRules.rememberedBlockIconId(waypoint);
		if (rememberedBlock != null && !rememberedBlock.isBlank()) {
			return rememberedBlock;
		}
		return defaultBlockIconId;
	}

	static String customIconFile(Waypoint waypoint, Function<Waypoint, IconElement> effectiveIconElement) {
		IconElement icon = waypoint != null ? effectiveIconElement.apply(waypoint) : null;
		return icon != null && icon.customIconFile != null ? icon.customIconFile : "";
	}
}







