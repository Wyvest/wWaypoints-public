package com.wwaypoints.client.screen;

import java.util.Set;
import java.util.function.IntFunction;

final class SettingsComposerSnapModel {
	private SettingsComposerSnapModel() {
	}

	static SnapResult compute(
		float[] startBox,
		float dxIn,
		float dyIn,
		float threshold,
		StartState start,
		LockState lock,
		SnapPickerX pickX,
		SnapPickerY pickY
	) {
		float guideX = Float.NaN;
		float guideY = Float.NaN;
		if (startBox == null || startBox[2] <= 0.0F || startBox[3] <= 0.0F) {
			return new SnapResult(dxIn, dyIn, guideX, guideY, lock);
		}

		float rawL = start.left + dxIn;
		float rawCX = start.centerX + dxIn;
		float rawR = start.right + dxIn;
		float rawT = start.top + dyIn;
		float rawCY = start.centerY + dyIn;
		float rawB = start.bottom + dyIn;
		float dxOut = dxIn;
		float dyOut = dyIn;
		int anchorX = lock.anchorX;
		int anchorY = lock.anchorY;
		int tierX = lock.tierX;
		int tierY = lock.tierY;
		float targetX = lock.targetX;
		float targetY = lock.targetY;

		float sxDelta = Float.NaN;
		if (anchorX != 0 && Float.isFinite(targetX)) {
			float startA = anchorXStart(anchorX, start.left, start.centerX, start.right);
			float rawA = anchorXRaw(anchorX, rawL, rawCX, rawR);
			float exit = tierX == 0 ? threshold * 4.0F : threshold * 2.0F;
			if (Math.abs(targetX - rawA) <= exit) {
				sxDelta = targetX - startA;
				guideX = targetX;
			} else {
				anchorX = 0;
				targetX = Float.NaN;
			}
		}

		if (!Float.isFinite(sxDelta)) {
			float[] sx = pickX.pick(rawL, rawCX, rawR, threshold);
			if (Float.isFinite(sx[0])) {
				anchorX = (int)sx[2];
				tierX = (int)sx[3];
				float startA = anchorXStart(anchorX, start.left, start.centerX, start.right);
				sxDelta = sx[1] - startA;
				guideX = sx[1];
				targetX = sx[1];
			}
		}

		if (Float.isFinite(sxDelta)) {
			dxOut = sxDelta;
		}

		float syDelta = Float.NaN;
		if (anchorY != 0 && Float.isFinite(targetY)) {
			float startA = anchorYStart(anchorY, start.top, start.centerY, start.bottom);
			float rawA = anchorYRaw(anchorY, rawT, rawCY, rawB);
			float exit = tierY == 0 ? threshold * 4.0F : threshold * 2.0F;
			if (Math.abs(targetY - rawA) <= exit) {
				syDelta = targetY - startA;
				guideY = targetY;
			} else {
				anchorY = 0;
				targetY = Float.NaN;
			}
		}

		if (!Float.isFinite(syDelta)) {
			float[] sy = pickY.pick(rawT, rawCY, rawB, threshold);
			if (Float.isFinite(sy[0])) {
				anchorY = (int)sy[2];
				tierY = (int)sy[3];
				float startA = anchorYStart(anchorY, start.top, start.centerY, start.bottom);
				syDelta = sy[1] - startA;
				guideY = sy[1];
				targetY = sy[1];
			}
		}

		if (Float.isFinite(syDelta)) {
			dyOut = syDelta;
		}

		return new SnapResult(
			dxOut,
			dyOut,
			guideX,
			guideY,
			new LockState(anchorX, anchorY, tierX, tierY, targetX, targetY)
		);
	}

	static float anchorXStart(int anchor, float startL, float startCX, float startR) {
		return switch (anchor) {
			case 1 -> startL;
			case 2 -> startCX;
			case 3 -> startR;
			default -> startCX;
		};
	}

	static float anchorXRaw(int anchor, float l, float cx, float r) {
		return switch (anchor) {
			case 1 -> l;
			case 2 -> cx;
			case 3 -> r;
			default -> cx;
		};
	}

	static float anchorYStart(int anchor, float startT, float startCY, float startB) {
		return switch (anchor) {
			case 1 -> startT;
			case 2 -> startCY;
			case 3 -> startB;
			default -> startCY;
		};
	}

	static float anchorYRaw(int anchor, float t, float cy, float b) {
		return switch (anchor) {
			case 1 -> t;
			case 2 -> cy;
			case 3 -> b;
			default -> cy;
		};
	}

