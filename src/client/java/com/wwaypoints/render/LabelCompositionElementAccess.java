package com.wwaypoints.render;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.AngleVisibility;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.util.Mth;

import java.util.Locale;

/** Type-safe access to the four composition element variants. */
final class LabelCompositionElementAccess {
	private static final float ELEMENT_SCALE_BASELINE = 0.7F;
	private static final float ELEMENT_SCALE_MIN = 0.25F;
	private static final float ELEMENT_SCALE_MAX = 2.0F;
	private static final float FACING_FADE_ANGLE_DEG = 5.0F;
	private static final float FACING_HIDE_ANGLE_DEG = 9.0F;

	private LabelCompositionElementAccess() {
	}

	static int kindIndex(String kind) {
		return switch (kind) {
			case "icon" -> 0;
			case "text" -> 1;
			case "distance" -> 2;
			case "shape" -> 3;
			default -> -1;
		};
	}

	static boolean visible(Object element) {
		if (element instanceof IconElement icon) return icon.visible;
		if (element instanceof TextElement text) return text.visible;
		if (element instanceof DistanceElement distance) return distance.visible;
		return element instanceof ShapeElement shape && shape.visible;
	}

	static boolean hideWhenNear(Object element) {
		if (element instanceof IconElement icon) return icon.hideWhenNear;
		if (element instanceof TextElement text) return text.hideWhenNear;
		if (element instanceof DistanceElement distance) return distance.hideWhenNear;
		return element instanceof ShapeElement shape && shape.hideWhenNear;
	}

	static boolean showOnlyWhenFacing(Object element) {
		if (element instanceof IconElement icon) return icon.showOnlyWhenFacing;
		if (element instanceof TextElement text) return text.showOnlyWhenFacing;
		if (element instanceof DistanceElement distance) return distance.showOnlyWhenFacing;
		return element instanceof ShapeElement shape && shape.showOnlyWhenFacing;
	}

	static float offsetX(Object element) {
		if (element instanceof IconElement icon) return icon.offsetX;
		if (element instanceof TextElement text) return text.offsetX;
		if (element instanceof DistanceElement distance) return distance.offsetX;
		return element instanceof ShapeElement shape ? shape.offsetX : 0.0F;
	}

	static float offsetY(Object element) {
		if (element instanceof IconElement icon) return icon.offsetY;
		if (element instanceof TextElement text) return text.offsetY;
		if (element instanceof DistanceElement distance) return distance.offsetY;
		return element instanceof ShapeElement shape ? shape.offsetY : 0.0F;
	}

	static ElementStyle style(Object element) {
		if (element instanceof IconElement icon) return icon.style;
		if (element instanceof TextElement text) return text.style;
		if (element instanceof DistanceElement distance) return distance.style;
		return element instanceof ShapeElement shape ? shape.style : null;
	}

	static AngleVisibility angleVisibility(Object element) {
		if (element instanceof IconElement icon) return icon.angleVisibility;
		if (element instanceof TextElement text) return text.angleVisibility;
		if (element instanceof DistanceElement distance) return distance.angleVisibility;
		return element instanceof ShapeElement shape ? shape.angleVisibility : null;
	}

	static float contentScale(ModConfig config, Waypoint waypoint, String kind, Object element) {
		if (config == null || element == null) return 1.0F;
		LabelGlobals globals = LabelPresetStore.effectiveGlobals(waypoint);
		float base = "distance".equals(kind)
			? (globals != null ? globals.distanceContentScale : config.distanceContentScale)
			: (globals != null ? globals.labelContentScale : config.labelContentScale);
		float elementScale = 1.0F;
		if (element instanceof IconElement icon) elementScale = icon.scale;
		else if (element instanceof TextElement text) elementScale = text.scale;
		else if (element instanceof DistanceElement distance) elementScale = distance.scale;
		else if (element instanceof ShapeElement shape) elementScale = Math.max(shape.scaleX, shape.scaleY);
		return Mth.clamp(base * visualScale(elementScale), 0.25F, 8.0F);
	}

	static float visualScale(float userScale) {
		return Mth.clamp(userScale, ELEMENT_SCALE_MIN, ELEMENT_SCALE_MAX) * ELEMENT_SCALE_BASELINE;
	}

	static float angleAlpha(AngleVisibility visibility, float dotProduct) {
		if (visibility == null || !visibility.enabled) return 1.0F;
		float angle = angleDegrees(dotProduct);
		if (angle >= visibility.hideAngleDeg) return 0.0F;
		return angle <= visibility.fadeAngleDeg ? 1.0F
			: 1.0F - (angle - visibility.fadeAngleDeg) / Math.max(1.0F, visibility.hideAngleDeg - visibility.fadeAngleDeg);
	}

	static float facingOnlyAlpha(Object element, float dotProduct) {
		if (!showOnlyWhenFacing(element)) return 1.0F;
		float angle = angleDegrees(dotProduct);
		if (angle >= FACING_HIDE_ANGLE_DEG) return 0.0F;
		if (angle <= FACING_FADE_ANGLE_DEG) return 1.0F;
		return 1.0F - (angle - FACING_FADE_ANGLE_DEG) / (FACING_HIDE_ANGLE_DEG - FACING_FADE_ANGLE_DEG);
	}

	static String text(Object element, String kind, Waypoint waypoint, int distanceBlocks, double exactDistanceBlocks) {
		if ("distance".equals(kind)) {
			if (element instanceof DistanceElement distance && !distance.shortenDistance) {
				double value = Math.max(0.0, Double.isFinite(exactDistanceBlocks) ? exactDistanceBlocks : 0.0);
				return value < 20.0 ? String.format(Locale.ROOT, "[%.1fm]", value) : "[" + Math.round(value) + "m]";
			}
			return waypoint != null ? waypoint.getDistanceLabel(distanceBlocks) : distanceBlocks + "m";
		}
		if ("text".equals(kind) && element instanceof TextElement text) {
			return text.source == TextElement.Source.LITERAL
				? (text.literalText != null ? text.literalText : "")
				: (waypoint != null ? waypoint.getBoxTextOrPositionLabel() : "Waypoint");
		}
		if ("icon".equals(kind) && element instanceof IconElement icon) {
			String letter = waypoint != null ? waypoint.getFirstLetterOrW() : "W";
			if (letter == null || letter.isEmpty()) letter = "W";
			return icon.capitalizeInitial ? letter.toUpperCase(Locale.ROOT) : letter;
		}
		return "";
	}

	static boolean visibleTextShadow(ElementStyle style) {
		return style == null || (style.shadowEnabled && style.shadowOpacityPercent > 0);
	}

	private static float angleDegrees(float dotProduct) {
		return (float) Math.toDegrees(Math.acos(Mth.clamp(dotProduct, -1.0F, 1.0F)));
	}
}
