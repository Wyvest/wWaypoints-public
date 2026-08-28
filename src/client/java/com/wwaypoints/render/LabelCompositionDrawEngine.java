package com.wwaypoints.render;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.PercentAlpha;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Applies alpha, scale and style, then dispatches each measured composition element. */
final class LabelCompositionDrawEngine {
	private LabelCompositionDrawEngine() {
	}

	static void draw(
		GuiGraphics graphics, Font font, Minecraft minecraft, ModConfig config, LabelComposition composition,
		Waypoint waypoint, double exactDistanceBlocks, float alphaMultiplier, float globalIconScale,
		float screenX, float screenY, float fovScaleMultiplier, float angleDotProduct, boolean composerPreview
	) {
		if (composition == null || !composition.hasAnyVisible()) return;
		float userScale = Mth.clamp(globalIconScale, 0.05F, 20.0F);
		int distanceBlocks = (int) Math.round(exactDistanceBlocks);
		int waypointColor = waypoint != null ? waypoint.getColor() & 0xFFFFFF : 0xFFFFFF;
		LabelCompositionRenderer.CompositionLayout layout = LabelCompositionLayoutEngine.layout(
			font, config, composition, waypoint, distanceBlocks, exactDistanceBlocks);
		if (layout.elements.isEmpty()) return;

		LabelPresetStore.CurveParams curve = composerPreview ? null : LabelPresetStore.effectiveCurveFor(waypoint, config);
		float scale = composerPreview ? userScale
			: LabelScaleMath.computeFinalScale(userScale, exactDistanceBlocks, layout.totalH, curve);
		if (Float.isFinite(fovScaleMultiplier) && fovScaleMultiplier > 1.0E-6F) scale *= fovScaleMultiplier;
		scale = Mth.clamp(scale, 0.01F, 200.0F);

		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(screenX / scale, screenY / scale);
		for (LabelCompositionRenderer.CompositionElementLayout elementLayout : layout.elements) {
			drawElement(graphics, font, minecraft, config, waypoint, exactDistanceBlocks,
				alphaMultiplier, angleDotProduct, composerPreview, waypointColor, elementLayout);
		}
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}

	private static void drawElement(
		GuiGraphics graphics, Font font, Minecraft minecraft, ModConfig config, Waypoint waypoint,
		double exactDistanceBlocks, float alphaMultiplier, float angleDotProduct, boolean composerPreview,
		int waypointColor, LabelCompositionRenderer.CompositionElementLayout layout
	) {
		if (layout == null) return;
		Object element = layout.element;
		float nearAlpha = !composerPreview && LabelCompositionElementAccess.hideWhenNear(element)
			? WaypointOverlayLabelRenderer.layerHideWhenNearAlpha(exactDistanceBlocks) : 1.0F;
		float elementAlpha = alphaMultiplier
			* LabelCompositionElementAccess.angleAlpha(LabelCompositionElementAccess.angleVisibility(element), angleDotProduct)
			* LabelCompositionElementAccess.facingOnlyAlpha(element, angleDotProduct)
			* nearAlpha;
		if (elementAlpha <= 0.0F) return;

		ElementStyle style = LabelCompositionElementAccess.style(element);
		int backgroundPercent = style != null ? style.opacityPercent : 50;
		int backgroundRgb = style != null && style.coloredFill ? waypointColor
			: (style != null && style.backgroundColorMode == 1 ? style.backgroundColorRgb : 0);
		int backgroundAlpha = Mth.clamp(Math.round(PercentAlpha.toAlpha(backgroundPercent, 255) * elementAlpha), 0, 255);
		int textAlpha = Mth.clamp(Math.round(255.0F * elementAlpha), 0, 255);
		boolean shadow = LabelCompositionElementAccess.visibleTextShadow(style);
		boolean shape = "shape".equals(layout.kind);
		float outline = shape ? 0.0F : LabelCompositionLayoutEngine.outlinePixels(style, layout.contentScale);
		if (!shape && outline > 0.0F) {
			int outlineRgb = style != null && style.coloredOutline ? waypointColor : 0xFFFFFF;
			drawRectangleOutline(graphics, layout.bgRect, outline,
				(Mth.clamp(Math.round(255.0F * elementAlpha), 0, 255) << 24) | outlineRgb);
		}
		if (!shape && (style == null || style.backgroundEnabled) && backgroundAlpha > 0) {
			fillRect(graphics, inset(layout.bgRect, outline), (backgroundAlpha << 24) | backgroundRgb);
		}

		int shadowOpacity = style != null ? style.shadowOpacityPercent : 70;
		int shadowArgb = shadow ? shadowArgb(textAlpha, shadowOpacity) : 0;
		int textArgb = (textAlpha << 24) | 0xFFFFFF;
		switch (layout.kind) {
			case "icon" -> {
				if (layout.blockIcon) LabelCompositionIconDraw.draw(graphics, minecraft, layout, waypoint, textArgb, composerPreview);
				else drawText(graphics, font, layout, textArgb, shadowArgb);
			}
			case "text" -> drawText(graphics, font, layout, textArgb, shadowArgb);
			case "distance" -> drawDistance(graphics, font, layout, element, exactDistanceBlocks,
				elementAlpha, shadow, shadowOpacity);
			case "shape" -> LabelCompositionShapeDraw.draw(graphics, layout, elementAlpha, waypointColor);
		}
	}

