package com.wwaypoints.render;

import com.mojang.blaze3d.opengl.GlSampler;
import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointFadeDefaults;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.ResolvedWaypointSettings;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.AngleVisibility;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.mixin.GameRendererAccessor;
import com.wwaypoints.client.mixin.GuiGraphicsAccessor;
import com.wwaypoints.wWaypointsClient;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.gui.render.state.GuiItemRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;


public final class LabelCompositionRenderer {
	private static final int BASE_ICON_PX = 16;
	private static final int BOX_GAP_PX = 3;
	private static final float NORM_TEXT = 16.0F / 9.0F;
	private static final float SHAPE_ICON_FOOTPRINT_SCALE = 1.2F;
	private static final float COMPOSITION_ELEMENT_SCALE_BASELINE = 0.7F;
	private static final float COMPOSITION_ELEMENT_SCALE_MIN = 0.25F;
	private static final float COMPOSITION_ELEMENT_SCALE_MAX = 2.0F;
	private static final float LAYER_FACING_FADE_ANGLE_DEG = 5.0F;
	private static final float LAYER_FACING_HIDE_ANGLE_DEG = 9.0F;

	public static final class CompositionRect {
		public final float x;
		public final float y;
		public final float w;
		public final float h;

		private CompositionRect(float x, float y, float w, float h) {
			this.x = x;
			this.y = y;
			this.w = Math.max(0.001F, w);
			this.h = Math.max(0.001F, h);
		}

		public float right() {
			return this.x + this.w;
		}

		public float bottom() {
			return this.y + this.h;
		}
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

		private CompositionElementLayout(
			String kind,
			int index,
			Object element,
			CompositionRect bgRect,
			CompositionRect contentRect,
			float drawX,
			float drawY,
			int textDrawX,
			int textDrawY,
			float centerX,
			float centerY,
			float naturalCenterY,
			float contentScale,
			String text,
			boolean blockIcon,
			boolean fitInsideCell,
			float fitScale,
			float fitTranslateX,
			float fitTranslateY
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

		private CompositionLayout(List<CompositionElementLayout> elements, float totalH) {
			this.elements = Collections.unmodifiableList(elements);
			this.totalH = totalH;
			for (CompositionElementLayout element : elements) {
				if (element != null && element.index >= 0 && element.index < this.byIndex.length) {
					this.byIndex[element.index] = element;
				}
			}
		}

		public CompositionElementLayout elementForKind(String kind) {
			int idx = kindIndex(kind);
			return idx >= 0 ? this.byIndex[idx] : null;
		}
	}

	private static final class PendingCompositionElement {
		private final String kind;
		private final int index;
		private final Object element;
		private final float bgW;
		private final float bgH;
		private final float contentW;
		private final float contentH;
		private final float contentScale;
		private final String text;
		private final boolean blockIcon;
		private final int textDrawX;
		private final int textDrawY;
		private final boolean fitInsideCell;
		private final float fitScale;
		private final float fitTranslateX;
		private final float fitTranslateY;

		private PendingCompositionElement(
			String kind,
			int index,
			Object element,
			float bgW,
			float bgH,
			float contentW,
			float contentH,
			float contentScale,
			String text,
			boolean blockIcon,
			int textDrawX,
			int textDrawY,
			boolean fitInsideCell,
			float fitScale,
			float fitTranslateX,
			float fitTranslateY
		) {
			this.kind = kind;
			this.index = index;
			this.element = element;
			this.bgW = bgW;
			this.bgH = bgH;
			this.contentW = contentW;
			this.contentH = contentH;
			this.contentScale = contentScale;
			this.text = text;
			this.blockIcon = blockIcon;
			this.textDrawX = textDrawX;
			this.textDrawY = textDrawY;
			this.fitInsideCell = fitInsideCell;
			this.fitScale = fitScale;
			this.fitTranslateX = fitTranslateX;
			this.fitTranslateY = fitTranslateY;
		}
	}
	// === Label Composition rendering (new path) ===

	public static void renderCompositionPreview(
		GuiGraphics g,
		Font font,
		Minecraft mc,
		ModConfig cfg,
		LabelComposition comp,
		Waypoint wp,
		float screenX,
		float screenY,
		int distanceBlocks,
		float iconScale
	) {
		if (g != null && cfg != null && comp != null) {
			drawLabelComposition(g, font, mc, cfg, comp, wp, distanceBlocks, 1.0F, iconScale, screenX, screenY, 1.0F, 1.0F);
		}
	}

	private static int kindIndex(String kind) {
		return switch (kind) {
			case "icon" -> 0;
			case "text" -> 1;
			case "distance" -> 2;
			case "shape" -> 3;
			default -> -1;
		};
	}

	private static boolean isElVisible(Object el) {
		if (el instanceof IconElement ie) {
			return ie.visible;
		} else if (el instanceof TextElement te) {
			return te.visible;
		} else if (el instanceof DistanceElement de) {
			return de.visible;
		} else {
			return el instanceof ShapeElement se ? se.visible : false;
		}
	}

	private static boolean getElHideWhenNear(Object el) {
		if (el instanceof IconElement ie) {
			return ie.hideWhenNear;
		} else if (el instanceof TextElement te) {
			return te.hideWhenNear;
		} else if (el instanceof DistanceElement de) {
			return de.hideWhenNear;
		} else {
			return el instanceof ShapeElement se && se.hideWhenNear;
		}
	}

