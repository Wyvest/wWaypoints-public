package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;

final class WaypointListDisplayText {
	private WaypointListDisplayText() {
	}

	static String labelPresetDropdownText(LabelPreset preset, String currentStatus) {
		return WaypointListStyleStatus.dropdownText(preset, currentStatus);
	}

	static String blockIconDropdownLabel(
		String iconId,
		String multipleDropdownId,
		String defaultDropdownId,
		Supplier<String> defaultPreviewIconId,
		String fallbackIconId
	) {
		return WaypointListIconDropdownModel.blockLabel(
			iconId,
			multipleDropdownId,
			defaultDropdownId,
			defaultPreviewIconId,
			fallbackIconId
		);
	}

	static String customIconDropdownLabel(String name, String multipleDropdownId) {
		return WaypointListIconDropdownModel.customLabel(name, multipleDropdownId);
	}

	static String navigationCrumbText(WaypointMenuNavigation.State nav, WaypointManager manager) {
		if (nav == null || nav.stack().isEmpty()) {
			return "All Waypoints";
		}
		StringBuilder sb = new StringBuilder("All Waypoints");
		for (WaypointMenuNavigation.Entry entry : nav.stack()) {
			if (entry == null || entry.id() == null) continue;
			Waypoint waypoint = manager.getById(entry.id());
			String label = null;
			if (waypoint != null) {
				label = waypoint.getName() != null ? waypoint.getName().trim() : "";
				if (label.isBlank()) {
					if (waypoint.getType() == Waypoint.Type.NORMAL || waypoint.getType() == Waypoint.Type.CLUMP) {
						label = "(" + waypoint.getX() + ", " + (waypoint.isDynamicY() ? waypoint.getDynamicYLabel() : Integer.toString(waypoint.getY())) + ", " + waypoint.getZ() + ")";
					} else if (waypoint.getType() == Waypoint.Type.FOLDER) {
						label = "Folder";
					} else if (waypoint.getType() == Waypoint.Type.GROUP) {
						label = "Group";
					} else {
						label = entry.type().name();
					}
				}
			}
			if (label == null || label.isBlank()) {
				label = entry.type().name();
			}
			sb.append(" > ").append(label);
		}
		return sb.toString();
	}

	static Component iconLabel(String iconId) {
		String iconName = WaypointIcons.displayName(iconId);
		return Component.literal("Icon: " + iconName);
	}

	static Component quickIconValueLabel(IconElement icon, String initial, String defaultIconId) {
		if (icon == null) {
			return Component.literal("Icon");
		}
		if (icon.source == IconElement.Source.BLOCK) {
			String iconId = icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : defaultIconId;
			return Component.literal("Block: " + WaypointIcons.displayName(iconId));
		}
		if (icon.source == IconElement.Source.CUSTOM) {
			String name = icon.customIconFile != null && !icon.customIconFile.isBlank() ? icon.customIconFile : "(none)";
			return Component.literal(name);
		}
		return Component.literal("Initial: " + initial);
	}

	static Component onOffLabel(String prefix, boolean enabled) {
		return WaypointListRules.onOffLabel(prefix, enabled);
	}

	static Component groupCollapseDistanceLabel(float global, float value, boolean overridden) {
		if (!overridden) {
			return Component.literal(String.format(Locale.ROOT, "%.0f", global));
		}
		return Component.literal(String.format(Locale.ROOT, "%.0f", value));
	}

	static Component outlineThicknessLabel(float global, float value, boolean overridden) {
		if (!overridden) {
			return Component.literal(String.format(Locale.ROOT, "Outline Thickness: Default (%.1f)", global));
		}
		return Component.literal(String.format(Locale.ROOT, "Outline Thickness: %.1f", value));
	}

	static Component labelScaleOverrideLabel(float global, float value, boolean overridden) {
		if (!overridden) {
			return Component.literal(String.format(Locale.ROOT, "Label Scale: Default (%.1f)", global));
		}
		return Component.literal(String.format(Locale.ROOT, "Label Scale: %.1f", value));
	}
}







