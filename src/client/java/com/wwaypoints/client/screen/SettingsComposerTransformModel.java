package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.render.LabelCompositionRenderer;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.util.Mth;

final class SettingsComposerTransformModel {
	private SettingsComposerTransformModel() {
	}

	static boolean hitGroupHandle(SettingsScreen screen, double mouseX, double mouseY) {
		int[] b = screen.composerSelectionBounds();
		if (b == null) {
			return false;
		}
		int pad = 2;
		int[] c = SettingsComposerCanvasViewport.handleCenters(screen, b[0] - pad, b[1] - pad, b[2] + pad * 2, b[3] + pad * 2);
		int handle = screen.composerHandleHit();
		for (int i = 0; i < c.length; i += 2) {
			if (Math.abs(mouseX - c[i]) <= handle && Math.abs(mouseY - c[i + 1]) <= handle) {
				return true;
			}
		}
		return false;
	}

	static void beginGroupDrag(SettingsScreen screen, LabelComposition comp, double mouseX, double mouseY) {
		screen.composerDragActive = true;
		screen.composerDragStartMx = mouseX;
		screen.composerDragStartMy = mouseY;
		screen.composerSnapLockAnchorX = 0;
		screen.composerSnapLockAnchorY = 0;
		screen.composerSnapLockTierX = 1;
		screen.composerSnapLockTierY = 1;
		screen.composerSnapLockTargetX = Float.NaN;
		screen.composerSnapLockTargetY = Float.NaN;
		float[] b = screen.composerSelectionBoundsF();
		if (b != null) {
			screen.composerSnapStartL = b[0];
			screen.composerSnapStartCX = b[0] + b[2] / 2.0F;
			screen.composerSnapStartR = b[0] + b[2];
			screen.composerSnapStartT = b[1];
			screen.composerSnapStartCY = b[1] + b[3] / 2.0F;
			screen.composerSnapStartB = b[1] + b[3];
		}

		for (int i = 0; i < 4; i++) {
			screen.composerDragStartOffX[i] = 0.0F;
			screen.composerDragStartOffY[i] = 0.0F;
		}

		for (String kind : screen.composerSelection) {
			int idx = screen.composerKindIndex(kind);
			if (idx >= 0) {
				Object el = screen.composerElementForKind(comp, kind);
				if (el != null) {
					screen.composerDragStartOffX[idx] = screen.composerOffsetX(el);
					screen.composerDragStartOffY[idx] = screen.composerOffsetY(el);
				}
			}
		}
	}

	static void beginGroupResize(SettingsScreen screen, ModConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
		screen.composerResizeActive = true;
		float[] b = screen.composerSelectionBoundsF();
		if (b == null) {
			return;
		}
		screen.composerResizeGroupCenterX = b[0] + b[2] / 2.0;
		screen.composerResizeGroupCenterY = b[1] + b[3] / 2.0;
		float previewScale = Math.max(0.01F, SettingsComposerCanvasViewport.previewScale(screen, cfg));
		screen.composerResizeStartCenterWorldX = (screen.composerResizeGroupCenterX - SettingsComposerCanvasViewport.canvasViewCenterX(screen)) / previewScale;
		screen.composerResizeStartCenterWorldY = (screen.composerResizeGroupCenterY - SettingsComposerCanvasViewport.canvasViewCenterY(screen, cfg)) / previewScale;
		double startR = Math.max(6.0, Math.hypot(mouseX - screen.composerResizeGroupCenterX, mouseY - screen.composerResizeGroupCenterY));
		screen.composerResizeCenterX = screen.composerResizeGroupCenterX;
		screen.composerResizeCenterY = screen.composerResizeGroupCenterY;
		screen.composerResizeOutX = (mouseX - screen.composerResizeGroupCenterX) / startR;
		screen.composerResizeOutY = (mouseY - screen.composerResizeGroupCenterY) / startR;
		screen.composerResizeStartProj = startR;

		screen.composerResizeStartGroupOffX = comp.groupOffsetX;
		screen.composerResizeStartGroupOffY = comp.groupOffsetY;
		Map<String, Float> startNatY = SettingsComposerChangeCoordinator.naturalYWorld(screen, cfg, comp);
		for (int i = 0; i < 4; i++) {
			String kindK = screen.composerKindForIndex(i);
			Object elK = screen.composerElementForKind(comp, kindK);
			screen.composerResizeStartScaleMulti[i] = elK != null ? screen.composerElementScale(elK) : 1.0F;
			screen.composerResizeStartScaleMultiY[i] = elK != null ? screen.composerElementScaleY(elK) : 1.0F;
			screen.composerResizeStartOffX[i] = elK != null ? screen.composerOffsetX(elK) : 0.0F;
			screen.composerResizeStartOffY[i] = elK != null ? screen.composerOffsetY(elK) : 0.0F;
			Float natY = startNatY.get(kindK);
			screen.composerResizeStartWorldX[i] = screen.composerResizeStartGroupOffX + screen.composerResizeStartOffX[i];
			screen.composerResizeStartWorldY[i] = (natY != null ? natY : 0.0F) + screen.composerResizeStartGroupOffY + screen.composerResizeStartOffY[i];
		}
	}

