package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.LabelPresetColorService;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.PercentAlpha;
import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.label.preset.LabelPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Draws the block-only preset's isometric preview geometry. */
final class PresetLibraryBlockPreviewRenderer {
	private PresetLibraryBlockPreviewRenderer() {
	}

	static void render(GuiGraphics g, LabelPreset preset, int x, int y, int w, int h) {
		if (g == null || w <= 0 || h <= 0) return;
		PreviewStyle style = style(preset, WaypointsClient.getConfig());
		float scale = framebufferScale(g);
		float lineWidth = logicalLineWidth(style.thickness(), scale);
		int inset = Math.min(Math.min(w, h) / 4, (int) Math.ceil(logicalLineWidth(10F, scale) / 2));
		PreviewPoint[] points = projectedBlockPreviewPoints(x + inset, y + inset, w - inset * 2, h - inset * 2);
		drawBlockPreviewFaces(g, points, style.fill());
		drawBlockPreviewEdges(g, points, style.outline(), lineWidth);
	}

	static PreviewStyle style(LabelPreset preset, ModConfig config) {
		int fillPct = preset != null && preset.fillOpacityPercent >= 0
			? preset.fillOpacityPercent
			: config.fillOpacityPercent;
		int outlinePct = preset != null && preset.outlineOpacityPercent >= 0
			? preset.outlineOpacityPercent
			: config.outlineOpacityPercent;
		float thickness = preset != null && preset.outlineThickness != null && Float.isFinite(preset.outlineThickness)
			? preset.outlineThickness : config.outlineThickness;
		int rgb = LabelPresetColorService.previewRgb(preset);
		return new PreviewStyle((PercentAlpha.toAlpha(fillPct, 64) << 24) | rgb,
			(PercentAlpha.toAlpha(outlinePct, 255) << 24) | rgb, Mth.clamp(thickness, 0, 10));
	}

	private static float framebufferScale(GuiGraphics g) {
		// Native highlight widths are framebuffer pixels, independent of GUI/menu scale.
		// Include the current pose so embedded, standalone, and animated views agree.
		//? if >=1.21.6 {
		var matrix = g.pose();
		//?} else {
		/*var matrix = g.pose().last().pose();
		*///?}
		float poseScale = (float) Math.sqrt(Math.abs(matrix.m00() * matrix.m11() - matrix.m01() * matrix.m10()));
		return poseScale * (float) Minecraft.getInstance().getWindow().getGuiScale();
	}

	static float logicalLineWidth(float thickness, float framebufferScale) {
		return thickness <= 0 ? 0 : thickness / Math.max(0.0001F, framebufferScale);
	}

	record PreviewStyle(int fill, int outline, float thickness) {}

