package com.wwaypoints.render;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.gui.Font;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Measures composition elements and arranges their background/content rectangles. */
final class LabelCompositionLayoutEngine {
	static final int BASE_ICON_PX = 16;
	private static final int BOX_GAP_PX = 3;
	private static final float SHAPE_ICON_FOOTPRINT_SCALE = 1.2F;

	private LabelCompositionLayoutEngine() {
	}

	static LabelCompositionRenderer.CompositionLayout layout(
		Font font, ModConfig config, LabelComposition composition, Waypoint waypoint,
		int distanceBlocks, double exactDistanceBlocks
	) {
		if (font == null || config == null || composition == null) {
			return new LabelCompositionRenderer.CompositionLayout(new ArrayList<>(), 0.0F);
		}

		ArrayList<PendingElement> pending = new ArrayList<>();
		List<String> order = composition.layerOrder != null ? composition.layerOrder : Collections.emptyList();
		for (String kind : order) {
			int index = LabelCompositionElementAccess.kindIndex(kind);
			if (index < 0) continue;
			Object element = composition.elementForKind(kind);
			if (!LabelCompositionElementAccess.visible(element)) continue;
			PendingElement measured = measure(element, kind, index, font, config, waypoint, distanceBlocks, exactDistanceBlocks);
			if (measured != null) pending.add(measured);
		}

		float totalHeight = 0.0F;
		float previousScale = 0.0F;
		for (int i = 0; i < pending.size(); i++) {
			PendingElement element = pending.get(i);
			if (i > 0) totalHeight += BOX_GAP_PX * Math.max(0.01F, Math.min(previousScale, element.contentScale));
			totalHeight += element.bgH;
			previousScale = element.contentScale;
		}

		ArrayList<LabelCompositionRenderer.CompositionElementLayout> elements = new ArrayList<>();
		float cursorY = -totalHeight / 2.0F;
		previousScale = 0.0F;
		for (int i = 0; i < pending.size(); i++) {
			PendingElement measured = pending.get(i);
			if (i > 0) cursorY += BOX_GAP_PX * Math.max(0.01F, Math.min(previousScale, measured.contentScale));
			float naturalCenterY = cursorY + measured.bgH / 2.0F;
			float centerX = composition.groupOffsetX + LabelCompositionElementAccess.offsetX(measured.element);
			float centerY = naturalCenterY + composition.groupOffsetY + LabelCompositionElementAccess.offsetY(measured.element);
			float bgX = centerX - measured.bgW / 2.0F;
			float bgY = centerY - measured.bgH / 2.0F;
			float contentX = bgX + (measured.bgW - measured.contentW) / 2.0F;
			float contentY = bgY + (measured.bgH - measured.contentH) / 2.0F;
			elements.add(new LabelCompositionRenderer.CompositionElementLayout(
				measured.kind, measured.index, measured.element,
				new LabelCompositionRenderer.CompositionRect(bgX, bgY, measured.bgW, measured.bgH),
				new LabelCompositionRenderer.CompositionRect(contentX, contentY, measured.contentW, measured.contentH),
				contentX, contentY, measured.textDrawX, measured.textDrawY, centerX, centerY,
				naturalCenterY, measured.contentScale, measured.text, measured.blockIcon,
				measured.fitInsideCell, measured.fitScale, measured.fitTranslateX, measured.fitTranslateY
			));
			cursorY += measured.bgH;
			previousScale = measured.contentScale;
		}
		return new LabelCompositionRenderer.CompositionLayout(elements, totalHeight);
	}