	private static boolean getElShowOnlyWhenFacing(Object el) {
		if (el instanceof IconElement ie) {
			return ie.showOnlyWhenFacing;
		} else if (el instanceof TextElement te) {
			return te.showOnlyWhenFacing;
		} else if (el instanceof DistanceElement de) {
			return de.showOnlyWhenFacing;
		} else {
			return el instanceof ShapeElement se && se.showOnlyWhenFacing;
		}
	}

	private static float getElOffsetX(Object el) {
		if (el instanceof IconElement ie) {
			return ie.offsetX;
		} else if (el instanceof TextElement te) {
			return te.offsetX;
		} else if (el instanceof DistanceElement de) {
			return de.offsetX;
		} else {
			return el instanceof ShapeElement se ? se.offsetX : 0.0F;
		}
	}

	private static float getElOffsetY(Object el) {
		if (el instanceof IconElement ie) {
			return ie.offsetY;
		} else if (el instanceof TextElement te) {
			return te.offsetY;
		} else if (el instanceof DistanceElement de) {
			return de.offsetY;
		} else {
			return el instanceof ShapeElement se ? se.offsetY : 0.0F;
		}
	}

	private static ElementStyle getElStyle(Object el) {
		if (el instanceof IconElement ie) {
			return ie.style;
		} else if (el instanceof TextElement te) {
			return te.style;
		} else if (el instanceof DistanceElement de) {
			return de.style;
		} else {
			return el instanceof ShapeElement se ? se.style : null;
		}
	}

	private static AngleVisibility getElAngleVisibility(Object el) {
		if (el instanceof IconElement ie) {
			return ie.angleVisibility;
		} else if (el instanceof TextElement te) {
			return te.angleVisibility;
		} else if (el instanceof DistanceElement de) {
			return de.angleVisibility;
		} else {
			return el instanceof ShapeElement se ? se.angleVisibility : null;
		}
	}

	private static float elementContentScaleFor(ModConfig cfg, Waypoint wp, String kind, Object el) {
		if (cfg == null || el == null) return 1.0F;
		LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
		float base = "distance".equals(kind)
			? (globals != null ? globals.distanceContentScale : cfg.distanceContentScale)
			: (globals != null ? globals.labelContentScale : cfg.labelContentScale);
		float elScale = 1.0F;
		if (el instanceof IconElement ie) elScale = ie.scale;
		else if (el instanceof TextElement te) elScale = te.scale;
		else if (el instanceof DistanceElement de) elScale = de.scale;
		else if (el instanceof ShapeElement se) elScale = Math.max(se.scaleX, se.scaleY);
		elScale = compositionElementVisualScale(elScale);
		return Mth.clamp(base * elScale, 0.25F, 8.0F);
	}

	private static float compositionElementVisualScale(float userScale) {
		return Mth.clamp(userScale, COMPOSITION_ELEMENT_SCALE_MIN, COMPOSITION_ELEMENT_SCALE_MAX) * COMPOSITION_ELEMENT_SCALE_BASELINE;
	}

	public static CompositionLayout layoutLabelComposition(Font font, ModConfig cfg, LabelComposition comp, Waypoint wp, int distBlocks) {
		return layoutLabelComposition(font, cfg, comp, wp, distBlocks, distBlocks);
	}

	private static CompositionLayout layoutLabelComposition(Font font, ModConfig cfg, LabelComposition comp, Waypoint wp, int distBlocks, double exactDistanceBlocks) {
		if (font == null || cfg == null || comp == null) {
			return new CompositionLayout(new ArrayList<>(), 0.0F);
		}

		ArrayList<PendingCompositionElement> pending = new ArrayList<>();
		List<String> order = comp.layerOrder != null ? comp.layerOrder : Collections.emptyList();
		for (String kind : order) {
			int idx = kindIndex(kind);
			if (idx < 0) {
				continue;
			}
			Object el = comp.elementForKind(kind);
			if (!isElVisible(el)) {
				continue;
			}
			PendingCompositionElement measured = measureLayoutElement(el, kind, idx, font, cfg, wp, distBlocks, exactDistanceBlocks);
			if (measured != null) {
				pending.add(measured);
			}
		}

		float totalH = 0.0F;
		int visibleCount = 0;
		float prevCs = 0.0F;
		for (PendingCompositionElement el : pending) {
			if (visibleCount > 0) {
				totalH += BOX_GAP_PX * Math.max(0.01F, Math.min(prevCs, el.contentScale));
			}
			totalH += el.bgH;
			visibleCount++;
			prevCs = el.contentScale;
		}

		ArrayList<CompositionElementLayout> elements = new ArrayList<>();
		float cursorY = -totalH / 2.0F;
		float prevCs2 = 0.0F;
		int visCount2 = 0;
		for (PendingCompositionElement measured : pending) {
			if (visCount2 > 0) {
				cursorY += BOX_GAP_PX * Math.max(0.01F, Math.min(prevCs2, measured.contentScale));
			}
			float naturalCenterY = cursorY + measured.bgH / 2.0F;
			float centerX = comp.groupOffsetX + getElOffsetX(measured.element);
			float centerY = naturalCenterY + comp.groupOffsetY + getElOffsetY(measured.element);
			float bgX = centerX - measured.bgW / 2.0F;
			float bgY = centerY - measured.bgH / 2.0F;
			float contentX = bgX + (measured.bgW - measured.contentW) / 2.0F;
			float contentY = bgY + (measured.bgH - measured.contentH) / 2.0F;
			CompositionRect bgRect = new CompositionRect(bgX, bgY, measured.bgW, measured.bgH);
			CompositionRect contentRect = new CompositionRect(contentX, contentY, measured.contentW, measured.contentH);
			elements.add(new CompositionElementLayout(
				measured.kind,
				measured.index,
				measured.element,
				bgRect,
				contentRect,
				contentX,
				contentY,
				measured.textDrawX,
				measured.textDrawY,
				centerX,
				centerY,
				naturalCenterY,
				measured.contentScale,
				measured.text,
				measured.blockIcon,
				measured.fitInsideCell,
				measured.fitScale,
				measured.fitTranslateX,
				measured.fitTranslateY
			));
			cursorY += measured.bgH;
			prevCs2 = measured.contentScale;
			visCount2++;
		}

		return new CompositionLayout(elements, totalH);
	}

