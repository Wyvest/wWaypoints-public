package com.wwaypoints.render;

import com.wwaypoints.client.PercentAlpha;
import com.wwaypoints.client.label.compose.ShapeElement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Draws shape composition elements, including their outside-only outlines. */
final class LabelCompositionShapeDraw {
	private LabelCompositionShapeDraw() {
	}

	static void draw(
		GuiGraphics graphics, LabelCompositionRenderer.CompositionElementLayout layout,
		float elementAlpha, int waypointColor
	) {
		if (!(layout.element instanceof ShapeElement shape)) return;
		float boundsW = layout.bgRect.w;
		float boundsH = layout.bgRect.h;
		if (boundsW <= 0.0F || boundsH <= 0.0F) return;

		int rotation = ((shape.rotationDeg % 360) + 360) % 360;
		boolean swap = rotation == 90 || rotation == 270;
		float fillW = swap ? layout.contentRect.h : layout.contentRect.w;
		float fillH = swap ? layout.contentRect.w : layout.contentRect.h;
		float outline = outlineThickness(shape, fillW, fillH);
		float outerW = fillW + outline * 2.0F;
		float outerH = fillH + outline * 2.0F;

		int fillAlpha = Mth.clamp(Math.round(PercentAlpha.toAlpha(shape.fillOpacityPercent, 255) * elementAlpha), 0, 255);
		int outlineAlpha = shape.outlineEnabled
			? Mth.clamp(Math.round(PercentAlpha.toAlpha(shape.outlineOpacityPercent, 255) * elementAlpha), 0, 255) : 0;
		int fillRgb = shape.coloredFill ? waypointColor : 0x000000;
		int outlineRgb = shape.coloredOutline ? waypointColor : shape.outlineRgb;
		float centerX = layout.bgRect.x + boundsW * 0.5F;
		float centerY = layout.bgRect.y + boundsH * 0.5F;

		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(centerX, centerY);
		if (shape.rotationDeg != 0) com.wwaypoints.client.compat.GuiCompat.pose(graphics).rotate((float) Math.toRadians(shape.rotationDeg));
		if (outline > 0.0F && outlineAlpha > 0 && outerW > 0.0F && outerH > 0.0F) {
			drawOutsideOutline(graphics, shape.type, outerW, outerH, fillW, fillH,
				(outlineAlpha << 24) | (outlineRgb & 0xFFFFFF));
		}
		if (fillAlpha > 0 && fillW > 0.0F && fillH > 0.0F) {
			drawPrimitive(graphics, shape.type, fillW, fillH, (fillAlpha << 24) | (fillRgb & 0xFFFFFF));
		}
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}

	static float outlineThickness(ShapeElement shape, float fillW, float fillH) {
		if (shape == null || !shape.outlineEnabled || shape.outlineThicknessPercent <= 0) return 0.0F;
		float percent = Mth.clamp(shape.outlineThicknessPercent / 100.0F, 0.0F, 1.0F);
		return Math.max(0.0F, percent * 0.2F * Math.min(Math.max(0.0F, fillW), Math.max(0.0F, fillH)));
	}

	private static void drawOutsideOutline(
		GuiGraphics graphics, ShapeElement.Type type, float width, float height,
		float fillW, float fillH, int argb
	) {
		switch (type) {
			case SQUARE -> drawRectangleOutline(graphics, width, height, fillW, fillH, argb);
			case CIRCLE, DIAMOND, TRIANGLE -> ShapeMaskRenderer.drawShapeMaskBlit(graphics, type, width, height, fillW, fillH, argb);
		}
	}

	private static void drawRectangleOutline(
		GuiGraphics graphics, float width, float height, float fillW, float fillH, int argb
	) {
		if (width <= 0.0F || height <= 0.0F || fillW <= 0.0F || fillH <= 0.0F) return;
		float thicknessX = Math.max(0.0F, (width - fillW) * 0.5F);
		float thicknessY = Math.max(0.0F, (height - fillH) * 0.5F);
		if (thicknessX <= 0.0F && thicknessY <= 0.0F) return;
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(-width * 0.5F, -height * 0.5F);
		fillRect(graphics, 0.0F, 0.0F, width, thicknessY, argb);
		fillRect(graphics, 0.0F, height - thicknessY, width, thicknessY, argb);
		fillRect(graphics, 0.0F, thicknessY, thicknessX, fillH, argb);
		fillRect(graphics, width - thicknessX, thicknessY, thicknessX, fillH, argb);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}

	private static void drawPrimitive(GuiGraphics graphics, ShapeElement.Type type, float width, float height, int argb) {
		if (type == ShapeElement.Type.SQUARE) {
			com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
			com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(-width * 0.5F, -height * 0.5F);
			com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(width, height);
			graphics.fill(0, 0, 1, 1, argb);
			com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
		} else {
			ShapeMaskRenderer.drawShapeMaskBlit(graphics, type, width, height, 0.0F, 0.0F, argb);
		}
	}

	static void fillRect(GuiGraphics graphics, float x, float y, float width, float height, int argb) {
		if (width <= 0.0F || height <= 0.0F) return;
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(x, y);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(width, height);
		graphics.fill(0, 0, 1, 1, argb);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}
}
