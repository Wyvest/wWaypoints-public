package com.wwaypoints.render;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Collections;
import java.util.List;

/** Public facade for composed-label layout and rendering. */
public final class LabelCompositionRenderer {
	private LabelCompositionRenderer() {
	}

	public static final class CompositionRect {
		public final float x;
		public final float y;
		public final float w;
		public final float h;

		CompositionRect(float x, float y, float w, float h) {
			this.x = x;
			this.y = y;
			this.w = Math.max(0.001F, w);
			this.h = Math.max(0.001F, h);
		}

		public float right() { return this.x + this.w; }

		public float bottom() { return this.y + this.h; }
	}

	public static final class CompositionElementLayout {
		public final String kind;
		public final int index;
		public final Object element;
		public final CompositionRect bgRect;
		public final CompositionRect contentRect;
		public final float drawX;
		public final float drawY;
		public final int textDrawX;
		public final int textDrawY;
		public final float centerX;
		public final float centerY;
		public final float naturalCenterY;
		public final float contentScale;
		public final String text;
		public final boolean blockIcon;
		public final boolean fitInsideCell;
		public final float fitScale;
		public final float fitTranslateX;
		public final float fitTranslateY;

		CompositionElementLayout(
			String kind, int index, Object element, CompositionRect bgRect, CompositionRect contentRect,
			float drawX, float drawY, int textDrawX, int textDrawY, float centerX, float centerY,
			float naturalCenterY, float contentScale, String text, boolean blockIcon,
			boolean fitInsideCell, float fitScale, float fitTranslateX, float fitTranslateY
		) {
			this.kind = kind;
			this.index = index;
			this.element = element;
			this.bgRect = bgRect;
			this.contentRect = contentRect;
			this.drawX = drawX;
			this.drawY = drawY;
			this.textDrawX = textDrawX;
			this.textDrawY = textDrawY;
			this.centerX = centerX;
			this.centerY = centerY;
			this.naturalCenterY = naturalCenterY;
			this.contentScale = contentScale;
			this.text = text;
			this.blockIcon = blockIcon;
			this.fitInsideCell = fitInsideCell;
			this.fitScale = fitScale;
			this.fitTranslateX = fitTranslateX;
			this.fitTranslateY = fitTranslateY;
		}
	}

	public static final class CompositionLayout {
		public final List<CompositionElementLayout> elements;
		public final float totalH;
		private final CompositionElementLayout[] byIndex = new CompositionElementLayout[4];

		CompositionLayout(List<CompositionElementLayout> elements, float totalH) {
			this.elements = Collections.unmodifiableList(elements);
			this.totalH = totalH;
			for (CompositionElementLayout element : elements) {
				if (element != null && element.index >= 0 && element.index < this.byIndex.length) {
					this.byIndex[element.index] = element;
				}
			}
		}

		public CompositionElementLayout elementForKind(String kind) {
			int index = LabelCompositionElementAccess.kindIndex(kind);
			return index >= 0 ? this.byIndex[index] : null;
		}
	}

	public static void renderCompositionPreview(
		GuiGraphics graphics, Font font, Minecraft minecraft, ModConfig config, LabelComposition composition,
		Waypoint waypoint, float screenX, float screenY, int distanceBlocks, float iconScale
	) {
		if (graphics != null && config != null && composition != null) {
			drawLabelComposition(graphics, font, minecraft, config, composition, waypoint, distanceBlocks,
				1.0F, iconScale, screenX, screenY, 1.0F, 1.0F);
		}
	}

	public static CompositionLayout layoutLabelComposition(
		Font font, ModConfig config, LabelComposition composition, Waypoint waypoint, int distanceBlocks
	) {
		return LabelCompositionLayoutEngine.layout(font, config, composition, waypoint, distanceBlocks, distanceBlocks);
	}

	public static void drawLabelComposition(
		GuiGraphics graphics, Font font, Minecraft minecraft, ModConfig config, LabelComposition composition,
		Waypoint waypoint, double exactDistanceBlocks, float alphaMultiplier, float globalIconScale,
		float screenX, float screenY, float fovScaleMultiplier, float angleDotProduct
	) {
		drawLabelComposition(graphics, font, minecraft, config, composition, waypoint, exactDistanceBlocks,
			alphaMultiplier, globalIconScale, screenX, screenY, fovScaleMultiplier, angleDotProduct, false);
	}

	public static void drawLabelComposition(
		GuiGraphics graphics, Font font, Minecraft minecraft, ModConfig config, LabelComposition composition,
		Waypoint waypoint, double exactDistanceBlocks, float alphaMultiplier, float globalIconScale,
		float screenX, float screenY, float fovScaleMultiplier, float angleDotProduct, boolean composerPreview
	) {
		LabelCompositionDrawEngine.draw(graphics, font, minecraft, config, composition, waypoint,
			exactDistanceBlocks, alphaMultiplier, globalIconScale, screenX, screenY,
			fovScaleMultiplier, angleDotProduct, composerPreview);
	}
}
