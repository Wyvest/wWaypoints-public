package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

final class SettingsAnimationRenderer {
	private SettingsAnimationRenderer() {
	}

	static boolean active(long startedAtMs, long durationMs) {
		return UiAnimations.enabled() && startedAtMs > 0L && System.currentTimeMillis() - startedAtMs < durationMs;
	}

	static float progress(long startedAtMs, long durationMs) {
		if (startedAtMs <= 0L) {
			return 1.0F;
		}
		float t = Mth.clamp((System.currentTimeMillis() - startedAtMs) / (float)durationMs, 0.0F, 1.0F);
		return 1.0F - (float)Math.pow(1.0F - t, 3.0F);
	}

	static boolean pushScreenOpenPose(
		GuiGraphics guiGraphics,
		boolean detachedStylistActive,
		long startedAtMs,
		int frameLeft,
		int frameTop,
		int frameRight,
		int frameBottom
	) {
		if (!UiAnimations.all() || detachedStylistActive) {
			return false;
		}
		UiAnimations.OpenProfile openProfile = UiAnimations.allOpenProfile();
		float openT = UiAnimations.progress(startedAtMs, openProfile.durationMs());
		if (openT >= 1.0F) {
			return false;
		}
		float e = UiAnimations.ease(openT, openProfile.curve());
		float scale = openProfile.startScale() + (1.0F - openProfile.startScale()) * e + openProfile.overshoot() * (float)Math.sin(e * Math.PI);
		float settleY = (1.0F - e) * openProfile.slideUpPx();
		float cx = frameLeft + Math.max(1, frameRight - frameLeft) / 2.0F;
		float cy = frameTop + Math.max(1, frameBottom - frameTop) / 2.0F;
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(cx, cy + settleY);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(-cx, -cy);
		return true;
	}

	record ModePose(boolean pushed, boolean active) {
	}

	static ModePose pushModePose(
		GuiGraphics guiGraphics,
		boolean modeAnimActive,
		long modeAnimStartMs,
		int frameLeft,
		int frameTop,
		int frameRight,
		int frameBottom,
		int animFromLeft,
		int animFromTop,
		int animFromRight,
		int animFromBottom
	) {
		if (modeAnimActive && UiAnimations.enabled()) {
			long elapsed = System.currentTimeMillis() - modeAnimStartMs;
			float animT = Math.max(0.0F, Math.min(1.0F, (float)elapsed / 280.0F));
			float e = animT < 0.5F
				? 4.0F * animT * animT * animT
				: 1.0F - (float)Math.pow(-2.0F * animT + 2.0F, 3.0) / 2.0F;
			int fW = Math.max(1, frameRight - frameLeft);
			int fH = Math.max(1, frameBottom - frameTop);
			int oW = Math.max(1, animFromRight - animFromLeft);
			int oH = Math.max(1, animFromBottom - animFromTop);
			float iLeft = animFromLeft + (frameLeft - animFromLeft) * e;
			float iTop = animFromTop + (frameTop - animFromTop) * e;
			float iW = oW + (fW - oW) * e;
			float iH = oH + (fH - oH) * e;
			float sx = iW / fW;
			float sy = iH / fH;
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(iLeft - frameLeft * sx, iTop - frameTop * sy);
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(sx, sy);
			return new ModePose(true, animT < 1.0F);
		}
		return new ModePose(false, false);
	}

	static void pushStylistOpenPose(
		GuiGraphics guiGraphics,
		float t,
		int panelLeft,
		int panelWidth,
		int contentTop,
		int contentBottom
	) {
		float settle = Mth.clamp(t, 0.0F, 1.0F);
		float overshoot = (float)Math.sin(settle * Math.PI) * 0.018F;
		float scale = 0.935F + 0.065F * settle + overshoot;
		float cx = panelLeft + panelWidth / 2.0F;
		float cy = (contentTop + contentBottom) / 2.0F;
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(cx, cy);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(-cx, -cy);
	}

	static void renderStylistOpenBackdrop(
		GuiGraphics guiGraphics,
		float t,
		int panelLeft,
		int panelRight,
		int contentTop,
		int contentBottom
	) {
		int x0 = panelLeft;
		int y0 = contentTop;
		int x1 = panelRight;
		int y1 = contentBottom;
		int cx = (x0 + x1) / 2;
		int cy = (y0 + y1) / 2;
		float frameT = 1.0F - (float)Math.pow(1.0F - Math.min(1.0F, t * 1.15F), 3.0F);
		int halfW = Math.round((x1 - x0) * (0.30F + 0.22F * frameT));
		int halfH = Math.round((y1 - y0) * (0.26F + 0.26F * frameT));
		int fx0 = Math.max(x0 + 10, cx - halfW);
		int fx1 = Math.min(x1 - 10, cx + halfW);
		int fy0 = Math.max(y0 + 10, cy - halfH);
		int fy1 = Math.min(y1 - 10, cy + halfH);
		int pulse = Math.round((1.0F - t) * 78.0F);
		int border = (Math.max(24, pulse) << 24) | 0x4CAEFF;
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, fx0, fy0, Math.max(1, fx1 - fx0), Math.max(1, fy1 - fy0), border);
		if (pulse > 20) {
			com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, fx0 - 2, fy0 - 2, Math.max(1, fx1 - fx0 + 4), Math.max(1, fy1 - fy0 + 4), (Math.min(52, pulse) << 24) | 0x4CAEFF);
		}
	}

	static void renderStylistOpenForeground(
		GuiGraphics guiGraphics,
		float t,
		int panelLeft,
		int panelRight,
		int contentTop,
		int contentBottom
	) {
		int x0 = panelLeft;
		int y0 = contentTop;
		int x1 = panelRight;
		int y1 = contentBottom;
		int flashAlpha = Math.round((1.0F - t) * 54.0F);
		if (flashAlpha > 0) {
			int inset = Math.round(5.0F + 8.0F * t);
			int w = Math.max(1, x1 - x0 - inset * 2);
			int h = Math.max(1, y1 - y0 - inset * 2);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x0 + inset, y0 + inset, w, h, (flashAlpha << 24) | 0x9DCCFF);
			int innerAlpha = Math.max(0, flashAlpha - 28);
			if (innerAlpha > 0) {
				com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x0 + inset + 4, y0 + inset + 4, Math.max(1, w - 8), Math.max(1, h - 8), (innerAlpha << 24) | 0x4CAEFF);
			}
		}
	}

	static boolean renderJumpHighlight(
		GuiGraphics guiGraphics,
		long untilMs,
		int baseX,
		int baseY,
		int width,
		int height,
		int contentScroll,
		int contentTop,
		int contentBottom
	) {
		if (untilMs <= 0L || baseX < 0 || baseY < 0) {
			return false;
		}
		long remaining = untilMs - System.currentTimeMillis();
		if (remaining <= 0L) {
			return true;
		}
		int y = baseY - contentScroll;
		if (y + height >= contentTop && y <= contentBottom) {
			float t = Mth.clamp((float)remaining / 1000.0F, 0.0F, 1.0F);
			int alpha = Mth.clamp(Math.round(255.0F * t), 0, 255);
			UiRenderUtil.renderThickOutline(guiGraphics, baseX, y, width, height, alpha << 24 | 16777215, 2);
		}
		return false;
	}

}