	private static PendingCompositionElement measureLayoutElement(Object el, String kind, int idx, Font font, ModConfig cfg, Waypoint wp, int distBlocks, double exactDistanceBlocks) {
		if (el == null) {
			return null;
		}
		ElementStyle style = getElStyle(el);
		int padPercent = style != null ? Mth.clamp(style.paddingPercent, 0, 100) : 10;
		float contentScale = elementContentScaleFor(cfg, wp, kind, el);
		boolean shadow = hasVisibleTextShadow(style);

		if ("shape".equals(kind) && el instanceof ShapeElement se) {
			LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
			float baseScale = globals != null ? globals.labelContentScale : cfg.labelContentScale;
			float sx = Mth.clamp(baseScale * compositionElementVisualScale(se.scaleX) * SHAPE_ICON_FOOTPRINT_SCALE, 0.1F, 8.0F);
			float sy = Mth.clamp(baseScale * compositionElementVisualScale(se.scaleY) * SHAPE_ICON_FOOTPRINT_SCALE, 0.1F, 8.0F);
			float fillW = Math.max(0.001F, BASE_ICON_PX * sx);
			float fillH = Math.max(0.001F, BASE_ICON_PX * sy);
			float outline = shapeOutlineThicknessPixels(se, fillW, fillH);
			float outerW = fillW + outline * 2.0F;
			float outerH = fillH + outline * 2.0F;
			int rotMod = ((se.rotationDeg % 360) + 360) % 360;
			boolean swap = rotMod == 90 || rotMod == 270;
			float bgW = Math.max(0.001F, swap ? outerH : outerW);
			float bgH = Math.max(0.001F, swap ? outerW : outerH);
			float contentW = Math.max(0.001F, swap ? fillH : fillW);
			float contentH = Math.max(0.001F, swap ? fillW : fillH);
			return new PendingCompositionElement(kind, idx, el, bgW, bgH, contentW, contentH, contentScale, "", false, 0, 0, false, 1.0F, 0.0F, 0.0F);
		}

		if ("icon".equals(kind) && el instanceof IconElement ie && ie.source != IconElement.Source.FIRST_LETTER) {
			float contentW = scaledLayoutPixels(BASE_ICON_PX, contentScale);
			float contentH = scaledLayoutPixels(BASE_ICON_PX, contentScale);
			float padPx = scaledPaddingPixels(padPercent, contentScale, BASE_ICON_PX);
			float bgW = Math.max(0.001F, contentW + padPx * 2.0F);
			float bgH = Math.max(0.001F, contentH + padPx * 2.0F);
			float outlinePx = elementOutlinePixels(style, contentScale);
			bgW += outlinePx * 2.0F;
			bgH += outlinePx * 2.0F;
			return new PendingCompositionElement(kind, idx, el, bgW, bgH, contentW, contentH, contentScale, "", true, 0, 0, false, 1.0F, 0.0F, 0.0F);
		}

		String text = textForLayoutElement(el, kind, wp, distBlocks, exactDistanceBlocks);
		if (text == null) {
			text = "";
		}
		TextInkBounds ink = TextInkMetrics.measureTextInkBounds(font, text, shadow);

		// First-letter icon: fit the letter to a BASE_ICON_PX cell so the same Scale value
		// produces the same visual footprint as a block icon. Padding hugs the letter exactly
		// at 0%, and the BG can be either the full square cell or shrink-wrapped to the letter
		// depending on squareBackground.
		if ("icon".equals(kind) && el instanceof IconElement ie && ie.source == IconElement.Source.FIRST_LETTER) {
			boolean asciiMetrics = isAsciiOnly(text);
			int inkW = Math.max(1, asciiMetrics ? ink.width() : font.width(text));
			int inkH = Math.max(1, asciiMetrics ? ink.height() : font.lineHeight);
			float target = BASE_ICON_PX;
			float fitScale = Math.min(target / (float) inkW, target / (float) inkH);
			fitScale = Math.max(0.1F, fitScale);
			float visibleW = fitScale * inkW;
			float visibleH = fitScale * inkH;
			float cellW = ie.squareBackground ? BASE_ICON_PX : visibleW;
			float cellH = ie.squareBackground ? BASE_ICON_PX : visibleH;
			float scale = Mth.clamp(contentScale, 0.1F, 8.0F);
			float contentW = Math.max(0.001F, cellW * scale);
			float contentH = Math.max(0.001F, cellH * scale);
			float padPx = scaledPaddingPixels(padPercent, contentScale, BASE_ICON_PX);
			float bgW = Math.max(0.001F, contentW + padPx * 2.0F);
			float bgH = Math.max(0.001F, contentH + padPx * 2.0F);
			float outlinePx = elementOutlinePixels(style, contentScale);
			bgW += outlinePx * 2.0F;
			bgH += outlinePx * 2.0F;
			float fitTranslateX = ie.squareBackground ? (BASE_ICON_PX - visibleW) * 0.5F : 0.0F;
			float fitTranslateY = ie.squareBackground ? (BASE_ICON_PX - visibleH) * 0.5F : 0.0F;
			int textDrawX = asciiMetrics ? -ink.left : 0;
			int textDrawY = asciiMetrics ? -ink.top : 0;
			return new PendingCompositionElement(kind, idx, el, bgW, bgH, contentW, contentH, contentScale, text, false, textDrawX, textDrawY, true, fitScale, fitTranslateX, fitTranslateY);
		}

		// Unified-height rule: text/distance render at NORM_TEXT (= BASE_ICON_PX/font.lineHeight)
		// times their user-facing scale, so a slider at 1.00 produces the same content height
		// as an icon at 1.00. The BG box is also floored at the icon-equivalent height so all
		// element boxes line up vertically at the same Scale value.
		boolean textLike = "text".equals(kind) || "distance".equals(kind);
		float effectiveScale = textLike ? contentScale * NORM_TEXT : contentScale;
		float contentW = scaledLayoutPixels(ink.width(), effectiveScale);
		float contentH = scaledLayoutPixels(ink.height(), effectiveScale);
		int padRefH = textLike ? Math.max(1, font.lineHeight) : ink.height();
		float padPx = scaledPaddingPixels(padPercent, effectiveScale, padRefH);
		float bgW = Math.max(0.001F, contentW + padPx * 2.0F);
		float bgH = Math.max(0.001F, contentH + padPx * 2.0F);
		if (textLike) {
			float unifiedBgH = scaledLayoutPixels(BASE_ICON_PX, contentScale) + padPx * 2.0F;
			bgH = Math.max(bgH, unifiedBgH);
		}
		if ("icon".equals(kind) && el instanceof IconElement ie && ie.squareBackground) {
			float square = Math.max(bgW, bgH);
			bgW = square;
			bgH = square;
		}
		float outlinePx = elementOutlinePixels(style, contentScale);
		bgW += outlinePx * 2.0F;
		bgH += outlinePx * 2.0F;
		return new PendingCompositionElement(kind, idx, el, bgW, bgH, contentW, contentH, effectiveScale, text, false, -ink.left, -ink.top, false, 1.0F, 0.0F, 0.0F);
	}