	static float[] computeSnap(SettingsScreen screen, float[] startBox, float dxIn, float dyIn) {
		SettingsComposerSnapModel.SnapResult result = SettingsComposerSnapModel.compute(
			startBox,
			dxIn,
			dyIn,
			screen.composerSnapThreshold(),
			new SettingsComposerSnapModel.StartState(
				screen.composerSnapStartL,
				screen.composerSnapStartCX,
				screen.composerSnapStartR,
				screen.composerSnapStartT,
				screen.composerSnapStartCY,
				screen.composerSnapStartB
			),
			new SettingsComposerSnapModel.LockState(
				screen.composerSnapLockAnchorX,
				screen.composerSnapLockAnchorY,
				screen.composerSnapLockTierX,
				screen.composerSnapLockTierY,
				screen.composerSnapLockTargetX,
				screen.composerSnapLockTargetY
			),
			(l, cx, r, thr) -> pickSnapX(screen, l, cx, r, thr),
			(t, cy, b, thr) -> pickSnapY(screen, t, cy, b, thr)
		);
		screen.composerSnapGX = result.guideX();
		screen.composerSnapGY = result.guideY();
		SettingsComposerSnapModel.LockState lock = result.lock();
		screen.composerSnapLockAnchorX = lock.anchorX();
		screen.composerSnapLockAnchorY = lock.anchorY();
		screen.composerSnapLockTierX = lock.tierX();
		screen.composerSnapLockTierY = lock.tierY();
		screen.composerSnapLockTargetX = lock.targetX();
		screen.composerSnapLockTargetY = lock.targetY();
		return new float[]{result.dx(), result.dy()};
	}

	static float[] pickSnapX(SettingsScreen screen, float l, float cx, float r, float thr) {
		return SettingsComposerSnapModel.pickSnapX(
			l,
			cx,
			r,
			thr,
			SettingsComposerCanvasViewport.canvasCenterX(screen),
			screen.composerCanvasInnerRect(),
			screen.composerGutterPx(),
			screen.composerSelection,
			screen::composerKindForIndex,
			screen.composerElScreenXF,
			screen.composerElScreenWF,
			screen.composerElScreenHF
		);
	}

	static float[] pickSnapY(SettingsScreen screen, float t, float cy, float b, float thr) {
		return SettingsComposerSnapModel.pickSnapY(
			t,
			cy,
			b,
			thr,
			SettingsComposerCanvasViewport.canvasCenterY(screen),
			screen.composerCanvasInnerRect(),
			screen.composerGutterPx(),
			screen.composerSelection,
			screen::composerKindForIndex,
			screen.composerElScreenYF,
			screen.composerElScreenWF,
			screen.composerElScreenHF
		);
	}

