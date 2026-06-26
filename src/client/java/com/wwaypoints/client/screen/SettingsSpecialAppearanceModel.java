package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelGlobals;
import net.minecraft.core.BlockPos;

import java.util.Locale;

final class SettingsSpecialAppearanceModel {
	private SettingsSpecialAppearanceModel() {
	}

	static ModConfig.HopliteAppearance defaultAppearance(HopliteAppearanceScreen.Kind kind) {
		return switch (kind) {
			case AUTO_PICK -> ModConfig.defaultHopliteAutoPickAppearance();
			case DEATH -> ModConfig.defaultDeathWaypointAppearance();
			case SUPPLY_DROP -> ModConfig.defaultHopliteSupplyDropAppearance();
		};
	}

	static ModConfig.HopliteAppearance appearance(HopliteAppearanceScreen.Kind kind, ModConfig config) {
		if (config == null || kind == null) return null;
		return switch (kind) {
			case AUTO_PICK -> config.hopliteAutoPickAppearance;
			case DEATH -> config.deathWaypointAppearance;
			case SUPPLY_DROP -> config.hopliteSupplyDropAppearance;
		};
	}

	static void copyInto(ModConfig.HopliteAppearance src, ModConfig.HopliteAppearance dst) {
		if (src == null || dst == null) return;
		dst.displayMode = src.displayMode;
		dst.labelType = src.labelType;
		dst.colorRule = src.colorRule;
		dst.fixedColorRgb = src.fixedColorRgb;
		dst.iconId = src.iconId;
		dst.customIconFile = src.customIconFile;
		dst.waypointName = src.waypointName;
		dst.showDistance = src.showDistance;
		dst.blockThroughWalls = src.blockThroughWalls;
		dst.labelFadeStartBlocks = src.labelFadeStartBlocks;
		dst.labelFadeEndBlocks = src.labelFadeEndBlocks;
		dst.outlineOpacityPercent = src.outlineOpacityPercent;
		dst.fillOpacityPercent = src.fillOpacityPercent;
		dst.outlineThickness = src.outlineThickness;
		dst.iconScale = src.iconScale;
		dst.labelComposition = src.labelComposition != null ? LabelCompositions.deepCopy(src.labelComposition) : null;
		dst.labelGlobals = src.labelGlobals != null ? LabelGlobals.copy(src.labelGlobals) : null;
	}

	static Waypoint createPreviewWaypoint(HopliteAppearanceScreen.Kind kind, ModConfig.HopliteAppearance appearance) {
		ModConfig.HopliteAppearance a = appearance != null ? appearance : defaultAppearance(kind);
		ensureStyle(kind, a, WaypointsClient.getConfig());
		int color = a.fixedColorRgb & 0xFFFFFF;
		String name = switch (kind) {
			case AUTO_PICK -> "AutoPick";
			case DEATH -> "\u2620 Latest Death";
			case SUPPLY_DROP -> "Supply Drop 1";
		};
		if (a.waypointName != null && !a.waypointName.isBlank()) {
			name = a.waypointName;
		}
		name = previewName(kind, name);
		String iconId = a.iconId != null && !a.iconId.isBlank() ? a.iconId : "minecraft:grass_block";
		Waypoint waypoint = new Waypoint("special_stylist_" + kind.name().toLowerCase(Locale.ROOT), BlockPos.ZERO, name, color, iconId, false, Waypoint.Type.NORMAL);
		waypoint.setDisplayMode(a.displayMode != null ? a.displayMode : Waypoint.DisplayMode.LABEL_ONLY);
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setShowDistanceOverride(a.showDistance);
		waypoint.setLabelComposition(LabelCompositions.deepCopy(a.labelComposition));
		waypoint.setLabelGlobals(LabelGlobals.copy(a.labelGlobals));
		if (kind == HopliteAppearanceScreen.Kind.DEATH) {
			waypoint.setDeathWaypoint(true);
		} else if (kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP) {
			waypoint.setAutoSupplyDrop(true);
		} else if (kind == HopliteAppearanceScreen.Kind.AUTO_PICK) {
			waypoint.setAutoPickWaypoint(true);
		}
		return waypoint;
	}

	static void ensureStyle(HopliteAppearanceScreen.Kind kind, ModConfig.HopliteAppearance appearance, ModConfig config) {
		if (appearance == null || kind == null) return;
		appearance.colorRule = ModConfig.DefaultColorRule.FIXED;
		appearance.displayMode = kind == HopliteAppearanceScreen.Kind.AUTO_PICK ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY;
		appearance.labelType = Waypoint.LabelType.STYLIST;
		if (kind == HopliteAppearanceScreen.Kind.DEATH && (appearance.waypointName == null || appearance.waypointName.isBlank() || "Death".equals(appearance.waypointName))) {
			appearance.waypointName = "\u2620 <status> Death";
		}
		if (kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP && (appearance.waypointName == null || appearance.waypointName.isBlank() || "Supply Drop".equals(appearance.waypointName))) {
			appearance.waypointName = "Supply Drop <#>";
		}
		if (appearance.labelComposition == null) {
			appearance.labelComposition = defaultComposition(kind);
		}
		if (appearance.labelGlobals == null) {
			appearance.labelGlobals = defaultGlobals(kind, config);
		}
	}

