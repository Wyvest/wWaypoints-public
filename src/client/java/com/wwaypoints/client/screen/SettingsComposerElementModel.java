package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.AngleVisibility;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import net.minecraft.util.Mth;

final class SettingsComposerElementModel {
	private SettingsComposerElementModel() {
	}

	static boolean visible(Object element) {
		if (element instanceof IconElement icon) {
			return icon.visible;
		}
		if (element instanceof TextElement text) {
			return text.visible;
		}
		if (element instanceof DistanceElement distance) {
			return distance.visible;
		}
		return element instanceof ShapeElement shape && shape.visible;
	}

	static void setVisible(Object element, boolean visible) {
		if (element instanceof IconElement icon) {
			icon.visible = visible;
		}
		if (element instanceof TextElement text) {
			text.visible = visible;
		}
		if (element instanceof DistanceElement distance) {
			distance.visible = visible;
		}
		if (element instanceof ShapeElement shape) {
			shape.visible = visible;
		}
	}

	static float contentScale(ModConfig cfg, String kind, Object element) {
		if (cfg == null || element == null) return 1.0F;
		float base = "distance".equals(kind) ? cfg.distanceContentScale : cfg.labelContentScale;
		return Mth.clamp(base * scale(element), 0.1F, 8.0F);
	}

	static float scale(Object element) {
		if (element instanceof IconElement icon) {
			return icon.scale;
		}
		if (element instanceof TextElement text) {
			return text.scale;
		}
		if (element instanceof DistanceElement distance) {
			return distance.scale;
		}
		return element instanceof ShapeElement shape ? shape.scaleX : 1.0F;
	}

	static float scaleY(Object element) {
		if (element instanceof ShapeElement shape) {
			return shape.scaleY;
		}
		return scale(element);
	}

	static void setScale(Object element, float scale, float min, float max) {
		float clamped = Mth.clamp(scale, min, max);
		if (element instanceof IconElement icon) {
			icon.scale = clamped;
		}
		if (element instanceof TextElement text) {
			text.scale = clamped;
		}
		if (element instanceof DistanceElement distance) {
			distance.scale = clamped;
		}
		if (element instanceof ShapeElement shape) {
			shape.scaleX = clamped;
			shape.scaleY = clamped;
		}
	}

	static void setShapeScale(ShapeElement shape, float sx, float sy, float min, float max) {
		shape.scaleX = Mth.clamp(sx, min, max);
		shape.scaleY = Mth.clamp(sy, min, max);
	}

	static float offsetX(Object element) {
		if (element instanceof IconElement icon) {
			return icon.offsetX;
		}
		if (element instanceof TextElement text) {
			return text.offsetX;
		}
		if (element instanceof DistanceElement distance) {
			return distance.offsetX;
		}
		return element instanceof ShapeElement shape ? shape.offsetX : 0.0F;
	}

	static float offsetY(Object element) {
		if (element instanceof IconElement icon) {
			return icon.offsetY;
		}
		if (element instanceof TextElement text) {
			return text.offsetY;
		}
		if (element instanceof DistanceElement distance) {
			return distance.offsetY;
		}
		return element instanceof ShapeElement shape ? shape.offsetY : 0.0F;
	}

	static void setOffsets(Object element, float x, float y) {
		if (element instanceof IconElement icon) {
			icon.offsetX = x;
			icon.offsetY = y;
		}
		if (element instanceof TextElement text) {
			text.offsetX = x;
			text.offsetY = y;
		}
		if (element instanceof DistanceElement distance) {
			distance.offsetX = x;
			distance.offsetY = y;
		}
		if (element instanceof ShapeElement shape) {
			shape.offsetX = x;
			shape.offsetY = y;
		}
	}

	static ElementStyle style(Object element) {
		if (element instanceof IconElement icon) {
			return icon.style;
		}
		if (element instanceof TextElement text) {
			return text.style;
		}
		if (element instanceof DistanceElement distance) {
			return distance.style;
		}
		return element instanceof ShapeElement shape ? shape.style : new ElementStyle();
	}

	static boolean hasPreviewColorUsers(LabelComposition comp) {
		if (comp == null) {
			return false;
		}
		for (String kind : new String[]{"icon", "text", "distance"}) {
			Object element = comp.elementForKind(kind);
			ElementStyle style = element != null ? style(element) : null;
			if (style != null && (style.coloredFill || style.coloredOutline)) {
				return true;
			}
		}
		ShapeElement shape = comp.shape;
		return shape != null && (shape.coloredFill || shape.coloredOutline);
	}

	static AngleVisibility angleVisibility(Object element) {
		if (element instanceof IconElement icon) {
			return icon.angleVisibility;
		}
		if (element instanceof TextElement text) {
			return text.angleVisibility;
		}
		if (element instanceof DistanceElement distance) {
			return distance.angleVisibility;
		}
		return element instanceof ShapeElement shape ? shape.angleVisibility : new AngleVisibility();
	}

	static boolean hideWhenNear(Object element) {
		if (element instanceof IconElement icon) {
			return icon.hideWhenNear;
		}
		if (element instanceof TextElement text) {
			return text.hideWhenNear;
		}
		if (element instanceof DistanceElement distance) {
			return distance.hideWhenNear;
		}
		return element instanceof ShapeElement shape && shape.hideWhenNear;
	}

	static void setHideWhenNear(Object element, boolean value) {
		if (element instanceof IconElement icon) {
			icon.hideWhenNear = value;
		}
		if (element instanceof TextElement text) {
			text.hideWhenNear = value;
		}
		if (element instanceof DistanceElement distance) {
			distance.hideWhenNear = value;
		}
		if (element instanceof ShapeElement shape) {
			shape.hideWhenNear = value;
		}
	}

	static boolean showOnlyWhenFacing(Object element) {
		if (element instanceof IconElement icon) {
			return icon.showOnlyWhenFacing;
		}
		if (element instanceof TextElement text) {
			return text.showOnlyWhenFacing;
		}
		if (element instanceof DistanceElement distance) {
			return distance.showOnlyWhenFacing;
		}
		return element instanceof ShapeElement shape && shape.showOnlyWhenFacing;
	}

	static void setShowOnlyWhenFacing(Object element, boolean value) {
		if (element instanceof IconElement icon) {
			icon.showOnlyWhenFacing = value;
		}
		if (element instanceof TextElement text) {
			text.showOnlyWhenFacing = value;
		}
		if (element instanceof DistanceElement distance) {
			distance.showOnlyWhenFacing = value;
		}
		if (element instanceof ShapeElement shape) {
			shape.showOnlyWhenFacing = value;
		}
	}
}







