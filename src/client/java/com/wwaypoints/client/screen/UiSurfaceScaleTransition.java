package com.wwaypoints.client.screen;

import net.minecraft.util.Mth;

final class UiSurfaceScaleTransition {
	private static final float EPSILON = 0.0001F;

	private FrameSnapshot from = FrameSnapshot.empty();
	private FrameSnapshot to = FrameSnapshot.empty();
	private long startMs;
	private long durationMs;
	private int actualGuiWidth = -1;
	private int actualGuiHeight = -1;
	private boolean active;

	boolean active() {
		if (!active || !UiAnimations.enabled()) {
			reset();
			return false;
		}
		if (elapsedProgress() >= 1.0F) {
			reset();
			return false;
		}
		return true;
	}

	void start(FrameSnapshot from, FrameSnapshot to, long durationMs, int actualGuiWidth, int actualGuiHeight) {
		if (!UiAnimations.enabled()
			|| from == null
			|| to == null
			|| !from.valid()
			|| !to.valid()
			|| from.sameAs(to)) {
			reset();
			return;
		}
		this.from = from;
		this.to = to;
		this.durationMs = Math.max(1L, durationMs);
		this.actualGuiWidth = actualGuiWidth;
		this.actualGuiHeight = actualGuiHeight;
		this.startMs = System.currentTimeMillis();
		this.active = true;
	}

	void reset() {
		active = false;
		startMs = 0L;
		durationMs = 0L;
		actualGuiWidth = -1;
		actualGuiHeight = -1;
		from = FrameSnapshot.empty();
		to = FrameSnapshot.empty();
	}

	boolean matchesWindow(int actualGuiWidth, int actualGuiHeight) {
		return active && this.actualGuiWidth == actualGuiWidth && this.actualGuiHeight == actualGuiHeight;
	}

	Transform transform() {
		return active() ? transformAtProgress(easedProgress()) : Transform.identity();
	}

	FrameSnapshot currentVisualFrame() {
		return active() ? to.transformed(transformAtProgress(easedProgress())) : FrameSnapshot.empty();
	}

	Transform transformAtProgress(float progress) {
		return transformBetween(from, to, progress);
	}

	static Transform transformBetween(FrameSnapshot from, FrameSnapshot to, float progress) {
		if (!from.valid() || !to.valid()) {
			return Transform.identity();
		}
		float t = Mth.clamp(progress, 0.0F, 1.0F);
		float startScaleX = from.width() / to.width();
		float startScaleY = from.height() / to.height();
		float scaleX = Mth.lerp(t, startScaleX, 1.0F);
		float scaleY = Mth.lerp(t, startScaleY, 1.0F);
		float centerX = Mth.lerp(t, from.centerX(), to.centerX());
		float centerY = Mth.lerp(t, from.centerY(), to.centerY());
		return Transform.fromCenter(scaleX, scaleY, centerX, centerY, to.centerX(), to.centerY());
	}

	private float easedProgress() {
		return smootherStep(elapsedProgress());
	}

	private float elapsedProgress() {
		if (!active || durationMs <= 0L) {
			return 1.0F;
		}
		return Mth.clamp((float)(System.currentTimeMillis() - startMs) / (float)durationMs, 0.0F, 1.0F);
	}

	static float smootherStep(float t) {
		float x = Mth.clamp(t, 0.0F, 1.0F);
		return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
	}

	static boolean sameWindowDimensions(boolean previousInitialized, int previousActualW, int previousActualH, int actualW, int actualH) {
		return previousInitialized && previousActualW == actualW && previousActualH == actualH;
	}

	record FrameSnapshot(float left, float top, float right, float bottom) {
		static FrameSnapshot empty() {
			return new FrameSnapshot(0.0F, 0.0F, 0.0F, 0.0F);
		}

		static FrameSnapshot fromLogicalBounds(int left, int top, int right, int bottom, float screenScale) {
			float scale = Math.max(0.01F, screenScale);
			return new FrameSnapshot(left * scale, top * scale, right * scale, bottom * scale);
		}

		static FrameSnapshot fromLogicalRect(int x, int y, int w, int h, float screenScale) {
			return fromLogicalBounds(x, y, x + Math.max(1, w), y + Math.max(1, h), screenScale);
		}

		boolean valid() {
			return right > left + EPSILON && bottom > top + EPSILON;
		}

		float width() {
			return Math.max(EPSILON, right - left);
		}

		float height() {
			return Math.max(EPSILON, bottom - top);
		}

		float centerX() {
			return (left + right) * 0.5F;
		}

		float centerY() {
			return (top + bottom) * 0.5F;
		}

		float uniformFitScaleTo(FrameSnapshot target) {
			if (target == null || !target.valid()) {
				return 1.0F;
			}
			float scaleX = width() / target.width();
			float scaleY = height() / target.height();
			return Mth.clamp(Math.min(scaleX, scaleY), 0.05F, 4.0F);
		}

		boolean sameAs(FrameSnapshot other) {
			return other != null
				&& Math.abs(left - other.left) < 0.5F
				&& Math.abs(top - other.top) < 0.5F
				&& Math.abs(right - other.right) < 0.5F
				&& Math.abs(bottom - other.bottom) < 0.5F;
		}

		FrameSnapshot transformed(Transform transform) {
			Transform t = transform != null ? transform : Transform.identity();
			return new FrameSnapshot(
				left * t.scaleX() + t.translateX(),
				top * t.scaleY() + t.translateY(),
				right * t.scaleX() + t.translateX(),
				bottom * t.scaleY() + t.translateY()
			);
		}
	}

	record Transform(float translateX, float translateY, float scaleX, float scaleY) {
		static Transform identity() {
			return new Transform(0.0F, 0.0F, 1.0F, 1.0F);
		}

		static Transform fromCenter(float scaleX, float scaleY, float visualCenterX, float visualCenterY, float targetCenterX, float targetCenterY) {
			float sx = Math.max(0.01F, scaleX);
			float sy = Math.max(0.01F, scaleY);
			return new Transform(visualCenterX - targetCenterX * sx, visualCenterY - targetCenterY * sy, sx, sy);
		}

		boolean identityLike() {
			return Math.abs(translateX) < EPSILON
				&& Math.abs(translateY) < EPSILON
				&& Math.abs(scaleX - 1.0F) < EPSILON
				&& Math.abs(scaleY - 1.0F) < EPSILON;
		}

		float logicalTranslateX(float screenScale) {
			return translateX / Math.max(0.01F, screenScale);
		}

		float logicalTranslateY(float screenScale) {
			return translateY / Math.max(0.01F, screenScale);
		}
	}
}