	static float[] pickSnapX(
		float l,
		float cx,
		float r,
		float threshold,
		float canvasCenterX,
		int[] inner,
		int gutter,
		Set<String> selection,
		IntFunction<String> kindForIndex,
		float[] screenX,
		float[] screenW,
		float[] screenH
	) {
		float t = canvasCenterX;
		float d = t - cx;
		if (Math.abs(d) <= threshold) {
			return new float[]{d, t, 2.0F, 0.0F};
		}

		t = Float.NaN;
		d = Float.NaN;
		for (int other = 0; other < screenW.length; other++) {
			String ok = kindForIndex.apply(other);
			if (!ok.isEmpty() && !selection.contains(ok) && screenW[other] > 0.0F && screenH[other] > 0.0F) {
				float tx = screenX[other] + screenW[other] / 2.0F;
				float dx = tx - cx;
				if (Math.abs(dx) <= threshold && (!Float.isFinite(t) || Math.abs(dx) < Math.abs(t))) {
					t = dx;
					d = tx;
				}
			}
		}
		if (Float.isFinite(t)) {
			return new float[]{t, d, 2.0F, 1.0F};
		}

		float leftTarget = inner[0] + gutter;
		float rightTarget = inner[2] - gutter;
		float bestD = Float.NaN;
		float bestT = Float.NaN;
		int bestA = 1;
		float dx = leftTarget - l;
		if (Math.abs(dx) <= threshold) {
			bestD = dx;
			bestT = leftTarget;
			bestA = 1;
		}

		dx = rightTarget - r;
		if (Math.abs(dx) <= threshold && (!Float.isFinite(bestD) || Math.abs(dx) < Math.abs(bestD))) {
			bestD = dx;
			bestT = rightTarget;
			bestA = 3;
		}
		if (Float.isFinite(bestD)) {
			return new float[]{bestD, bestT, bestA, 1.0F};
		}

		t = Float.NaN;
		d = Float.NaN;
		int bestAx = 1;
		for (int otherx = 0; otherx < screenW.length; otherx++) {
			String ok = kindForIndex.apply(otherx);
			if (!ok.isEmpty() && !selection.contains(ok) && screenW[otherx] > 0.0F && screenH[otherx] > 0.0F) {
				bestT = screenX[otherx];
				float pR = bestT + screenW[otherx];
				float[][] pairs = new float[][]{{bestT, l, 1.0F}, {bestT, r, 3.0F}, {pR, l, 1.0F}, {pR, r, 3.0F}};

				for (float[] pair : pairs) {
					float tx = pair[0];
					float p = pair[1];
					int anchorId = (int)pair[2];
					float dxx = tx - p;
					if (Math.abs(dxx) <= threshold && (!Float.isFinite(t) || Math.abs(dxx) < Math.abs(t))) {
						t = dxx;
						d = tx;
						bestAx = anchorId;
					}
				}
			}
		}
		return Float.isFinite(t) ? new float[]{t, d, bestAx, 1.0F} : new float[]{Float.NaN, Float.NaN, 0.0F, 1.0F};
	}

	static float[] pickSnapY(
		float top,
		float cy,
		float bottom,
		float threshold,
		float canvasCenterY,
		int[] inner,
		int gutter,
		Set<String> selection,
		IntFunction<String> kindForIndex,
		float[] screenY,
		float[] screenW,
		float[] screenH
	) {
		float t = canvasCenterY;
		float d = t - cy;
		if (Math.abs(d) <= threshold) {
			return new float[]{d, t, 2.0F, 0.0F};
		}

		t = Float.NaN;
		d = Float.NaN;
		for (int other = 0; other < screenW.length; other++) {
			String ok = kindForIndex.apply(other);
			if (!ok.isEmpty() && !selection.contains(ok) && screenW[other] > 0.0F && screenH[other] > 0.0F) {
				float tx = screenY[other] + screenH[other] / 2.0F;
				float dx = tx - cy;
				if (Math.abs(dx) <= threshold && (!Float.isFinite(t) || Math.abs(dx) < Math.abs(t))) {
					t = dx;
					d = tx;
				}
			}
		}
		if (Float.isFinite(t)) {
			return new float[]{t, d, 2.0F, 1.0F};
		}

		float topTarget = inner[1] + gutter;
		float bottomTarget = inner[3] - gutter;
		float bestD = Float.NaN;
		float bestT = Float.NaN;
		int bestA = 1;
		float dx = topTarget - top;
		if (Math.abs(dx) <= threshold) {
			bestD = dx;
			bestT = topTarget;
			bestA = 1;
		}

		dx = bottomTarget - bottom;
		if (Math.abs(dx) <= threshold && (!Float.isFinite(bestD) || Math.abs(dx) < Math.abs(bestD))) {
			bestD = dx;
			bestT = bottomTarget;
			bestA = 3;
		}
		if (Float.isFinite(bestD)) {
			return new float[]{bestD, bestT, bestA, 1.0F};
		}

		t = Float.NaN;
		d = Float.NaN;
		int bestAx = 1;
		for (int otherx = 0; otherx < screenW.length; otherx++) {
			String ok = kindForIndex.apply(otherx);
			if (!ok.isEmpty() && !selection.contains(ok) && screenW[otherx] > 0.0F && screenH[otherx] > 0.0F) {
				bestT = screenY[otherx];
				float pB = bestT + screenH[otherx];
				float[][] pairs = new float[][]{{bestT, top, 1.0F}, {bestT, bottom, 3.0F}, {pB, top, 1.0F}, {pB, bottom, 3.0F}};

				for (float[] pair : pairs) {
					float tx = pair[0];
					float p = pair[1];
					int anchorId = (int)pair[2];
					float dxx = tx - p;
					if (Math.abs(dxx) <= threshold && (!Float.isFinite(t) || Math.abs(dxx) < Math.abs(t))) {
						t = dxx;
						d = tx;
						bestAx = anchorId;
					}
				}
			}
		}
		return Float.isFinite(t) ? new float[]{t, d, bestAx, 1.0F} : new float[]{Float.NaN, Float.NaN, 0.0F, 1.0F};
	}

	record StartState(float left, float centerX, float right, float top, float centerY, float bottom) {
	}

	record LockState(int anchorX, int anchorY, int tierX, int tierY, float targetX, float targetY) {
	}

	record SnapResult(float dx, float dy, float guideX, float guideY, LockState lock) {
	}

	interface SnapPickerX {
		float[] pick(float left, float centerX, float right, float threshold);
	}

	interface SnapPickerY {
		float[] pick(float top, float centerY, float bottom, float threshold);
	}
}