	static void updateDrag(SettingsScreen screen, ModConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
		if (screen.composerSelection.isEmpty()) {
			return;
		}
		float previewScale = Math.max(0.01F, SettingsComposerCanvasViewport.previewScale(screen, cfg));
		float dxPixels = (float)(mouseX - screen.composerDragStartMx);
		float dyPixels = (float)(mouseY - screen.composerDragStartMy);
		if (cfg != null && cfg.labelStylistAlwaysCenterHorizontally) {
			dxPixels = 0.0F;
		}
		screen.composerSnapGX = Float.NaN;
		screen.composerSnapGY = Float.NaN;
		if (!UiInputUtil.isCtrlDown()) {
			float[] b = screen.composerSelectionBoundsF();
			if (b != null) {
				float[] snapped = computeSnap(screen, b, dxPixels, dyPixels);
				dxPixels = snapped[0];
				dyPixels = snapped[1];
			}
		}

		float worldDx = dxPixels / previewScale;
		float worldDy = dyPixels / previewScale;
		if (cfg != null && cfg.labelStylistAlwaysCenterHorizontally) {
			worldDx = 0.0F;
		}
		float[] clamped = screen.composerClampGroupDelta(cfg, comp, screen.composerDragStartOffX, screen.composerDragStartOffY, worldDx, worldDy);
		worldDx = clamped[0];
		worldDy = clamped[1];

		for (String kind : screen.composerSelection) {
			int idx = screen.composerKindIndex(kind);
			if (idx >= 0) {
				Object el = screen.composerElementForKind(comp, kind);
				if (el != null) {
					screen.composerSetOffsets(el, screen.composerDragStartOffX[idx] + worldDx, screen.composerDragStartOffY[idx] + worldDy);
				}
			}
		}

		SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
	}

	static void restoreCentersFromResizeSnapshot(SettingsScreen screen, ModConfig cfg, LabelComposition comp) {
		restoreCentersFromResizeSnapshot(screen, cfg, comp, screen.composerResizeStartWorldX, screen.composerResizeStartWorldY);
	}

