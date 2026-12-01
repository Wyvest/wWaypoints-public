package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.compose.ShapeElement;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class SettingsComposerCanvasRenderer {
	private SettingsComposerCanvasRenderer() {
	}

	static void renderZoomBadge(
		GuiGraphics g,
		Font font,
		float zoom,
		int canvasX,
		int canvasY,
		int canvasW,
		int mouseX,
		int mouseY,
		int[] badgeRect
	) {
		String zoomText = Math.round(zoom * 100.0F) + "%";
		int textW = font.width(zoomText);
		int pad = 5;
		int badgeW = textW + pad * 2;
		int badgeH = 14;
		int badgeX = canvasX + canvasW - badgeW - 6;
		int badgeY = canvasY - 4;
		if (badgeRect != null && badgeRect.length >= 4) {
			badgeRect[0] = badgeX;
			badgeRect[1] = badgeY;
			badgeRect[2] = badgeW;
			badgeRect[3] = badgeH;
		}
		boolean hovered = mouseX >= badgeX && mouseX <= badgeX + badgeW && mouseY >= badgeY && mouseY <= badgeY + badgeH;
		boolean zoomed = Math.abs(zoom - 1.0F) > 1.0E-4F;
		int fill = hovered ? 587202559 : (zoomed ? 352321535 : 0);
		g.fill(badgeX, badgeY, badgeX + badgeW, badgeY + badgeH, fill);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, badgeX, badgeY, badgeW, badgeH, hovered ? -7829368 : 0);
		int color = UiTheme.themedColor(zoomed ? -11756801 : (hovered ? -1 : -4208688),
			hovered || zoomed ? UiTheme.text() : UiTheme.textMuted());
		g.drawString(font, Component.literal(zoomText), badgeX + pad, badgeY + (badgeH - 9) / 2 + 1, color, false);
	}

	static void renderBackground(
		GuiGraphics g,
		int x,
		int y,
		int w,
		int h,
		boolean checkerboard,
		int checkerTile,
		boolean centerGuides,
		int centerX,
		int labelGuideY,
		float snapGX,
		float snapGY
	) {
		if (checkerboard) {
			int tile = Math.max(1, checkerTile);
			for (int cy = y; cy < y + h; cy += tile) {
				int tileH = Math.min(tile, y + h - cy);
				for (int cx = x; cx < x + w; cx += tile) {
					int tileW = Math.min(tile, x + w - cx);
					int parity = (cy - y) / tile + (cx - x) / tile & 1;
					g.fill(cx, cy, cx + tileW, cy + tileH, parity == 0 ? -3618616 : -986896);
				}
			}
		} else {
			g.fill(x, y, x + w, y + h, 637534208);
		}
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, 822083583);
		renderGuides(g, x, y, w, h, checkerboard, centerGuides, centerX, labelGuideY, snapGX, snapGY);
	}

	static void renderMultiSelectionOutline(GuiGraphics g, int[] bounds, HandleRenderer handles) {
		if (bounds == null) {
			return;
		}
		int pad = 2;
		int x = bounds[0] - pad;
		int y = bounds[1] - pad;
		int w = bounds[2] + pad * 2;
		int h = bounds[3] + pad * 2;
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, -11756801);
		if (handles != null) {
			handles.render(g, x, y, w, h, null);
		}
	}

	static void renderMarqueeOverlay(GuiGraphics g, int[] marqueeR) {
		if (marqueeR == null) {
			return;
		}
		int x = marqueeR[0];
		int y = marqueeR[1];
		int w = marqueeR[2];
		int h = marqueeR[3];
		g.fill(x, y, x + w, y + h, 541891327);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, -867394817);
	}

	static void renderHandles(GuiGraphics g, int[] centers, int handle, boolean[] visibleMask) {
		if (centers == null) {
			return;
		}
		for (int i = 0; i < centers.length; i += 2) {
			int idx = i / 2;
			if (visibleMask != null && idx < visibleMask.length && !visibleMask[idx]) continue;
			int cx = centers[i];
			int cy = centers[i + 1];
			com.wwaypoints.client.compat.GuiCompat.renderOutline(g, cx - handle - 1, cy - handle - 1, handle * 2 + 3, handle * 2 + 3, -16116702);
			g.fill(cx - handle, cy - handle, cx + handle + 1, cy + handle + 1, -1379073);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(g, cx - handle, cy - handle, handle * 2 + 1, handle * 2 + 1, -14797739);
		}
	}

	static void renderElementSelectionOverlay(
		GuiGraphics g,
		int x,
		int y,
		int w,
		int h,
		ShapeElement.Type shapeType,
		int shapeRotationDeg,
		boolean selected,
		boolean primary,
		boolean hover,
		boolean marqueeCandidate,
		boolean checkerboard,
		int selectionSize,
		boolean[] handleVisibility,
		HandleRenderer handles
	) {
		if (selected) {
			renderElementOutline(g, x - 1, y - 1, w + 2, h + 2, shapeType, shapeRotationDeg, 1078762239);
			renderElementOutline(g, x, y, w, h, shapeType, shapeRotationDeg, -11756801);
		} else if (hover) {
			renderElementOutline(g, x, y, w, h, shapeType, shapeRotationDeg, 1716296447);
		} else if (marqueeCandidate) {
			renderElementOutline(g, x, y, w, h, shapeType, shapeRotationDeg, -1437820161);
		} else if (!checkerboard) {
			renderElementOutline(g, x, y, w, h, shapeType, shapeRotationDeg, 1358954495);
		}
		if (selected && primary && selectionSize == 1 && handles != null) {
			handles.render(g, x, y, w, h, handleVisibility);
		}
	}

	@FunctionalInterface
	interface HandleRenderer {
		void render(GuiGraphics g, int x, int y, int w, int h, boolean[] visibleMask);
	}

	static void renderElementOutline(GuiGraphics g, int x, int y, int w, int h, ShapeElement.Type type, int rotationDeg, int color) {
		if (type == null || type == ShapeElement.Type.SQUARE) {
			com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, color);
			return;
		}
		switch (type) {
			case CIRCLE -> drawEllipseOutline(g, x, y, w, h, color);
			case DIAMOND -> {
				int cx = x + w / 2;
				int cy = y + h / 2;
				int xr = x + w - 1;
				int yb = y + h - 1;
				drawLine(g, cx, y, xr, cy, color);
				drawLine(g, xr, cy, cx, yb, color);
				drawLine(g, cx, yb, x, cy, color);
				drawLine(g, x, cy, cx, y, color);
			}
			case TRIANGLE -> {
				int cx = x + w / 2;
				int cy = y + h / 2;
				int xr = x + w - 1;
				int yb = y + h - 1;
				int rotMod = ((rotationDeg % 360) + 360) % 360;
				int ax;
				int ay;
				int b1x;
				int b1y;
				int b2x;
				int b2y;
				switch (rotMod) {
					case 90 -> { ax = xr; ay = cy; b1x = x; b1y = y; b2x = x; b2y = yb; }
					case 180 -> { ax = cx; ay = yb; b1x = xr; b1y = y; b2x = x; b2y = y; }
					case 270 -> { ax = x; ay = cy; b1x = xr; b1y = yb; b2x = xr; b2y = y; }
					default -> { ax = cx; ay = y; b1x = x; b1y = yb; b2x = xr; b2y = yb; }
				}
				drawLine(g, ax, ay, b1x, b1y, color);
				drawLine(g, b1x, b1y, b2x, b2y, color);
				drawLine(g, b2x, b2y, ax, ay, color);
			}
			default -> com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, color);
		}
	}

	private static void renderGuides(
		GuiGraphics g,
		int x,
		int y,
		int w,
		int h,
		boolean checkerboard,
		boolean centerGuides,
		int centerX,
		int labelGuideY,
		float snapGX,
		float snapGY
	) {
		if (centerGuides) {
			int guideColor = checkerboard ? 0xB0202020 : 0xB0E8E8E8;
			if (centerX >= x && centerX <= x + w) {
				g.fill(centerX - 1, y, centerX + 1, y + h, guideColor);
			}
			if (labelGuideY >= y && labelGuideY <= y + h) {
				g.fill(x, labelGuideY - 1, x + w, labelGuideY + 1, guideColor);
			}
		}
		if (Float.isFinite(snapGX)) {
			int snapX = Math.round(snapGX);
			g.fill(snapX, y + 4, snapX + 1, y + h - 4, -867394817);
		}
		if (Float.isFinite(snapGY)) {
			int snapY = Math.round(snapGY);
			g.fill(x + 4, snapY, x + w - 4, snapY + 1, -867394817);
		}
	}

	private static void drawEllipseOutline(GuiGraphics g, int x, int y, int w, int h, int color) {
		int segments = Math.max(24, Math.min(64, (int)(Math.max(w, h) * 0.6F)));
		double cx = x + w / 2.0;
		double cy = y + h / 2.0;
		double rx = Math.max(1.0, (w - 1) / 2.0);
		double ry = Math.max(1.0, (h - 1) / 2.0);
		int prevX = (int)Math.round(cx + rx);
		int prevY = (int)Math.round(cy);
		for (int i = 1; i <= segments; i++) {
			double theta = 2.0 * Math.PI * i / segments;
			int nx = (int)Math.round(cx + rx * Math.cos(theta));
			int ny = (int)Math.round(cy + ry * Math.sin(theta));
			drawLine(g, prevX, prevY, nx, ny, color);
			prevX = nx;
			prevY = ny;
		}
	}

	private static void drawLine(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
		int dx = Math.abs(x1 - x0);
		int dy = Math.abs(y1 - y0);
		int sx = x0 < x1 ? 1 : -1;
		int sy = y0 < y1 ? 1 : -1;
		int err = dx - dy;
		int x = x0;
		int y = y0;
		int safety = dx + dy + 2;
		while (safety-- > 0) {
			g.fill(x, y, x + 1, y + 1, color);
			if (x == x1 && y == y1) break;
			int e2 = 2 * err;
			if (e2 > -dy) { err -= dy; x += sx; }
			if (e2 < dx) { err += dx; y += sy; }
		}
	}
}