	static LabelComposition defaultComposition(HopliteAppearanceScreen.Kind kind) {
		LabelComposition comp = BuiltInPresets.compositionFor("builtin.icon");
		if (comp == null) {
			comp = LabelCompositions.defaultComposition();
		}
		if (comp.icon != null) {
			comp.icon.source = IconElement.Source.FIRST_LETTER;
			comp.icon.customIconFile = "";
			comp.icon.iconId = "minecraft:grass_block";
			comp.icon.capitalizeInitial = true;
			if (kind == HopliteAppearanceScreen.Kind.AUTO_PICK) {
				comp.icon.source = IconElement.Source.CUSTOM;
				comp.icon.customIconFile = "autopick.png";
			} else if (kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP) {
				comp.icon.source = IconElement.Source.CUSTOM;
				comp.icon.customIconFile = "supply_drop.png";
			}
		}
		return comp;
	}

	static LabelComposition presetComposition(
		HopliteAppearanceScreen.Kind kind,
		boolean specialStylistActive,
		ModConfig.HopliteAppearance appearance,
		ModConfig config
	) {
		if (specialStylistActive) {
			ModConfig.HopliteAppearance defaults = defaultAppearance(kind);
			if (defaults != null && defaults.labelComposition != null) {
				return LabelCompositions.deepCopy(defaults.labelComposition);
			}
		}
		if (appearance != null && appearance.labelComposition != null) {
			return LabelCompositions.deepCopy(appearance.labelComposition);
		}
		return defaultComposition(kind);
	}

	static LabelGlobals presetGlobals(
		HopliteAppearanceScreen.Kind kind,
		boolean specialStylistActive,
		ModConfig.HopliteAppearance appearance,
		ModConfig config
	) {
		if (specialStylistActive) {
			ModConfig.HopliteAppearance defaults = defaultAppearance(kind);
			if (defaults != null && defaults.labelGlobals != null) {
				return LabelGlobals.copy(defaults.labelGlobals);
			}
		}
		if (appearance != null && appearance.labelGlobals != null) {
			return LabelGlobals.copy(appearance.labelGlobals);
		}
		return defaultGlobals(kind, config);
	}

	static LabelGlobals defaultGlobals(HopliteAppearanceScreen.Kind kind, ModConfig config) {
		LabelGlobals globals = BuiltInPresets.globalsFor("builtin.icon");
		if (globals == null) {
			globals = LabelGlobals.fromConfig(config);
		}
		if (kind == HopliteAppearanceScreen.Kind.AUTO_PICK) {
			globals.labelFadeStartBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_START_BLOCKS;
			globals.labelFadeEndBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_END_BLOCKS;
		} else if (kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP) {
			globals.labelFadeStartBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_START_BLOCKS;
			globals.labelFadeEndBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_END_BLOCKS;
		} else if (kind == HopliteAppearanceScreen.Kind.DEATH) {
			globals.labelFadeStartBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.DEATH_LABEL_FADE_START_BLOCKS;
			globals.labelFadeEndBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS;
		}
		return globals;
	}

	static void persistSpecialStylistWaypoint(
		HopliteAppearanceScreen.Kind kind,
		Waypoint waypoint,
		boolean specialStylistActive,
		ModConfig config
	) {
		ModConfig.HopliteAppearance appearance = appearance(kind, config);
		if (appearance == null || waypoint == null) return;
		LabelComposition oldComp = appearance.labelComposition != null ? LabelCompositions.deepCopy(appearance.labelComposition) : null;
		LabelGlobals oldGlobals = appearance.labelGlobals != null ? LabelGlobals.copy(appearance.labelGlobals) : null;
		appearance.colorRule = ModConfig.DefaultColorRule.FIXED;
		appearance.fixedColorRgb = waypoint.getColor() & 0xFFFFFF;
		if (!specialStylistActive) {
			appearance.waypointName = waypoint.getName() != null ? waypoint.getName() : "";
		} else if (appearance.waypointName == null || appearance.waypointName.isBlank()) {
			appearance.waypointName = waypoint.getName() != null ? waypoint.getName() : "";
		}
		appearance.displayMode = waypoint.getDisplayMode() != null ? waypoint.getDisplayMode() : Waypoint.DisplayMode.LABEL_ONLY;
		appearance.labelType = Waypoint.LabelType.STYLIST;
		appearance.showDistance = waypoint.getShowDistanceOverride() == null || waypoint.getShowDistanceOverride();
		appearance.labelComposition = waypoint.hasLabelComposition()
			? LabelCompositions.deepCopy(waypoint.getLabelComposition())
			: defaultComposition(kind);
		appearance.labelGlobals = waypoint.hasLabelGlobals()
			? LabelGlobals.copy(waypoint.getLabelGlobals())
			: defaultGlobals(kind, config);
		if (appearance.labelGlobals != null) {
			appearance.labelFadeStartBlocks = appearance.labelGlobals.labelFadeStartBlocks;
			appearance.labelFadeEndBlocks = appearance.labelGlobals.labelFadeEndBlocks;
		}
		if (appearance.labelComposition != null && appearance.labelComposition.icon != null) {
			appearance.customIconFile = appearance.labelComposition.icon.customIconFile != null ? appearance.labelComposition.icon.customIconFile : "";
			appearance.iconId = appearance.labelComposition.icon.iconId != null ? appearance.labelComposition.icon.iconId : "";
		}
		clearStaleBakedCopies(kind, oldComp, oldGlobals);
		WaypointsClient.saveConfig();
	}