	private static PendingElement measure(
		Object element, String kind, int index, Font font, ModConfig config, Waypoint waypoint,
		int distanceBlocks, double exactDistanceBlocks
	) {
		if (element == null) return null;
		ElementStyle style = LabelCompositionElementAccess.style(element);
		int paddingPercent = style != null ? Mth.clamp(style.paddingPercent, 0, 100) : 10;
		float contentScale = LabelCompositionElementAccess.contentScale(config, waypoint, kind, element);

		if ("shape".equals(kind) && element instanceof ShapeElement shape) {
			LabelGlobals globals = LabelPresetStore.effectiveGlobals(waypoint);
			float baseScale = globals != null ? globals.labelContentScale : config.labelContentScale;
			float scaleX = Mth.clamp(baseScale * LabelCompositionElementAccess.visualScale(shape.scaleX) * SHAPE_ICON_FOOTPRINT_SCALE, 0.1F, 8.0F);
			float scaleY = Mth.clamp(baseScale * LabelCompositionElementAccess.visualScale(shape.scaleY) * SHAPE_ICON_FOOTPRINT_SCALE, 0.1F, 8.0F);
			float fillW = Math.max(0.001F, BASE_ICON_PX * scaleX);
			float fillH = Math.max(0.001F, BASE_ICON_PX * scaleY);
			float outline = LabelCompositionShapeDraw.outlineThickness(shape, fillW, fillH);
			float outerW = fillW + outline * 2.0F;
			float outerH = fillH + outline * 2.0F;
			int rotation = ((shape.rotationDeg % 360) + 360) % 360;
			boolean swap = rotation == 90 || rotation == 270;
			return new PendingElement(kind, index, element,
				Math.max(0.001F, swap ? outerH : outerW), Math.max(0.001F, swap ? outerW : outerH),
				Math.max(0.001F, swap ? fillH : fillW), Math.max(0.001F, swap ? fillW : fillH),
				contentScale, "", false, 0, 0, false, 1.0F, 0.0F, 0.0F);
		}

		if ("icon".equals(kind) && element instanceof IconElement icon && icon.source != IconElement.Source.FIRST_LETTER) {
			float contentW = scaledPixels(BASE_ICON_PX, contentScale);
			float contentH = scaledPixels(BASE_ICON_PX, contentScale);
			float padding = scaledPadding(paddingPercent, contentScale, BASE_ICON_PX);
			float outline = outlinePixels(style, contentScale);
			return new PendingElement(kind, index, element,
				Math.max(0.001F, contentW + padding * 2.0F + outline * 2.0F),
				Math.max(0.001F, contentH + padding * 2.0F + outline * 2.0F),
				contentW, contentH, contentScale, "", true, 0, 0, false, 1.0F, 0.0F, 0.0F);
		}

		String text = LabelCompositionElementAccess.text(element, kind, waypoint, distanceBlocks, exactDistanceBlocks);
		if (text == null) text = "";
		TextInkBounds ink = TextInkMetrics.measureTextInkBounds(font, text, LabelCompositionElementAccess.visibleTextShadow(style));
		if ("icon".equals(kind) && element instanceof IconElement icon && icon.source == IconElement.Source.FIRST_LETTER) {
			boolean asciiMetrics = asciiOnly(text);
			int inkW = Math.max(1, asciiMetrics ? ink.width() : font.width(text));
			int inkH = Math.max(1, asciiMetrics ? ink.height() : font.lineHeight);
			float fitScale = FirstLetterIconMath.fitScale(BASE_ICON_PX, inkW, inkH, font.lineHeight);
			float visibleW = fitScale * inkW;
			float visibleH = fitScale * inkH;
			float cellW = icon.squareBackground ? BASE_ICON_PX : visibleW;
			float cellH = icon.squareBackground ? BASE_ICON_PX : visibleH;
			float scale = Mth.clamp(contentScale, 0.1F, 8.0F);
			float contentW = Math.max(0.001F, cellW * scale);
			float contentH = Math.max(0.001F, cellH * scale);
			float padding = scaledPadding(paddingPercent, contentScale, BASE_ICON_PX);
			float outline = outlinePixels(style, contentScale);
			return new PendingElement(kind, index, element,
				Math.max(0.001F, contentW + padding * 2.0F + outline * 2.0F),
				Math.max(0.001F, contentH + padding * 2.0F + outline * 2.0F),
				contentW, contentH, contentScale, text, false,
				asciiMetrics ? -ink.left : 0, asciiMetrics ? -ink.top : 0, true, fitScale,
				icon.squareBackground ? (BASE_ICON_PX - visibleW) * 0.5F : 0.0F,
				icon.squareBackground ? (BASE_ICON_PX - visibleH) * 0.5F : 0.0F);
		}

		boolean textLike = "text".equals(kind) || "distance".equals(kind);
		float effectiveScale = textLike
			? contentScale * TextInkMetrics.normalizeToHeight(BASE_ICON_PX, TextInkMetrics.referenceLineHeight(font))
			: contentScale;
		float contentW = scaledPixels(ink.width(), effectiveScale);
		float contentH = scaledPixels(ink.height(), effectiveScale);
		int paddingReferenceHeight = textLike ? Math.max(1, font.lineHeight) : ink.height();
		float padding = scaledPadding(paddingPercent, effectiveScale, paddingReferenceHeight);
		float bgW = Math.max(0.001F, contentW + padding * 2.0F);
		float bgH = Math.max(0.001F, contentH + padding * 2.0F);
		if (textLike) bgH = Math.max(bgH, scaledPixels(BASE_ICON_PX, contentScale) + padding * 2.0F);
		if ("icon".equals(kind) && element instanceof IconElement icon && icon.squareBackground) {
			bgW = bgH = Math.max(bgW, bgH);
		}
		float outline = outlinePixels(style, contentScale);
		return new PendingElement(kind, index, element, bgW + outline * 2.0F, bgH + outline * 2.0F,
			contentW, contentH, effectiveScale, text, false, -ink.left, -ink.top,
			false, 1.0F, 0.0F, 0.0F);
	}

	static float outlinePixels(ElementStyle style, float scale) {
		if (style == null || !style.outlineEnabled) return 0.0F;
		float percent = Mth.clamp(style.outlineThicknessPercent / 100.0F, 0.0F, 1.0F);
		return Math.max(0.0F, percent * 0.2F * BASE_ICON_PX * Mth.clamp(scale, 0.1F, 8.0F));
	}

	private static float scaledPixels(int rawPixels, float scale) {
		return Math.max(0.001F, Math.max(1, rawPixels) * Mth.clamp(scale, 0.1F, 8.0F));
	}

	private static float scaledPadding(int paddingPercent, float scale, int contentUnitPixels) {
		return Math.max(0.0F, (Mth.clamp(paddingPercent, 0, 100) / 100.0F)
			* Math.max(1, contentUnitPixels) * Mth.clamp(scale, 0.1F, 8.0F));
	}

	private static boolean asciiOnly(String text) {
		if (text == null) return true;
		for (int i = 0; i < text.length();) {
			int codePoint = text.codePointAt(i);
			if (codePoint < 0 || codePoint >= 128) return false;
			i += Character.charCount(codePoint);
		}
		return true;
	}

	private record PendingElement(
		String kind, int index, Object element, float bgW, float bgH, float contentW, float contentH,
		float contentScale, String text, boolean blockIcon, int textDrawX, int textDrawY,
		boolean fitInsideCell, float fitScale, float fitTranslateX, float fitTranslateY
	) {}
}