	private static void drawDistance(
		GuiGraphics graphics, Font font, LabelCompositionRenderer.CompositionElementLayout layout,
		Object element, double exactDistanceBlocks, float elementAlpha, boolean shadow, int shadowOpacity
	) {
		if (layout.text == null || layout.text.isEmpty()) return;
		float distanceAlpha = elementAlpha;
		if (element instanceof DistanceElement distance && !distance.alwaysShow) {
			distanceAlpha *= Mth.clamp((float) (exactDistanceBlocks - distance.nearFadeBlocks)
				/ (distance.nearFadeBlocks * 0.25F + 1.0F), 0.0F, 1.0F);
		}
		int textAlpha = Mth.clamp(Math.round(255.0F * distanceAlpha), 0, 255);
		drawText(graphics, font, layout, (textAlpha << 24) | 0xFFFFFF,
			shadow ? shadowArgb(textAlpha, shadowOpacity) : 0);
	}

	private static void drawText(
		GuiGraphics graphics, Font font, LabelCompositionRenderer.CompositionElementLayout layout,
		int textArgb, int shadowArgb
	) {
		if (layout == null || layout.text == null || layout.text.isEmpty()) return;
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(layout.drawX, layout.drawY);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(layout.contentScale, layout.contentScale);
		if (layout.fitInsideCell) {
			com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(layout.fitTranslateX, layout.fitTranslateY);
			com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(layout.fitScale, layout.fitScale);
		}
		WaypointLabelGraphics.drawString(graphics, font, layout.text, layout.textDrawX, layout.textDrawY, textArgb, shadowArgb);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}

	private static int shadowArgb(int textAlpha, int shadowOpacityPercent) {
		return Mth.clamp(Math.round(textAlpha * (shadowOpacityPercent / 100.0F)), 0, 255) << 24;
	}

	private static void fillRect(GuiGraphics graphics, LabelCompositionRenderer.CompositionRect rect, int argb) {
		if (rect == null || rect.w <= 0.0F || rect.h <= 0.0F) return;
		float epsilon = 0.01F;
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(rect.x - epsilon, rect.y - epsilon);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(rect.w + epsilon * 2.0F, rect.h + epsilon * 2.0F);
		graphics.fill(0, 0, 1, 1, argb);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}

	private static LabelCompositionRenderer.CompositionRect inset(
		LabelCompositionRenderer.CompositionRect rect, float amount
	) {
		if (rect == null || amount <= 0.0F) return rect;
		float insetX = Math.min(amount, rect.w * 0.5F);
		float insetY = Math.min(amount, rect.h * 0.5F);
		return new LabelCompositionRenderer.CompositionRect(rect.x + insetX, rect.y + insetY,
			Math.max(0.001F, rect.w - insetX * 2.0F), Math.max(0.001F, rect.h - insetY * 2.0F));
	}

	private static void drawRectangleOutline(
		GuiGraphics graphics, LabelCompositionRenderer.CompositionRect rect, float thickness, int argb
	) {
		if (rect == null || thickness <= 0.0F || rect.w <= 0.0F || rect.h <= 0.0F) return;
		float thicknessX = Math.min(thickness, rect.w * 0.5F);
		float thicknessY = Math.min(thickness, rect.h * 0.5F);
		LabelCompositionShapeDraw.fillRect(graphics, rect.x, rect.y, rect.w, thicknessY, argb);
		LabelCompositionShapeDraw.fillRect(graphics, rect.x, rect.y + rect.h - thicknessY, rect.w, thicknessY, argb);
		LabelCompositionShapeDraw.fillRect(graphics, rect.x, rect.y + thicknessY, thicknessX,
			Math.max(0.0F, rect.h - thicknessY * 2.0F), argb);
		LabelCompositionShapeDraw.fillRect(graphics, rect.x + rect.w - thicknessX, rect.y + thicknessY,
			thicknessX, Math.max(0.0F, rect.h - thicknessY * 2.0F), argb);
	}
}
