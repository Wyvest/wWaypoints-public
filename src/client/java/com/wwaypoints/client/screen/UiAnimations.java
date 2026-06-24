package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.util.Mth;

final class UiAnimations {
	static final OpenProfile DEFAULT_ALL_OPEN_PROFILE = new OpenProfile("Balanced", 220L, 0.940F, 8.0F, 0.010F, Curve.OUT_QUART);

	private UiAnimations() {
	}

	static ModConfig.UiAnimationMode mode() {
		ModConfig cfg = wWaypointsClient.getConfig();
		return cfg != null && cfg.uiAnimationMode != null ? cfg.uiAnimationMode : ModConfig.UiAnimationMode.ALL;
	}

	static boolean all() {
		return mode() == ModConfig.UiAnimationMode.ALL;
	}

	static boolean enabled() {
		return mode() != ModConfig.UiAnimationMode.NONE;
	}

	static float progress(long startedAtMs, long durationMs) {
		if (!enabled() || startedAtMs <= 0L || durationMs <= 0L) {
			return 1.0F;
		}
		return Mth.clamp((System.currentTimeMillis() - startedAtMs) / (float)durationMs, 0.0F, 1.0F);
	}

	static float easeOutCubic(float t) {
		t = Mth.clamp(t, 0.0F, 1.0F);
		float inv = 1.0F - t;
		return 1.0F - inv * inv * inv;
	}

	static float easeInCubic(float t) {
		t = Mth.clamp(t, 0.0F, 1.0F);
		return t * t * t;
	}

	static OpenProfile allOpenProfile() {
		return DEFAULT_ALL_OPEN_PROFILE;
	}

	static float ease(float t, Curve curve) {
		t = Mth.clamp(t, 0.0F, 1.0F);
		return switch (curve != null ? curve : Curve.OUT_CUBIC) {
			case OUT_QUART -> 1.0F - (float)Math.pow(1.0F - t, 4.0F);
			case SMOOTH -> t * t * (3.0F - 2.0F * t);
			case OUT_CUBIC -> easeOutCubic(t);
		};
	}

	static float easeInOutCubic(float t) {
		t = Mth.clamp(t, 0.0F, 1.0F);
		return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 3.0) / 2.0F;
	}

	enum Curve {
		OUT_CUBIC,
		OUT_QUART,
		SMOOTH
	}

	record OpenProfile(String name, long durationMs, float startScale, float slideUpPx, float overshoot, Curve curve) {
	}
}
