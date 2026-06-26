package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.render.LabelCompositionRenderer;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.util.Mth;

final class SettingsComposerCanvasModel {
	private SettingsComposerCanvasModel() {
	}

	static float labelHeightOffsetPx(ModConfig cfg, float defaultLabelHeightBlocks, float pixelsPerBlock, float zoom) {
		float labelHeight = cfg != null && Float.isFinite(cfg.labelEyeOffset) ? cfg.labelEyeOffset : defaultLabelHeightBlocks;
		return (defaultLabelHeightBlocks - labelHeight) * pixelsPerBlock * Math.max(0.25F, zoom);
	}

	static float labelHeightWorldY(ModConfig cfg, float defaultLabelHeightBlocks, float pixelsPerBlock) {
		float labelHeight = cfg != null && Float.isFinite(cfg.labelEyeOffset) ? cfg.labelEyeOffset : defaultLabelHeightBlocks;
		return (defaultLabelHeightBlocks - labelHeight) * pixelsPerBlock;
	}

	static boolean hitLabelHeightGuide(
		boolean innerContains,
		float guideY,
		double mouseY,
		float screenScale
	) {
		return innerContains && Math.abs(mouseY - guideY) <= Math.max(5.0F, 4.0F * Math.max(1.0F, screenScale));
	}

	static boolean viewChanged(float zoom, float panX, float panY) {
		return Math.abs(zoom - 1.0F) > 1.0E-4F || Math.abs(panX) > 0.5F || Math.abs(panY) > 0.5F;
	}

	static int[] innerRect(int canvasX, int canvasY, int canvasW, int canvasH) {
		int x0 = canvasX + 10;
		int y0 = canvasY + 26;
		int x1 = x0 + Math.max(1, canvasW - 20);
		int y1 = y0 + Math.max(1, canvasH - 34);
		return new int[]{x0, y0, x1, y1};
	}

	static boolean innerContains(double mouseX, double mouseY, int canvasX, int canvasY, int canvasW, int canvasH) {
		int canvasInnerX = canvasX + 10;
		int canvasInnerY = canvasY + 26;
		int canvasInnerW = Math.max(1, canvasW - 20);
		int canvasInnerH = Math.max(1, canvasH - 34);
		return mouseX >= canvasInnerX && mouseX <= canvasInnerX + canvasInnerW && mouseY >= canvasInnerY && mouseY <= canvasInnerY + canvasInnerH;
	}

	static int gutterPx(float screenScale) {
		return Math.max(4, Math.round(6.0F * Math.max(1.0F, screenScale)));
	}

	static int handleDraw(float screenScale) {
		return Math.max(4, Math.round(4.0F * Math.max(1.0F, screenScale)));
	}

	static int handleHit(float screenScale) {
		return Math.max(9, Math.round(7.0F * Math.max(1.0F, screenScale)));
	}

	static float snapThreshold(float screenScale) {
		return Math.max(5.0F, 4.0F * Math.max(1.0F, screenScale));
	}

	static int checkerTileSize(int w, int h) {
		int area = Math.max(0, w) * Math.max(0, h);
		if (area > 900000) {
			return 32;
		}
		if (area > 450000) {
			return 24;
		}
		if (area > 220000) {
			return 16;
		}
		return 8;
	}

	static int marqueeThreshold(float screenScale) {
		return Math.max(3, Math.round(2.0F * Math.max(1.0F, screenScale)));
	}

	static float[] unboundedOffsetRange() {
		return new float[]{-100000.0F, 100000.0F};
	}

	static float[] clampGroupDelta(
		Set<String> selection,
		Function<String, Integer> kindIndex,
		int[] elementW,
		int[] elementH,
		float[] startOffX,
		float[] startOffY,
		float dxWorld,
		float dyWorld
	) {
		float outDx = dxWorld;
		float outDy = dyWorld;
		if (selection == null) {
			return new float[]{outDx, outDy};
		}
		for (String kind : selection) {
			int idx = kindIndex.apply(kind);
			if (idx >= 0 && elementW[idx] > 0 && elementH[idx] > 0) {
				float[] rangeX = unboundedOffsetRange();
				float[] rangeY = unboundedOffsetRange();
				float sx = startOffX[idx];
				float sy = startOffY[idx];
				if (outDx > 0.0F) {
					outDx = Math.min(outDx, rangeX[1] - sx);
				} else if (outDx < 0.0F) {
					outDx = Math.max(outDx, rangeX[0] - sx);
				}
				if (outDy > 0.0F) {
					outDy = Math.min(outDy, rangeY[1] - sy);
				} else if (outDy < 0.0F) {
					outDy = Math.max(outDy, rangeY[0] - sy);
				}
			}
		}
		return new float[]{outDx, outDy};
	}

	static int[] marqueeRect(boolean active, double startX, double startY, double currentX, double currentY, int threshold) {
		if (!active) {
			return null;
		}
		double dx = currentX - startX;
		double dy = currentY - startY;
		if (Math.hypot(dx, dy) < threshold) {
			return null;
		}
		int x0 = (int)Math.round(Math.min(startX, currentX));
		int y0 = (int)Math.round(Math.min(startY, currentY));
		int x1 = (int)Math.round(Math.max(startX, currentX));
		int y1 = (int)Math.round(Math.max(startY, currentY));
		return new int[]{x0, y0, x1 - x0, y1 - y0};
	}