	static void updateResize(SettingsScreen screen, ModConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
		if (screen.composerSelection.isEmpty()) {
			return;
		}
		double curOffX = mouseX - screen.composerResizeCenterX;
		double curOffY = mouseY - screen.composerResizeCenterY;
		double projRaw = curOffX * screen.composerResizeOutX + curOffY * screen.composerResizeOutY;
		double proj = Math.max(6.0, projRaw);
		double startProj = Math.max(6.0, screen.composerResizeStartProj);
		float f = (float)(proj / startProj);
		f = Math.max(0.02F, f);
		boolean singleSelect = screen.composerSelectionSize() < 2;
		if (!singleSelect) {
			float effF = f;
			for (int i = 0; i < 4; i++) {
				String kk = screen.composerKindForIndex(i);
				if (!screen.composerSelection.contains(kk)) {
					continue;
				}
				float cs = Math.max(1.0E-4F, screen.composerResizeStartScaleMulti[i]);
				effF = Math.min(effF, SettingsScreen.COMPOSER_ELEMENT_SCALE_MAX / cs);
				effF = Math.max(effF, SettingsScreen.COMPOSER_ELEMENT_SCALE_MIN / cs);
			}
			screen.composerApplySelectionScaleFromSnapshot(
				cfg,
				comp,
				screen.composerSelection,
				screen.composerResizeStartScaleMulti,
				screen.composerResizeStartScaleMultiY,
				screen.composerResizeStartWorldX,
				screen.composerResizeStartWorldY,
				screen.composerResizeStartCenterWorldX,
				screen.composerResizeStartCenterWorldY,
				effF
			);
			for (String kindx : screen.composerSelection) {
				screen.composerClampElementOffsets(cfg, comp, kindx);
			}
			SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
			return;
		}

		String primary = screen.composerSelectionPrimary();
		Object selected = screen.composerElementForKind(comp, primary);
		if (selected == null) {
			return;
		}

		if (selected instanceof ShapeElement sh && screen.composerResizeHandleIdx >= 0) {
			// Handle indices: 0=TL, 1=T, 2=TR, 3=R, 4=BR, 5=B, 6=BL, 7=L
			int hi = screen.composerResizeHandleIdx;
			boolean corner = hi == 0 || hi == 2 || hi == 4 || hi == 6;
			boolean affectsX = !corner && (hi == 3 || hi == 7);
			boolean affectsY = !corner && (hi == 1 || hi == 5);
			int signX = (hi == 2 || hi == 3 || hi == 4) ? 1 : (hi == 0 || hi == 6 || hi == 7) ? -1 : 0;
			int signY = (hi == 4 || hi == 5 || hi == 6) ? 1 : (hi == 0 || hi == 1 || hi == 2) ? -1 : 0;
			float fX = 1.0F;
			float fY = 1.0F;
			if (corner) {
				screen.composerSetShapeScale(sh, screen.composerResizeStartScale * f, screen.composerResizeStartScaleY * f);
				restoreCentersFromResizeSnapshot(screen, cfg, comp);
				SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
				for (String kindx : screen.composerSelection) {
					screen.composerClampElementOffsets(cfg, comp, kindx);
				}
				SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
				return;
			}
			if (affectsX && screen.composerResizeStartHalfW > 1.0E-3F) {
				fX = sideResizeFactor(screen.composerResizeStartHalfW, signX, screen.composerResizeOutX * startProj, curOffX);
			}
			if (affectsY && screen.composerResizeStartHalfH > 1.0E-3F) {
				fY = sideResizeFactor(screen.composerResizeStartHalfH, signY, screen.composerResizeOutY * startProj, curOffY);
			}
			// Map screen-axis factors to un-rotated scaleX/scaleY based on rotation.
			// For 90Ã‚Â°/270Ã‚Â°, the rotated bbox swaps axes: screen-X stretches un-rotated Y and vice versa.
			int rotMod = ((sh.rotationDeg % 360) + 360) % 360;
			float scaleXNew;
			float scaleYNew;
			if (rotMod == 90 || rotMod == 270) {
				scaleXNew = screen.composerResizeStartScale * fY;
				scaleYNew = screen.composerResizeStartScaleY * fX;
			} else {
				scaleXNew = screen.composerResizeStartScale * fX;
				scaleYNew = screen.composerResizeStartScaleY * fY;
			}
			screen.composerSetShapeScale(sh, scaleXNew, scaleYNew);
		} else {
			screen.composerSetElementScale(selected, screen.composerResizeStartScale * f);
		}

		restoreCentersFromResizeSnapshot(screen, cfg, comp);
		SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
		for (String kindx : screen.composerSelection) {
			screen.composerClampElementOffsets(cfg, comp, kindx);
		}
		SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
	}

	/** The handle sits outside the shape, so only the pointer's movement since the press may resize it. */
	static float sideResizeFactor(float startHalf, int sign, double pressOffset, double pointerOffset) {
		return Mth.clamp((float)((startHalf + sign * (pointerOffset - pressOffset)) / startHalf), 0.05F, 16.0F);
	}

	static int[] marqueeRect(SettingsScreen screen) {
		return SettingsComposerCanvasModel.marqueeRect(
			screen.composerMarqueeActive,
			screen.composerMarqueeStartX,
			screen.composerMarqueeStartY,
			screen.composerMarqueeCurX,
			screen.composerMarqueeCurY,
			SettingsComposerCanvasModel.marqueeThreshold(screen.screenScale)
		);
	}

	static void commitMarquee(SettingsScreen screen) {
		screen.composerSelectedKind = SettingsComposerSelectionModel.commitMarquee(
			marqueeRect(screen),
			screen.composerElScreenXF,
			screen.composerElScreenYF,
			screen.composerElScreenWF,
			screen.composerElScreenHF,
			screen.composerMarqueeAdditive,
			screen.composerMarqueeBaseline,
			screen.composerSelection,
			screen::composerKindForIndex
		);
	}

