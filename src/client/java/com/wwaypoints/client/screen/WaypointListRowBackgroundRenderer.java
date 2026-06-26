package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

final class WaypointListRowBackgroundRenderer {
	private WaypointListRowBackgroundRenderer() {
	}

	static int render(
		GuiGraphics guiGraphics,
		int rowLeft,
		int rowRight,
		int drawY,
		int rowHeight,
		int indent,
		int waypointColor,
		float entryAnim,
		boolean showPreciseInvalid,
		boolean showPreciseMoveInto,
		boolean showInvalidRow,
		boolean showDropIntoRow,
		boolean showDropIntoIntentOnly,
		boolean isDropTarget,
		boolean isSelected,
		boolean inMarquee,
		boolean hovered,
		boolean isMulti,
		boolean dropSuccess,
		boolean dropRejected,
		boolean dimConvertHighlight,
		long nowMs,
		long lastDropSuccessAtMs,
		long lastDimConvertHighlightAtMs
	) {
		int bg = 0;
		if (showPreciseInvalid && isDropTarget) {
			bg = 0x1F3B0E0E;
		} else if (showPreciseMoveInto && isDropTarget) {
			bg = 0x1C2A3D33;
		} else if (showInvalidRow && isDropTarget) {
			bg = 0x663B0E0E;
		} else if (showDropIntoRow && isDropTarget) {
			bg = showDropIntoIntentOnly ? 0x1F2C3C31 : 0x263A4C3C;
		} else if (isSelected) {
			bg = 0x50335468;
		} else if (inMarquee) {
			bg = 0x3530627A;
		} else if (hovered) {
			bg = 0x2A2A2A2A;
		} else if (isMulti) {
			bg = 0x3330577A;
		}
		if (bg != 0) {
			guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + rowHeight, scaleAlpha(bg, entryAnim));
		}
		if (dropSuccess) {
			double t = (nowMs - lastDropSuccessAtMs) / 260.0;
			int alpha = (int) Math.round(70 * Math.max(0.0, 1.0 - t));
			int glow = (alpha << 24) | 0x4C9AFF;
			guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + rowHeight, scaleAlpha(glow, entryAnim));
		}
		if (dimConvertHighlight) {
			double t = (nowMs - lastDimConvertHighlightAtMs) / 2000.0;
			int alpha = (int) Math.round(80 * Math.max(0.0, 1.0 - t));
			int glow = (alpha << 24) | 0xB8FF6A;
			guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + rowHeight, scaleAlpha(glow, entryAnim));
		}
		if (dropRejected) {
			int border = scaleAlpha(0xB0333333, entryAnim);
			guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + 1, border);
			guiGraphics.fill(rowLeft + 1, drawY + rowHeight - 1, rowRight - 1, drawY + rowHeight, border);
		}
		if (showPreciseInvalid && isDropTarget) {
			int border = scaleAlpha(0x805A2A2A, entryAnim);
			guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + 1, border);
			guiGraphics.fill(rowLeft + 1, drawY + rowHeight - 1, rowRight - 1, drawY + rowHeight, border);
		} else if (showPreciseMoveInto && isDropTarget) {
			int border = scaleAlpha(0x706FB0A0, entryAnim);
			guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + 1, border);
			guiGraphics.fill(rowLeft + 1, drawY + rowHeight - 1, rowRight - 1, drawY + rowHeight, border);
		} else if (showDropIntoRow && isDropTarget && !showDropIntoIntentOnly) {
			int border = scaleAlpha(0x6A7FB0A0, entryAnim);
			guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + 1, border);
			guiGraphics.fill(rowLeft + 1, drawY + rowHeight - 1, rowRight - 1, drawY + rowHeight, border);
		}

		int indentPixels = indent * 14;
		int stripeColor = 0xFF000000 | (waypointColor & 0xFFFFFF);
		if (isMulti && !isSelected) {
			stripeColor = 0xFF4C9AFF;
		}
		int stripeX0 = rowLeft + 2 + indentPixels;
		guiGraphics.fill(stripeX0, drawY + 4, stripeX0 + 2, drawY + rowHeight - 4, scaleAlpha(stripeColor, entryAnim));
		if (isMulti) {
			int borderColor = scaleAlpha(0xFF4C9AFF, entryAnim);
			guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + 1, borderColor);
			guiGraphics.fill(rowLeft + 1, drawY + rowHeight - 1, rowRight - 1, drawY + rowHeight, borderColor);
			guiGraphics.fill(rowLeft + 1, drawY, rowLeft + 3, drawY + rowHeight, borderColor);
			guiGraphics.fill(rowRight - 3, drawY, rowRight - 1, drawY + rowHeight, borderColor);
		}
		return bg;
	}

	private static int scaleAlpha(int argb, float scale) {
		int a = ColorUtil.clampChannel(Math.round(((argb >>> 24) & 255) * Mth.clamp(scale, 0.0F, 1.0F)));
		return (argb & 0x00FFFFFF) | (a << 24);
	}
}