	private static PreviewPoint[] projectedBlockPreviewPoints(int x, int y, int w, int h) {
		double[][] vertices = {
			{ -0.5, -0.5, -0.5 },
			{ 0.5, -0.5, -0.5 },
			{ 0.5, 0.5, -0.5 },
			{ -0.5, 0.5, -0.5 },
			{ -0.5, -0.5, 0.5 },
			{ 0.5, -0.5, 0.5 },
			{ 0.5, 0.5, 0.5 },
			{ -0.5, 0.5, 0.5 }
		};
		double[] sx = new double[vertices.length];
		double[] sy = new double[vertices.length];
		double[] depth = new double[vertices.length];
		double minX = Double.POSITIVE_INFINITY;
		double minY = Double.POSITIVE_INFINITY;
		double maxX = Double.NEGATIVE_INFINITY;
		double maxY = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < vertices.length; i++) {
			double vx = vertices[i][0];
			double vy = vertices[i][1];
			double vz = vertices[i][2];
			sx[i] = (vx - vz) * 0.65;
			sy[i] = -vy * 0.84 + (vx + vz) * 0.24;
			depth[i] = vx + vz;
			minX = Math.min(minX, sx[i]);
			minY = Math.min(minY, sy[i]);
			maxX = Math.max(maxX, sx[i]);
			maxY = Math.max(maxY, sy[i]);
		}
		double scale = Math.min(w / Math.max(0.001, maxX - minX), h / Math.max(0.001, maxY - minY)) * 0.92;
		double centerX = x + w / 2.0;
		double centerY = y + h / 2.0 + scale * 0.03;
		double modelCenterX = (minX + maxX) * 0.5;
		double modelCenterY = (minY + maxY) * 0.5;
		PreviewPoint[] points = new PreviewPoint[vertices.length];
		for (int i = 0; i < vertices.length; i++) {
			points[i] = new PreviewPoint(
				(int)Math.round(centerX + (sx[i] - modelCenterX) * scale),
				(int)Math.round(centerY + (sy[i] - modelCenterY) * scale),
				(float)depth[i]
			);
		}
		return points;
	}

	private static void drawBlockPreviewFaces(GuiGraphics g, PreviewPoint[] points, int color) {
		if (points == null || points.length < 8 || ((color >>> 24) & 0xFF) <= 0) return;
		// The world fill has culling and depth writes disabled: an unobstructed cube
		// shows both near and far translucent faces, rather than three capped-alpha faces.
		fillPreviewFace(g, points, color, 0, 1, 2, 3);
		fillPreviewFace(g, points, color, 0, 3, 7, 4);
		fillPreviewFace(g, points, color, 0, 1, 5, 4);
		fillPreviewFace(g, points, color, 3, 2, 6, 7);
		fillPreviewFace(g, points, color, 1, 2, 6, 5);
		fillPreviewFace(g, points, color, 4, 5, 6, 7);
	}

	private static void fillPreviewFace(GuiGraphics g, PreviewPoint[] points, int color, int a, int b, int c, int d) {
		fillPolygon(
			g,
			new int[] { points[a].x, points[b].x, points[c].x, points[d].x },
			new int[] { points[a].y, points[b].y, points[c].y, points[d].y },
			color
		);
	}

	private static void drawBlockPreviewEdges(GuiGraphics g, PreviewPoint[] points, int color, float thickness) {
		if (points == null || points.length < 8 || thickness <= 0) return;
		int[][] edges = {
			{ 0, 1 }, { 1, 5 }, { 5, 4 }, { 4, 0 },
			{ 3, 2 }, { 2, 6 }, { 6, 7 }, { 7, 3 },
			{ 0, 3 }, { 1, 2 }, { 5, 6 }, { 4, 7 }
		};
		for (int[] edge : edges) {
			PreviewPoint a = points[edge[0]];
			PreviewPoint b = points[edge[1]];
			drawPreviewLine(g, a.x, a.y, b.x, b.y, color, thickness);
		}
	}

	private static void drawPreviewLine(GuiGraphics g, int x0, int y0, int x1, int y1, int color, float thickness) {
		if (g == null || ((color >>> 24) & 0xFF) <= 0) return;
		float dx = x1 - x0;
		float dy = y1 - y0;
		float length = (float)Math.hypot(dx, dy);
		// A continuous centered strip preserves fractional framebuffer widths, including
		// zero (hidden), without magnifying the stroke with the menu's transform.
		var pose = GuiCompat.pose(g);
		pose.pushMatrix();
		pose.translate(x0, y0);
		pose.rotate((float)Math.atan2(dy, dx));
		pose.translate(-thickness / 2, -thickness / 2);
		pose.scale(length + thickness, thickness);
		g.fill(0, 0, 1, 1, color);
		pose.popMatrix();
	}

	private static void fillPolygon(GuiGraphics g, int[] xs, int[] ys, int color) {
		if (g == null || xs == null || ys == null || xs.length != ys.length || xs.length < 3) return;
		int minY = ys[0];
		int maxY = ys[0];
		for (int yy : ys) {
			minY = Math.min(minY, yy);
			maxY = Math.max(maxY, yy);
		}
		int[] intersections = new int[xs.length];
		for (int y = minY; y <= maxY; y++) {
			int count = 0;
			for (int i = 0; i < xs.length; i++) {
				int j = (i + 1) % xs.length;
				int y0 = ys[i];
				int y1 = ys[j];
				if ((y0 <= y && y1 > y) || (y1 <= y && y0 > y)) {
					intersections[count++] = xs[i] + Math.round((y - y0) * (xs[j] - xs[i]) / (float)(y1 - y0));
				}
			}
			for (int i = 1; i < count; i++) {
				int value = intersections[i];
				int k = i - 1;
				while (k >= 0 && intersections[k] > value) {
					intersections[k + 1] = intersections[k];
					k--;
				}
				intersections[k + 1] = value;
			}
			for (int i = 0; i + 1 < count; i += 2) {
				g.fill(intersections[i], y, intersections[i + 1] + 1, y + 1, color);
			}
		}
	}

	private record PreviewPoint(int x, int y, float depth) {}

}