	static String previewName(HopliteAppearanceScreen.Kind kind, String template) {
		String value = template != null && !template.isBlank() ? template : switch (kind) {
			case AUTO_PICK -> "AutoPick";
			case DEATH -> "\u2620 <status> Death";
			case SUPPLY_DROP -> "Supply Drop <#>";
		};
		if (kind == HopliteAppearanceScreen.Kind.DEATH) {
			value = value.replace("<status>", "Latest").replace("<#>", "1");
		} else if (kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP) {
			value = value.replace("<#>", "1");
		}
		return value;
	}

	static boolean matchesWaypoint(HopliteAppearanceScreen.Kind kind, Waypoint waypoint) {
		if (kind == null || waypoint == null) return false;
		return switch (kind) {
			case AUTO_PICK -> waypoint.isAutoPickWaypoint() || WaypointsClient.isAutoPickWaypoint(waypoint);
			case DEATH -> waypoint.isDeathWaypoint();
			case SUPPLY_DROP -> waypoint.isAutoSupplyDrop();
		};
	}

	static HopliteAppearanceScreen.Kind kindForWaypoint(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
			return null;
		}
		if (waypoint.isDeathWaypoint()) {
			return HopliteAppearanceScreen.Kind.DEATH;
		}
		if (waypoint.isAutoSupplyDrop()) {
			return HopliteAppearanceScreen.Kind.SUPPLY_DROP;
		}
		if (waypoint.isAutoPickWaypoint() || WaypointsClient.isAutoPickWaypoint(waypoint)) {
			return HopliteAppearanceScreen.Kind.AUTO_PICK;
		}
		return null;
	}

	static void clearStaleBakedCopies(HopliteAppearanceScreen.Kind kind, LabelComposition oldComp, LabelGlobals oldGlobals) {
		if (kind == null || WaypointsClient.waypointManager == null) return;
		boolean changed = false;
		for (Waypoint waypoint : WaypointsClient.waypointManager.getInternal()) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL || !matchesWaypoint(kind, waypoint)) continue;
			if (oldComp != null && waypoint.hasLabelComposition() && LabelCompositions.equals(waypoint.getLabelComposition(), oldComp)) {
				waypoint.clearLabelComposition();
				waypoint.setLabelType(Waypoint.LabelType.STYLIST);
				changed = true;
			}
			if (oldGlobals != null && waypoint.hasLabelGlobals() && LabelGlobals.equals(waypoint.getLabelGlobals(), oldGlobals)) {
				waypoint.clearLabelGlobals();
				waypoint.setLabelType(Waypoint.LabelType.STYLIST);
				changed = true;
			}
		}
		if (changed) {
			WaypointsClient.saveWaypoints();
		}
	}

	static boolean supportsDeleteOnArrival(Waypoint waypoint) {
		return waypoint != null
			&& (waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || WaypointsClient.isAutoPickWaypoint(waypoint));
	}

	static boolean deleteOnArrival(Waypoint waypoint, ModConfig config) {
		if (waypoint == null) return true;
		if (waypoint.isDeathWaypoint()) {
			return waypoint.isDeleteOnArrival();
		}
		if (waypoint.hasDeleteOnArrivalOverride()) {
			return waypoint.isDeleteOnArrival();
		}
		if (config == null) return true;
		if (waypoint.isAutoSupplyDrop()) {
			return config.hopliteSupplyDropDeleteOnArrivalDefault == null || config.hopliteSupplyDropDeleteOnArrivalDefault;
		}
		return config.hopliteAutoPickDeleteOnArrivalDefault == null || config.hopliteAutoPickDeleteOnArrivalDefault;
	}

	static void setDeleteOnArrival(Waypoint waypoint, boolean enabled, boolean specialStylistActive, Runnable onSave) {
		if (waypoint == null || !supportsDeleteOnArrival(waypoint)) return;
		waypoint.setDeleteOnArrivalOverride(enabled);
		if (!waypoint.isAutoPickWaypoint() && WaypointsClient.isAutoPickWaypoint(waypoint)) {
			waypoint.setAutoPickWaypoint(true);
		}
		if (!specialStylistActive) {
			WaypointsClient.saveWaypoints();
		}
		if (onSave != null) {
			onSave.run();
		}
	}
}