	static boolean rectsOverlap(float ax, float ay, float aw, float ah, float bx, float by, float bw, float bh) {
		return ax + aw >= bx && ax <= bx + bw && ay + ah >= by && ay <= by + bh;
	}

	static boolean rectsOverlapInterior(float ax, float ay, float aw, float ah, float bx, float by, float bw, float bh) {
		return ax + aw > bx && ax < bx + bw && ay + ah > by && ay < by + bh;
	}

	static Set<String> marqueeCandidates(
		int[] marqueeRect,
		float[] elementX,
		float[] elementY,
		float[] elementW,
		float[] elementH,
		IntFunction<String> kindForIndex
	) {
		if (marqueeRect == null) {
			return Collections.emptySet();
		}
		LinkedHashSet<String> candidates = new LinkedHashSet<>();
		int x0 = marqueeRect[0];
		int y0 = marqueeRect[1];
		for (int i = 0; i < 4; i++) {
			if (elementW[i] > 0.0F && elementH[i] > 0.0F) {
				if (rectsOverlap(elementX[i], elementY[i], elementW[i], elementH[i], x0, y0, marqueeRect[2], marqueeRect[3])) {
					candidates.add(kindForIndex.apply(i));
				}
			}
		}
		return candidates;
	}

	static float updateLabelHeightDrag(
		double dragStartY,
		float dragStartValue,
		double mouseY,
		float pixelsPerBlock,
		float zoom,
		float minBlocks,
		float maxBlocks
	) {
		float pxPerBlock = pixelsPerBlock * Math.max(0.25F, zoom);
		float deltaBlocks = (float)((dragStartY - mouseY) / Math.max(1.0F, pxPerBlock));
		return Mth.clamp(dragStartValue + deltaBlocks, minBlocks, maxBlocks);
	}

	static float previewScale(float canvasScale, float stylistCanvasBoost, float zoom) {
		return canvasScale * stylistCanvasBoost * zoom;
	}

	static LabelCompositionRenderer.CompositionLayout layout(
		Font font,
		ModConfig cfg,
		LabelComposition comp,
		com.wwaypoints.client.Waypoint previewWaypoint,
		int distanceBlocks
	) {
		if (cfg == null || comp == null || font == null) {
			return null;
		}
		return LabelCompositionRenderer.layoutLabelComposition(font, cfg, comp, previewWaypoint, distanceBlocks);
	}

	static void computeElementRects(
		LabelCompositionRenderer.CompositionLayout layout,
		float previewScale,
		float canvasCenterX,
		float canvasCenterY,
		int[] screenX,
		int[] screenY,
		int[] screenW,
		int[] screenH,
		float[] screenXF,
		float[] screenYF,
		float[] screenWF,
		float[] screenHF
	) {
		clearElementRects(screenX, screenY, screenW, screenH, screenXF, screenYF, screenWF, screenHF);
		if (layout == null) {
			return;
		}
		for (LabelCompositionRenderer.CompositionElementLayout element : layout.elements) {
			if (element != null && element.index >= 0 && element.index < 4) {
				LabelCompositionRenderer.CompositionRect rect = element.bgRect;
				float fx0 = canvasCenterX + rect.x * previewScale;
				float fy0 = canvasCenterY + rect.y * previewScale;
				float fx1 = canvasCenterX + rect.right() * previewScale;
				float fy1 = canvasCenterY + rect.bottom() * previewScale;
				int sx0 = (int)Math.floor(fx0);
				int sy0 = (int)Math.floor(fy0);
				int sx1 = (int)Math.ceil(fx1);
				int sy1 = (int)Math.ceil(fy1);
				int idx = element.index;
				screenXF[idx] = fx0;
				screenYF[idx] = fy0;
				screenWF[idx] = Math.max(0.001F, fx1 - fx0);
				screenHF[idx] = Math.max(0.001F, fy1 - fy0);
				screenX[idx] = sx0;
				screenY[idx] = sy0;
				screenW[idx] = Math.max(1, sx1 - sx0);
				screenH[idx] = Math.max(1, sy1 - sy0);
			}
		}
	}

	static int[] handleCenters(int x, int y, int w, int h, int outset) {
		return new int[]{
			x - outset, y - outset, x + w / 2, y - outset, x + w + outset, y - outset, x + w + outset, y + h / 2,
			x + w + outset, y + h + outset, x + w / 2, y + h + outset, x - outset, y + h + outset, x - outset, y + h / 2
		};
	}

	static int handleOutset(int draw, int hit) {
		return Math.max(draw + 3, hit + 2);
	}

	private static void clearElementRects(
		int[] screenX,
		int[] screenY,
		int[] screenW,
		int[] screenH,
		float[] screenXF,
		float[] screenYF,
		float[] screenWF,
		float[] screenHF
	) {
		for (int i = 0; i < 4; i++) {
			screenX[i] = 0;
			screenY[i] = 0;
			screenW[i] = 0;
			screenH[i] = 0;
			screenXF[i] = 0.0F;
			screenYF[i] = 0.0F;
			screenWF[i] = 0.0F;
			screenHF[i] = 0.0F;
		}
	}
}