	static Map<String, Float> naturalYWorld(Supplier<LabelCompositionRenderer.CompositionLayout> layoutSupplier) {
		LinkedHashMap<String, Float> out = new LinkedHashMap<>();
		LabelCompositionRenderer.CompositionLayout layout = layoutSupplier != null ? layoutSupplier.get() : null;
		if (layout != null) {
			for (LabelCompositionRenderer.CompositionElementLayout element : layout.elements) {
				out.put(element.kind, element.naturalCenterY);
			}
		}
		return out;
	}

	static void reorderPreservingY(
		LabelComposition comp,
		Supplier<LabelCompositionRenderer.CompositionLayout> layoutSupplier,
		Runnable mutate
	) {
		Map<String, Float> preY = naturalYWorld(layoutSupplier);
		mutate.run();
		Map<String, Float> postY = naturalYWorld(layoutSupplier);
		preserveWorldY(comp, preY, postY);
	}

	static boolean centerCompositionBounds(
		LabelComposition comp,
		Supplier<LabelCompositionRenderer.CompositionLayout> layoutSupplier,
		boolean horizontal,
		boolean vertical,
		Runnable recompute
	) {
		if (comp == null || (!horizontal && !vertical)) {
			return false;
		}
		Bounds bounds = boundsFor(layoutSupplier, null);
		if (bounds == null) {
			return false;
		}
		boolean changed = applyCompositionCenter(
			comp,
			(bounds.minX + bounds.maxX) * 0.5F,
			(bounds.minY + bounds.maxY) * 0.5F,
			horizontal,
			vertical
		);
		if (changed && recompute != null) {
			recompute.run();
		}
		return changed;
	}

	static boolean applyCompositionCenter(LabelComposition comp, float centerX, float centerY, boolean horizontal, boolean vertical) {
		if (comp == null || (!horizontal && !vertical)) {
			return false;
		}
		boolean changed = false;
		if (horizontal && Math.abs(centerX) > 0.001F) {
			comp.groupOffsetX -= centerX;
			changed = true;
		}
		if (vertical && Math.abs(centerY) > 0.001F) {
			comp.groupOffsetY -= centerY;
			changed = true;
		}
		return changed;
	}

	static boolean centerElementKindsBounds(
		LabelComposition comp,
		Collection<String> kinds,
		Supplier<LabelCompositionRenderer.CompositionLayout> layoutSupplier,
		boolean horizontal,
		boolean vertical,
		Runnable recompute
	) {
		if (comp == null || kinds == null || kinds.isEmpty() || (!horizontal && !vertical)) {
			return false;
		}
		Set<String> targets = new LinkedHashSet<>(kinds);
		Bounds bounds = boundsFor(layoutSupplier, targets);
		if (bounds == null) {
			return false;
		}
		float dx = horizontal ? -((bounds.minX + bounds.maxX) * 0.5F) : 0.0F;
		float dy = vertical ? -((bounds.minY + bounds.maxY) * 0.5F) : 0.0F;
		if (Math.abs(dx) <= 0.001F && Math.abs(dy) <= 0.001F) {
			return false;
		}
		boolean changed = false;
		for (String kind : targets) {
			Object el = comp.elementForKind(kind);
			if (el != null) {
				SettingsComposerElementModel.setOffsets(
					el,
					SettingsComposerElementModel.offsetX(el) + dx,
					SettingsComposerElementModel.offsetY(el) + dy
				);
				changed = true;
			}
		}
		if (changed && recompute != null) {
			recompute.run();
		}
		return changed;
	}

	static boolean elementNeedsCentering(
		Collection<String> kinds,
		Supplier<LabelCompositionRenderer.CompositionLayout> layoutSupplier,
		boolean horizontal,
		boolean vertical
	) {
		if (kinds == null || kinds.isEmpty() || (!horizontal && !vertical)) {
			return false;
		}
		Bounds bounds = boundsFor(layoutSupplier, new LinkedHashSet<>(kinds));
		if (bounds == null) {
			return false;
		}
		return horizontal && Math.abs((bounds.minX + bounds.maxX) * 0.5F) > 0.001F
			|| vertical && Math.abs((bounds.minY + bounds.maxY) * 0.5F) > 0.001F;
	}

