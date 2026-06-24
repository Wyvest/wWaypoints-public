package com.wwaypoints.client.screen;

import net.minecraft.util.Mth;

final class ComposerDisclosureState {
	static final long DURATION_MS = 220L;
	float progress;
	float startProgress;
	float targetProgress;
	boolean targetExpanded;
	long startMs;
	boolean active;

	ComposerDisclosureState(float progress) {
		this.progress = Mth.clamp(progress, 0.0F, 1.0F);
		this.startProgress = this.progress;
		this.targetProgress = this.progress;
		this.targetExpanded = this.progress >= 0.5F;
	}

	float current(long now) {
		if (!this.active) {
			return this.progress;
		}
		float t = (float)Math.max(0L, now - this.startMs) / DURATION_MS;
		float eased = SettingsScreen.easeInOutCubic(t);
		return Mth.lerp(eased, this.startProgress, this.targetProgress);
	}
}
