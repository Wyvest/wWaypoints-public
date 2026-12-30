package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import java.util.Set;

final class SettingsComposerCanvasViewport {
	private SettingsComposerCanvasViewport() {
	}

	static int[] innerRect(SettingsScreen screen) {
		return SettingsComposerCanvasModel.innerRect(screen.composerCanvasX, screen.composerCanvasY, screen.composerCanvasW, screen.composerCanvasH);
	}

	static int gutterPx(SettingsScreen screen) {
		return SettingsComposerCanvasModel.gutterPx(screen.screenScale);
	}

	static float[] clampGroupDelta(SettingsScreen screen, float[] startOffX, float[] startOffY, float dxWorld, float dyWorld) {
		return SettingsComposerCanvasModel.clampGroupDelta(
			screen.composerSelection,
			screen::composerKindIndex,
			screen.composerElScreenW,
			screen.composerElScreenH,
			startOffX,
			startOffY,
			dxWorld,
			dyWorld
		);
	}

	static void clampElementOffsets(SettingsScreen screen, ModConfig cfg, LabelComposition comp, String kind) {
		Object el = screen.composerElementForKind(comp, kind);
		if (el != null) {
			int idx = screen.composerKindIndex(kind);
			if (idx >= 0) {
				if (screen.composerElScreenW[idx] <= 0 || screen.composerElScreenH[idx] <= 0) {
					SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
				}

				float[] rx = SettingsComposerCanvasModel.unboundedOffsetRange();
				float[] ry = SettingsComposerCanvasModel.unboundedOffsetRange();
				float ox = Mth.clamp(screen.composerOffsetX(el), rx[0], rx[1]);
				float oy = Mth.clamp(screen.composerOffsetY(el), ry[0], ry[1]);
				screen.composerSetOffsets(el, ox, oy);
			}
		}
	}

	static boolean innerContains(SettingsScreen screen, double mouseX, double mouseY) {
		return SettingsComposerCanvasModel.innerContains(mouseX, mouseY, screen.composerCanvasX, screen.composerCanvasY, screen.composerCanvasW, screen.composerCanvasH);
	}

	static int handleDraw(SettingsScreen screen) {
		return SettingsComposerCanvasModel.handleDraw(screen.screenScale);
	}

	static int handleHit(SettingsScreen screen) {
		return SettingsComposerCanvasModel.handleHit(screen.screenScale);
	}

	static float snapThreshold(SettingsScreen screen) {
		return SettingsComposerCanvasModel.snapThreshold(screen.screenScale);
	}

	static int checkerTileSize(int w, int h) {
		return SettingsComposerCanvasModel.checkerTileSize(w, h);
	}

	static int canvasCenterX(SettingsScreen screen) {
		return screen.composerCanvasX + screen.composerCanvasW / 2;
	}

	static int canvasCenterY(SettingsScreen screen) {
		return screen.composerCanvasY + Math.max(20, screen.composerCanvasH / 2);
	}

	static float labelHeightOffsetPx(SettingsScreen screen, ModConfig cfg) {
		return SettingsComposerCanvasModel.labelHeightOffsetPx(
			cfg,
			SettingsScreen.COMPOSER_DEFAULT_LABEL_HEIGHT_BLOCKS,
			SettingsScreen.COMPOSER_LABEL_HEIGHT_PIXELS_PER_BLOCK,
			screen.composerCanvasZoom
		);
	}

	static float labelHeightGuideY(SettingsScreen screen, ModConfig cfg) {
		return canvasViewCenterY(screen, cfg);
	}

	static float canvasViewCenterX(SettingsScreen screen) {
		return canvasCenterX(screen) + screen.composerCanvasPanX;
	}

	static float canvasViewCenterY(SettingsScreen screen, ModConfig cfg) {
		return canvasCenterY(screen) + screen.composerCanvasPanY + labelHeightOffsetPx(screen, cfg);
	}

	static boolean hitLabelHeightGuide(SettingsScreen screen, ModConfig cfg, double mouseX, double mouseY) {
		return SettingsComposerCanvasModel.hitLabelHeightGuide(
			screen.composerCenterGuides,
			innerContains(screen, mouseX, mouseY),
			labelHeightGuideY(screen, cfg),
			mouseY,
			screen.screenScale
		);
	}

	static boolean canvasViewChanged(SettingsScreen screen) {
		return SettingsComposerCanvasModel.viewChanged(screen.composerCanvasZoom, screen.composerCanvasPanX, screen.composerCanvasPanY);
	}

	static void resetCanvasView(SettingsScreen screen) {
		screen.composerCanvasZoom = 1.0F;
		screen.composerCanvasPanX = 0.0F;
		screen.composerCanvasPanY = 0.0F;
	}

	static void updateLabelHeightDrag(SettingsScreen screen, ModConfig cfg, double mouseY) {
		if (cfg == null) {
			return;
		}
		cfg.labelEyeOffset = SettingsComposerCanvasModel.updateLabelHeightDrag(
			screen.composerLabelHeightDragStartY,
			screen.composerLabelHeightDragStartValue,
			mouseY,
			SettingsScreen.COMPOSER_LABEL_HEIGHT_PIXELS_PER_BLOCK,
			screen.composerCanvasZoom,
			SettingsScreen.COMPOSER_LABEL_HEIGHT_MIN_BLOCKS,
			SettingsScreen.COMPOSER_LABEL_HEIGHT_MAX_BLOCKS
		);
	}

	static float previewScale(SettingsScreen screen, ModConfig cfg) {
		return SettingsComposerCanvasModel.previewScale(screen.composerCanvasScale, SettingsScreen.STYLIST_CANVAS_BOOST, screen.composerCanvasZoom);
	}

	static void computeElementRects(SettingsScreen screen, ModConfig cfg, LabelComposition comp) {
		SettingsComposerCanvasModel.computeElementRects(
			cfg != null && comp != null ? screen.composerLayout(cfg, comp) : null,
			cfg != null ? previewScale(screen, cfg) : 0.0F,
			canvasViewCenterX(screen),
			cfg != null ? canvasViewCenterY(screen, cfg) : canvasCenterY(screen),
			screen.composerElScreenX,
			screen.composerElScreenY,
			screen.composerElScreenW,
			screen.composerElScreenH,
			screen.composerElScreenXF,
			screen.composerElScreenYF,
			screen.composerElScreenWF,
			screen.composerElScreenHF
		);
	}

	static int[] handleCenters(SettingsScreen screen, int x, int y, int w, int h) {
		return SettingsComposerCanvasModel.handleCenters(x, y, w, h, handleOutset(screen));
	}

	static int handleOutset(SettingsScreen screen) {
		return SettingsComposerCanvasModel.handleOutset(handleDraw(screen), handleHit(screen));
	}

	static void renderHandles(SettingsScreen screen, GuiGraphics g, int x, int y, int w, int h, boolean[] visibleMask) {
		int handle = handleDraw(screen);
		int[] c = handleCenters(screen, x, y, w, h);
		SettingsComposerCanvasRenderer.renderHandles(g, c, handle, visibleMask);
	}
}