	private static float elementOutlinePixels(ElementStyle style, float scale) {
		if (style == null || !style.outlineEnabled) {
			return 0.0F;
		}
		float pct = Mth.clamp(style.outlineThicknessPercent / 100.0F, 0.0F, 1.0F);
		return Math.max(0.0F, pct * 0.2F * BASE_ICON_PX * Mth.clamp(scale, 0.1F, 8.0F));
	}

	private static boolean isAsciiOnly(String text) {
		if (text == null) return true;
		for (int i = 0; i < text.length();) {
			int cp = text.codePointAt(i);
			if (cp < 0 || cp >= 128) {
				return false;
			}
			i += Character.charCount(cp);
		}
		return true;
	}

	private static boolean hasVisibleTextShadow(ElementStyle style) {
		return style == null || (style.shadowEnabled && style.shadowOpacityPercent > 0);
	}

	private static String textForLayoutElement(Object el, String kind, Waypoint wp, int distBlocks, double exactDistanceBlocks) {
		if ("distance".equals(kind)) {
			if (el instanceof DistanceElement de && !de.shortenDistance) {
				return formatDistanceLong(exactDistanceBlocks);
			}
			return wp != null ? wp.getDistanceLabel(distBlocks) : distBlocks + "m";
		}
		if ("text".equals(kind) && el instanceof TextElement te) {
			return resolveTextEl(te, wp);
		}
		if ("icon".equals(kind) && el instanceof IconElement ie) {
			String letter = wp != null ? wp.getFirstLetterOrW() : "W";
			if (letter == null || letter.isEmpty()) {
				letter = "W";
			}
			return ie.capitalizeInitial ? letter.toUpperCase(Locale.ROOT) : letter;
		}
		return "";
	}

	private static float scaledLayoutPixels(int rawPx, float contentScale) {
		return Math.max(0.001F, Math.max(1, rawPx) * Mth.clamp(contentScale, 0.1F, 8.0F));
	}

	private static float scaledPaddingPixels(int padPercent, float contentScale, int contentUnitPx) {
		float scale = Mth.clamp(contentScale, 0.1F, 8.0F);
		return Math.max(0.0F, (Mth.clamp(padPercent, 0, 100) / 100.0F) * Math.max(1, contentUnitPx) * scale);
	}

	private static float computeAngleAlpha(AngleVisibility av, float dotProduct) {
		if (av != null && av.enabled) {
			float angleDeg = (float)Math.toDegrees(Math.acos(Mth.clamp(dotProduct, -1.0F, 1.0F)));
			if (angleDeg >= av.hideAngleDeg) {
				return 0.0F;
			} else {
				return angleDeg <= av.fadeAngleDeg ? 1.0F : 1.0F - (angleDeg - av.fadeAngleDeg) / Math.max(1.0F, av.hideAngleDeg - av.fadeAngleDeg);
			}
		} else {
			return 1.0F;
		}
	}