	static void mutatePreservingCenters(
		LabelComposition comp,
		Supplier<LabelCompositionRenderer.CompositionLayout> layoutSupplier,
		IntFunction<String> kindForIndex,
		Runnable mutate
	) {
		if (comp == null || mutate == null) {
			if (mutate != null) {
				mutate.run();
			}
			return;
		}
		Map<String, Float> preNat = naturalYWorld(layoutSupplier);
		float[] worldX = new float[4];
		float[] worldY = new float[4];
		boolean[] seen = new boolean[4];
		for (int i = 0; i < 4; i++) {
			String kind = kindForIndex.apply(i);
			Object el = comp.elementForKind(kind);
			Float nat = preNat.get(kind);
			if (el != null && nat != null) {
				seen[i] = true;
				worldX[i] = comp.groupOffsetX + SettingsComposerElementModel.offsetX(el);
				worldY[i] = nat + comp.groupOffsetY + SettingsComposerElementModel.offsetY(el);
			}
		}
		mutate.run();
		Map<String, Float> postNat = naturalYWorld(layoutSupplier);
		for (int i = 0; i < 4; i++) {
			if (!seen[i]) {
				continue;
			}
			String kind = kindForIndex.apply(i);
			Object el = comp.elementForKind(kind);
			Float nat = postNat.get(kind);
			if (el != null && nat != null) {
				SettingsComposerElementModel.setOffsets(el, worldX[i] - comp.groupOffsetX, worldY[i] - nat - comp.groupOffsetY);
			}
		}
	}

	static boolean moveSelectedElements(SettingsScreen screen, ModConfig cfg, LabelComposition comp, float dx, float dy) {
		SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
		float[] startX = new float[4];
		float[] startY = new float[4];
		for (String kind : screen.composerSelection) {
			int i = screen.composerKindIndex(kind);
			Object selected = screen.composerElementForKind(comp, kind);
			if (i >= 0 && selected != null) {
				startX[i] = SettingsComposerElementModel.offsetX(selected);
				startY[i] = SettingsComposerElementModel.offsetY(selected);
			}
		}
		float[] clamped = screen.composerClampGroupDelta(cfg, comp, startX, startY, dx, dy);
		float cdx = clamped[0];
		float cdy = clamped[1];
		if (cdx == 0.0F && cdy == 0.0F) {
			return true;
		}
		for (String kind : screen.composerSelection) {
			Object selected = screen.composerElementForKind(comp, kind);
			if (selected != null) {
				SettingsComposerElementModel.setOffsets(
					selected,
					SettingsComposerElementModel.offsetX(selected) + cdx,
					SettingsComposerElementModel.offsetY(selected) + cdy
				);
			}
		}
		SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
		SettingsComposerChangeCoordinator.save(screen, cfg, comp);
		return true;
	}

