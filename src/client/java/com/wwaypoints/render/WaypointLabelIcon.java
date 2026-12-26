package com.wwaypoints.render;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.label.CustomIcons;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** The icon a waypoint's label shows. Item and image are both null when the label shows the letter or only text. */
record WaypointLabelIcon(String letter, ItemStack item, URI image) {

	/** Null when every part of the label is hidden, so nothing is drawn. {@code images} keeps the files already looked up. */
	static WaypointLabelIcon of(Waypoint waypoint, ModConfig config, Map<String, Optional<URI>> images) {
		if (waypoint.getLabelType() == Waypoint.LabelType.STYLIST || waypoint.hasSourcePresetId() || waypoint.hasLabelComposition()) {
			LabelComposition composition = LabelPresetStore.effectiveComposition(waypoint, config);
			if (composition == null && config != null) composition = config.defaultLabelComposition;
			if (composition != null) return composition.hasAnyVisible() ? of(composition.icon, waypoint, images) : null;
		}
		if (waypoint.getLabelType() != Waypoint.LabelType.ICON || waypoint.getIconLabelMode() == Waypoint.IconLabelMode.FIRST_LETTER) {
			return letter(waypoint, config != null && config.initialAlwaysCapitalize);
		}
		String iconId = waypoint.getIconId();
		if (WaypointIcons.AUTOPICK_ICON_ID.equals(iconId)) return image(waypoint, "autopick.png", images);
		return item(waypoint, WaypointIcons.stack(iconId));
	}

	private static WaypointLabelIcon of(IconElement icon, Waypoint waypoint, Map<String, Optional<URI>> images) {
		if (icon == null || !icon.visible || icon.source == null) return letter(waypoint, false);
		return switch (icon.source) {
			case FIRST_LETTER -> letter(waypoint, icon.capitalizeInitial);
			case CUSTOM -> image(waypoint, icon.customIconFile, images);
			case BLOCK -> item(waypoint, WaypointIcons.stack(
				LabelCompositionIconDraw.resolveIconId(icon, waypoint, Minecraft.getInstance(), false)));
		};
	}

	private static WaypointLabelIcon letter(Waypoint waypoint, boolean capitalize) {
		String letter = waypoint.getFirstLetterOrW();
		return new WaypointLabelIcon(capitalize ? letter.toUpperCase(Locale.ROOT) : letter, null, null);
	}

	private static WaypointLabelIcon image(Waypoint waypoint, String file, Map<String, Optional<URI>> images) {
		URI image = images.computeIfAbsent(file, name -> Optional.ofNullable(CustomIcons.uri(name))).orElse(null);
		// Labels draw "?" for a missing image.
		return new WaypointLabelIcon(image == null ? "?" : waypoint.getFirstLetterOrW(), null, image);
	}

	private static WaypointLabelIcon item(Waypoint waypoint, ItemStack stack) {
		return new WaypointLabelIcon(waypoint.getFirstLetterOrW(), stack == null || stack.isEmpty() ? null : stack.copy(), null);
	}
}