	private static String formatDistanceLong(double exactDistanceBlocks) {
		double d = Math.max(0.0, Double.isFinite(exactDistanceBlocks) ? exactDistanceBlocks : 0.0);
		if (d < 20.0) {
			return String.format(Locale.ROOT, "[%.1fm]", d);
		}
		return "[" + Math.round(d) + "m]";
	}

	private static float computeFacingOnlyAlpha(Object el, float dotProduct) {
		if (!getElShowOnlyWhenFacing(el)) {
			return 1.0F;
		}
		float angleDeg = (float)Math.toDegrees(Math.acos(Mth.clamp(dotProduct, -1.0F, 1.0F)));
		if (angleDeg >= LAYER_FACING_HIDE_ANGLE_DEG) {
			return 0.0F;
		}
		if (angleDeg <= LAYER_FACING_FADE_ANGLE_DEG) {
			return 1.0F;
		}
		return 1.0F - (angleDeg - LAYER_FACING_FADE_ANGLE_DEG) / Math.max(1.0F, LAYER_FACING_HIDE_ANGLE_DEG - LAYER_FACING_FADE_ANGLE_DEG);
	}

	private static int shadowArgb(ModConfig cfg, int waypointColorRgb, int textA, int shadowOpPct) {
		int a = Mth.clamp(Math.round(textA * (shadowOpPct / 100.0F)), 0, 255);
		return a << 24;
	}

	private static String resolveTextEl(TextElement te, Waypoint wp) {
		if (te.source == TextElement.Source.LITERAL) {
			return te.literalText != null ? te.literalText : "";
		} else {
			return wp != null ? wp.getBoxTextOrPositionLabel() : "Waypoint";
		}
	}