	static void applySelectionScaleFromSnapshot(
		SettingsScreen screen,
		ModConfig cfg,
		LabelComposition comp,
		Set<String> selectedKinds,
		float[] startScaleX,
		float[] startScaleY,
		float[] startWorldX,
		float[] startWorldY,
		double centerWorldX,
		double centerWorldY,
		float factor
	) {
		if (cfg == null || comp == null || selectedKinds == null || selectedKinds.isEmpty()) {
			return;
		}
		float f = Math.max(0.02F, factor);
		for (int i = 0; i < 4; i++) {
			String kind = screen.composerKindForIndex(i);
			Object el = screen.composerElementForKind(comp, kind);
			if (el == null) {
				continue;
			}
			if (selectedKinds.contains(kind)) {
				if (el instanceof ShapeElement sh) {
					screen.composerSetShapeScale(sh, startScaleX[i] * f, startScaleY[i] * f);
				} else {
					screen.composerSetElementScale(el, startScaleX[i] * f);
				}
			} else {
				if (el instanceof ShapeElement sh) {
					screen.composerSetShapeScale(sh, startScaleX[i], startScaleY[i]);
				} else {
					screen.composerSetElementScale(el, startScaleX[i]);
				}
			}
		}

		Map<String, Float> postNat = SettingsComposerChangeCoordinator.naturalYWorld(screen, cfg, comp);
		for (int i = 0; i < 4; i++) {
			String kind = screen.composerKindForIndex(i);
			Object el = screen.composerElementForKind(comp, kind);
			if (el == null) {
				continue;
			}
			Float natY = postNat.get(kind);
			float targetX = startWorldX[i];
			float targetY = startWorldY[i];
			if (selectedKinds.contains(kind)) {
				targetX = (float)(centerWorldX + (startWorldX[i] - centerWorldX) * f);
				targetY = (float)(centerWorldY + (startWorldY[i] - centerWorldY) * f);
			}
			screen.composerSetOffsets(el, targetX - comp.groupOffsetX, targetY - (natY != null ? natY : 0.0F) - comp.groupOffsetY);
		}

		SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
	}

	static void restoreCentersFromResizeSnapshot(
		SettingsScreen screen,
		ModConfig cfg,
		LabelComposition comp,
		float[] resizeStartWorldX,
		float[] resizeStartWorldY
	) {
		if (cfg == null || comp == null) {
			return;
		}
		Map<String, Float> postNat = SettingsComposerChangeCoordinator.naturalYWorld(screen, cfg, comp);
		for (int i = 0; i < 4; i++) {
			String kind = screen.composerKindForIndex(i);
			Object el = screen.composerElementForKind(comp, kind);
			if (el == null) {
				continue;
			}
			Float natY = postNat.get(kind);
			screen.composerSetOffsets(
				el,
				resizeStartWorldX[i] - comp.groupOffsetX,
				resizeStartWorldY[i] - (natY != null ? natY : 0.0F) - comp.groupOffsetY
			);
		}
	}

	private static void preserveWorldY(LabelComposition comp, Map<String, Float> preY, Map<String, Float> postY) {
		for (Entry<String, Float> e : preY.entrySet()) {
			Float post = postY.get(e.getKey());
			if (post != null) {
				float shift = e.getValue() - post;
				if (shift != 0.0F) {
					Object el = comp.elementForKind(e.getKey());
					if (el != null) {
						SettingsComposerElementModel.setOffsets(
							el,
							SettingsComposerElementModel.offsetX(el),
							SettingsComposerElementModel.offsetY(el) + shift
						);
					}
				}
			}
		}
	}

	private static Bounds boundsFor(Supplier<LabelCompositionRenderer.CompositionLayout> layoutSupplier, Set<String> targets) {
		LabelCompositionRenderer.CompositionLayout layout = layoutSupplier != null ? layoutSupplier.get() : null;
		if (layout == null || layout.elements.isEmpty()) {
			return null;
		}
		float minX = Float.POSITIVE_INFINITY;
		float minY = Float.POSITIVE_INFINITY;
		float maxX = Float.NEGATIVE_INFINITY;
		float maxY = Float.NEGATIVE_INFINITY;
		for (LabelCompositionRenderer.CompositionElementLayout element : layout.elements) {
			if (element == null || element.bgRect == null || (targets != null && !targets.contains(element.kind))) {
				continue;
			}
			minX = Math.min(minX, element.bgRect.x);
			minY = Math.min(minY, element.bgRect.y);
			maxX = Math.max(maxX, element.bgRect.right());
			maxY = Math.max(maxY, element.bgRect.bottom());
		}
		if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(maxX) || !Float.isFinite(maxY)) {
			return null;
		}
		return new Bounds(minX, minY, maxX, maxY);
	}

	private record Bounds(float minX, float minY, float maxX, float maxY) {
	}
}