	private static void drawTextLayout(GuiGraphics g, Font font, CompositionElementLayout layout, int textArgb, int shadowArgb) {
		if (layout == null || layout.text == null || layout.text.isEmpty()) {
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(layout.drawX, layout.drawY);
		g.pose().scale(layout.contentScale, layout.contentScale);
		if (layout.fitInsideCell) {
			g.pose().translate(layout.fitTranslateX, layout.fitTranslateY);
			g.pose().scale(layout.fitScale, layout.fitScale);
		}
		WaypointOverlayLabelRenderer.drawString(g, font, layout.text, layout.textDrawX, layout.textDrawY, textArgb, shadowArgb);
		g.pose().popMatrix();
	}

	private static void fillFloatRect(GuiGraphics g, CompositionRect rect, int argb) {
		if (g == null || rect == null || rect.w <= 0.0F || rect.h <= 0.0F) {
			return;
		}
		float eps = 0.01F;
		g.pose().pushMatrix();
		g.pose().translate(rect.x - eps, rect.y - eps);
		g.pose().scale(rect.w + eps * 2.0F, rect.h + eps * 2.0F);
		g.fill(0, 0, 1, 1, argb);
		g.pose().popMatrix();
	}

	private static CompositionRect insetRect(CompositionRect rect, float inset) {
		if (rect == null || inset <= 0.0F) {
			return rect;
		}
		float ix = Math.min(inset, rect.w * 0.5F);
		float iy = Math.min(inset, rect.h * 0.5F);
		return new CompositionRect(rect.x + ix, rect.y + iy, Math.max(0.001F, rect.w - ix * 2.0F), Math.max(0.001F, rect.h - iy * 2.0F));
	}

	private static void drawRectVisualOutline(GuiGraphics g, CompositionRect rect, float thickness, int argb) {
		if (rect == null || thickness <= 0.0F || rect.w <= 0.0F || rect.h <= 0.0F) {
			return;
		}
		float tX = Math.min(thickness, rect.w * 0.5F);
		float tY = Math.min(thickness, rect.h * 0.5F);
		fillRectFloat(g, rect.x, rect.y, rect.w, tY, argb);
		fillRectFloat(g, rect.x, rect.y + rect.h - tY, rect.w, tY, argb);
		fillRectFloat(g, rect.x, rect.y + tY, tX, Math.max(0.0F, rect.h - tY * 2.0F), argb);
		fillRectFloat(g, rect.x + rect.w - tX, rect.y + tY, tX, Math.max(0.0F, rect.h - tY * 2.0F), argb);
	}

	private static void drawBlockIconLayout(GuiGraphics g, Minecraft mc, CompositionElementLayout layout, Waypoint wp, int textArgb, boolean composerPreview) {
		if (layout == null || !(layout.element instanceof IconElement ie)) {
			return;
		}
		if (ie.source == IconElement.Source.CUSTOM) {
			net.minecraft.resources.Identifier customTex = com.wwaypoints.client.label.CustomIcons.resolve(ie.customIconFile);
			if (customTex == null) {
				return;
			}
			int[] dims = com.wwaypoints.client.label.CustomIcons.pixelSize(ie.customIconFile);
			int texW = dims != null ? Math.max(1, dims[0]) : BASE_ICON_PX;
			int texH = dims != null ? Math.max(1, dims[1]) : BASE_ICON_PX;
			float fit = Math.min(BASE_ICON_PX / (float) texW, BASE_ICON_PX / (float) texH);
			int drawW = Math.max(1, Math.round(texW * fit));
			int drawH = Math.max(1, Math.round(texH * fit));
			int offX = Math.round((BASE_ICON_PX - drawW) * 0.5F);
			int offY = Math.round((BASE_ICON_PX - drawH) * 0.5F);
			g.pose().pushMatrix();
			g.pose().translate(layout.drawX, layout.drawY);
			g.pose().scale(layout.contentScale, layout.contentScale);
			g.blit(RenderPipelines.GUI_TEXTURED, customTex, offX, offY, 0.0F, 0.0F, drawW, drawH, texW, texH, texW, texH, textArgb);
			g.pose().popMatrix();
			return;
		}
		String iconId = resolveBlockIconIdForRender(ie, wp, mc, composerPreview);
		ItemStack item = WaypointIcons.stack(iconId);
		net.minecraft.resources.Identifier tex = item == null ? WaypointIcons.texture(iconId) : null;
		if (tex == null && item == null) {
			item = WaypointIcons.stack("minecraft:grass_block");
			if (item == null) {
				tex = WaypointIcons.texture("minecraft:grass_block");
			}
		}
		if (item == null && tex == null) {
			return;
		}

		g.pose().pushMatrix();
		g.pose().translate(layout.drawX, layout.drawY);
		g.pose().scale(layout.contentScale, layout.contentScale);
		if (item != null) {
			WaypointOverlayLabelRenderer.renderItemWithAlphaKeyed(g, mc, item, "icon_" + iconId, 0, 0, textArgb >>> 24 & 0xFF);
		} else {
			WaypointOverlayLabelRenderer.blitNearest(g, mc, tex, 0, 0, BASE_ICON_PX, BASE_ICON_PX, textArgb);
		}
		g.pose().popMatrix();
	}

	private static String resolveBlockIconIdForRender(IconElement icon, Waypoint wp, Minecraft mc, boolean composerPreview) {
		String iconId = icon != null ? icon.iconId : null;
		if (!WaypointIcons.isDefaultBlockIcon(iconId)) {
			return iconId != null && !iconId.isBlank() ? iconId : "minecraft:grass_block";
		}
		if (composerPreview) {
			return WaypointIcons.defaultBlockPreviewIconId();
		}
		String clumpMajority = defaultClumpBlockIconId(wp, mc);
		if (clumpMajority != null && !clumpMajority.isBlank()) {
			return clumpMajority;
		}
		String rememberedIconId = wp != null ? wp.getIconId() : null;
		if (!WaypointIcons.isDefaultBlockIcon(rememberedIconId)) {
			return rememberedIconId;
		}
		if (wp != null && wp.getPosition() != null && mc != null && mc.level != null) {
			try {
				if (!mc.level.hasChunkAt(wp.getPosition())) {
					return WaypointIcons.DEFAULT_BLOCK_ICON_ID;
				}
				Item item = mc.level.getBlockState(wp.getPosition()).getBlock().asItem();
				if (item != null && item != net.minecraft.world.item.Items.AIR) {
					Identifier id = BuiltInRegistries.ITEM.getKey(item);
					if (id != null) {
						return id.toString();
					}
				}
			} catch (Exception ignored) {
			}
		}
		return WaypointIcons.DEFAULT_BLOCK_ICON_ID;
	}

	private static String defaultClumpBlockIconId(Waypoint wp, Minecraft mc) {
		if (wp == null || wp.getType() != Waypoint.Type.CLUMP || mc == null || mc.level == null || wWaypointsClient.waypointManager == null) {
			return null;
		}
		ClumpData data = wWaypointsClient.waypointManager.getClumpData(wp.getId());
		if (data == null || data.getMembersByPos().isEmpty()) {
			return null;
		}
		Map<String, Integer> counts = new HashMap<>();
		for (ClumpData.Member member : data.getMembersByPos().values()) {
			if (member == null || member.pos() == null) {
				continue;
			}
			String id = null;
			try {
				Item item = mc.level.getBlockState(member.pos()).getBlock().asItem();
				if (item == null || item == Items.AIR) {
					continue;
				}
				Identifier itemId = item != null ? BuiltInRegistries.ITEM.getKey(item) : null;
				id = itemId != null ? itemId.toString() : null;
			} catch (Exception ignored) {
				id = null;
			}
			if (id == null || id.isBlank()) {
				continue;
			}
			counts.merge(id, 1, Integer::sum);
		}
		String best = null;
		int bestCount = -1;
		for (Map.Entry<String, Integer> entry : counts.entrySet()) {
			if (entry.getValue() > bestCount) {
				best = entry.getKey();
				bestCount = entry.getValue();
			}
		}
		return best != null ? best : "minecraft:grass_block";
	}

	public static void drawLabelComposition(
		GuiGraphics g,
		Font font,
		Minecraft mc,
		ModConfig cfg,
		LabelComposition comp,
		Waypoint wp,
		double exactDistanceBlocks,
		float alphaMul,
		float globalIconScale,
		float screenX,
		float screenY,
		float fovScaleMul,
		float angleDotProduct
	) {
		drawLabelComposition(g, font, mc, cfg, comp, wp, exactDistanceBlocks, alphaMul, globalIconScale, screenX, screenY, fovScaleMul, angleDotProduct, false);
	}

	public static void drawLabelComposition(
		GuiGraphics g,
		Font font,
		Minecraft mc,
		ModConfig cfg,
		LabelComposition comp,
		Waypoint wp,
		double exactDistanceBlocks,
		float alphaMul,
		float globalIconScale,
		float screenX,
		float screenY,
		float fovScaleMul,
		float angleDotProduct,
		boolean composerPreview
	) {
		if (comp == null || !comp.hasAnyVisible()) return;
		float userScale = Mth.clamp(globalIconScale, 0.05F, 20.0F);
		int distanceBlocks = (int)Math.round(exactDistanceBlocks);
		int waypointColor = wp != null ? wp.getColor() & 0xFFFFFF : 0xFFFFFF;
		CompositionLayout layout = layoutLabelComposition(font, cfg, comp, wp, distanceBlocks, exactDistanceBlocks);
		if (layout.elements.isEmpty()) {
			return;
		}
		// Composer-preview mode (the stylist canvas): render the label as a proportional preview
		// at its baseline content size, independent of the distance curve / tuner override / clamps.
		// fovScaleMul still carries the canvas zoom + STYLIST_CANVAS_BOOST so the canvas widget can
		// scale the whole thing for editability.
		// For non-preview (in-world) rendering, use THIS waypoint's bound preset curve so each
		// waypoint renders with its own preset's tuning regardless of which preset is "active".
		com.wwaypoints.client.label.preset.LabelPresetStore.CurveParams curve = composerPreview
			? null
			: com.wwaypoints.client.label.preset.LabelPresetStore.effectiveCurveFor(wp, cfg);
		float scale = composerPreview
			? userScale
			: WaypointOverlayLabelRenderer.computeFinalScale(userScale, exactDistanceBlocks, layout.totalH, curve);
		if (Float.isFinite(fovScaleMul) && fovScaleMul > 1.0E-6F) scale *= fovScaleMul;
		scale = Mth.clamp(scale, 0.01F, 200.0F);

		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
		g.pose().translate(screenX / scale, screenY / scale);

		for (CompositionElementLayout elementLayout : layout.elements) {
			if (elementLayout != null) {
				Object el = elementLayout.element;
				float nearAlphaMul = !composerPreview && getElHideWhenNear(el) ? WaypointOverlayLabelRenderer.layerHideWhenNearAlpha(exactDistanceBlocks) : 1.0F;
				float angleAlphaMul = computeAngleAlpha(getElAngleVisibility(el), angleDotProduct) * computeFacingOnlyAlpha(el, angleDotProduct) * nearAlphaMul;
				float elAlpha = alphaMul * angleAlphaMul;
				if (elAlpha <= 0.0F) continue;
				ElementStyle style = getElStyle(el);
				int bgPercent = style != null ? style.opacityPercent : 50;
				int bgRgb = style != null && style.coloredFill
					? waypointColor
					: (style != null && style.backgroundColorMode == 1 ? style.backgroundColorRgb : 0);
				int bgA = Mth.clamp(Math.round(WaypointOverlayLabelRenderer.alphaPercentToAlpha(bgPercent, 255) * elAlpha), 0, 255);
				int textA = Mth.clamp(Math.round(255.0F * elAlpha), 0, 255);
				boolean shadow = hasVisibleTextShadow(style);
				boolean isShape = "shape".equals(elementLayout.kind);
				float elementOutline = !isShape ? elementOutlinePixels(style, elementLayout.contentScale) : 0.0F;
				if (!isShape && elementOutline > 0.0F) {
					int outlineRgb = style != null && style.coloredOutline ? waypointColor : 0xFFFFFF;
					int outlineA = Mth.clamp(Math.round(255.0F * elAlpha), 0, 255);
					drawRectVisualOutline(g, elementLayout.bgRect, elementOutline, outlineA << 24 | outlineRgb);
				}
				if (!isShape && (style == null || style.backgroundEnabled) && bgA > 0) {
					fillFloatRect(g, insetRect(elementLayout.bgRect, elementOutline), bgA << 24 | bgRgb);
				}
				int shadowOpPct = style != null ? style.shadowOpacityPercent : 70;
				int shadowArgbVal = shadow ? shadowArgb(cfg, waypointColor, textA, shadowOpPct) : 0;
				int textArgb = textA << 24 | 0xFFFFFF;
				switch (elementLayout.kind) {
					case "icon" -> {
						if (elementLayout.blockIcon) {
							drawBlockIconLayout(g, mc, elementLayout, wp, textArgb, composerPreview);
						} else {
							drawTextLayout(g, font, elementLayout, textArgb, shadowArgbVal);
						}
					}
					case "text" -> drawTextLayout(g, font, elementLayout, textArgb, shadowArgbVal);
					case "distance" -> {
						if (elementLayout.text != null && !elementLayout.text.isEmpty()) {
							float dAlpha = elAlpha;
							if (el instanceof DistanceElement de && !de.alwaysShow) {
								dAlpha = elAlpha * Mth.clamp((float)(exactDistanceBlocks - de.nearFadeBlocks) / (de.nearFadeBlocks * 0.25F + 1.0F), 0.0F, 1.0F);
							}
							int dtA = Mth.clamp(Math.round(255.0F * dAlpha), 0, 255);
							int dtShadow = shadow ? shadowArgb(cfg, waypointColor, dtA, shadowOpPct) : 0;
							drawTextLayout(g, font, elementLayout, dtA << 24 | 0xFFFFFF, dtShadow);
						}
					}
					case "shape" -> drawShapeLayout(g, elementLayout, elAlpha, waypointColor);
				}
			}
		}

		g.pose().popMatrix();
	}

	private static void drawShapeLayout(GuiGraphics g, CompositionElementLayout layout, float elAlpha, int waypointColor) {
		if (!(layout.element instanceof ShapeElement sh)) return;
		float bw = layout.bgRect.w;
		float bh = layout.bgRect.h;
		if (bw <= 0.0F || bh <= 0.0F) return;

		// bgRect is the rotated AABB. Recover un-rotated primitive size by swapping back for 90Â°/270Â°.
		int rotMod = ((sh.rotationDeg % 360) + 360) % 360;
		boolean rotSwap = rotMod == 90 || rotMod == 270;
		float fillW = rotSwap ? layout.contentRect.h : layout.contentRect.w;
		float fillH = rotSwap ? layout.contentRect.w : layout.contentRect.h;
		float outline = shapeOutlineThicknessPixels(sh, fillW, fillH);
		float outerW = fillW + outline * 2.0F;
		float outerH = fillH + outline * 2.0F;

		int fillA = Mth.clamp(Math.round(WaypointOverlayLabelRenderer.alphaPercentToAlpha(sh.fillOpacityPercent, 255) * elAlpha), 0, 255);
		int outlineA = sh.outlineEnabled ? Mth.clamp(Math.round(WaypointOverlayLabelRenderer.alphaPercentToAlpha(sh.outlineOpacityPercent, 255) * elAlpha), 0, 255) : 0;
		int fillRgb = sh.coloredFill ? waypointColor : 0x000000;
		int outlineRgb = sh.coloredOutline ? waypointColor : sh.outlineRgb;
		int fillArgb = (fillA << 24) | (fillRgb & 0xFFFFFF);
		int outlineArgb = (outlineA << 24) | (outlineRgb & 0xFFFFFF);

		float cx = layout.bgRect.x + bw * 0.5F;
		float cy = layout.bgRect.y + bh * 0.5F;

		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		if (sh.rotationDeg != 0) {
			g.pose().rotate((float) Math.toRadians(sh.rotationDeg));
		}

		if (outline > 0.0F && outlineA > 0 && outerW > 0.0F && outerH > 0.0F) {
			drawShapeOutsideOutline(g, sh.type, outerW, outerH, fillW, fillH, outlineArgb);
		}

		if (fillA > 0 && fillW > 0.0F && fillH > 0.0F) {
			drawShapePrimitive(g, sh.type, fillW, fillH, fillArgb);
		}

		g.pose().popMatrix();
	}

	private static float shapeOutlineThicknessPixels(ShapeElement sh, float fillW, float fillH) {
		if (sh == null || !sh.outlineEnabled || sh.outlineThicknessPercent <= 0) {
			return 0.0F;
		}
		float pct = Mth.clamp(sh.outlineThicknessPercent / 100.0F, 0.0F, 1.0F);
		return Math.max(0.0F, pct * 0.2F * Math.min(Math.max(0.0F, fillW), Math.max(0.0F, fillH)));
	}

	private static void drawShapeOutsideOutline(GuiGraphics g, ShapeElement.Type type, float w, float h, float fillW, float fillH, int argb) {
		switch (type) {
			case SQUARE -> drawRectOutsideOutline(g, w, h, fillW, fillH, argb);
			case CIRCLE, DIAMOND, TRIANGLE -> ShapeMaskRenderer.drawShapeMaskBlit(g, type, w, h, fillW, fillH, argb);
		}
	}

	private static void drawRectOutsideOutline(GuiGraphics g, float w, float h, float fillW, float fillH, int argb) {
		if (w <= 0.0F || h <= 0.0F || fillW <= 0.0F || fillH <= 0.0F) return;
		float tX = Math.max(0.0F, (w - fillW) * 0.5F);
		float tY = Math.max(0.0F, (h - fillH) * 0.5F);
		if (tX <= 0.0F && tY <= 0.0F) return;
		g.pose().pushMatrix();
		g.pose().translate(-w * 0.5F, -h * 0.5F);
		fillRectFloat(g, 0.0F, 0.0F, w, tY, argb);
		fillRectFloat(g, 0.0F, h - tY, w, tY, argb);
		fillRectFloat(g, 0.0F, tY, tX, fillH, argb);
		fillRectFloat(g, w - tX, tY, tX, fillH, argb);
		g.pose().popMatrix();
	}

	private static void fillRectFloat(GuiGraphics g, float x, float y, float w, float h, int argb) {
		if (w <= 0.0F || h <= 0.0F) return;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(w, h);
		g.fill(0, 0, 1, 1, argb);
		g.pose().popMatrix();
	}

	private static void drawShapePrimitive(GuiGraphics g, ShapeElement.Type type, float w, float h, int argb) {
		switch (type) {
			case SQUARE -> {
				g.pose().pushMatrix();
				g.pose().translate(-w * 0.5F, -h * 0.5F);
				g.pose().scale(w, h);
				g.fill(0, 0, 1, 1, argb);
				g.pose().popMatrix();
			}
			case DIAMOND -> ShapeMaskRenderer.drawShapeMaskBlit(g, type, w, h, 0.0F, 0.0F, argb);
			case CIRCLE, TRIANGLE -> ShapeMaskRenderer.drawShapeMaskBlit(g, type, w, h, 0.0F, 0.0F, argb);
		}
	}

}
