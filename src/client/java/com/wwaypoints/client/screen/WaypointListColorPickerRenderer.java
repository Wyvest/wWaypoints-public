package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.function.IntFunction;

final class WaypointListColorPickerRenderer {
	private static final int[] HUE_STOPS = {
		0xFFFF0000,
		0xFFFFFF00,
		0xFF00FF00,
		0xFF00FFFF,
		0xFF0000FF,
		0xFFFF00FF,
		0xFFFF0000
	};

	private WaypointListColorPickerRenderer() {
	}

	static void renderSvSquare(GuiGraphics guiGraphics, int x, int y, int size, float hueDeg, float saturation, float value, float alpha) {
		HsvPickerRenderer.renderSaturationValueSurface(guiGraphics, x, y, size, hueDeg, alpha);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, size, size, scaleAlpha(0xC0FFFFFF, alpha));
		int selX = x + Math.round(Mth.clamp(saturation, 0.0f, 1.0f) * (size - 1));
		int selY = y + Math.round(Mth.clamp(1.0f - value, 0.0f, 1.0f) * (size - 1));
		guiGraphics.fill(selX - 3, selY - 3, selX + 4, selY + 4, scaleAlpha(0xFFFFFFFF, alpha));
		guiGraphics.fill(selX - 2, selY - 2, selX + 3, selY + 3, scaleAlpha(0xFF000000, alpha));
	}

	static void renderHueSlider(GuiGraphics guiGraphics, int x, int y, int width, int size, float hueDeg, float alpha, boolean clampMarker) {
		int segH = Math.max(1, size / 6);
		for (int i = 0; i < 6; i++) {
			int y0 = y + i * segH;
			int y1 = (i == 5) ? (y + size) : Math.min(y + size, y0 + segH);
			guiGraphics.fillGradient(x, y0, x + width, y1, scaleAlpha(HUE_STOPS[i], alpha), scaleAlpha(HUE_STOPS[i + 1], alpha));
		}
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, width, size, scaleAlpha(0xC0FFFFFF, alpha));
		float hueNorm = (hueDeg % 360.0f) / 360.0f;
		if (hueNorm < 0.0f) hueNorm += 1.0f;
		int markerY = y + Math.round(hueNorm * (size - 1));
		if (clampMarker) {
			markerY = Mth.clamp(markerY, y + 2, y + size - 3);
		}
		guiGraphics.fill(x - 2, markerY - 1, x + width + 2, markerY + 2, scaleAlpha(0xFFFFFFFF, alpha));
	}

	static void renderExpandedOverlay(
		GuiGraphics guiGraphics,
		EditBox colorHexField,
		ResourceLocation resetIcon,
		int x,
		int y,
		int square,
		int hueW,
		int resetSize,
		boolean presetEditMode,
		boolean closing,
		float progress,
		float hueDeg,
		float saturation,
		float value,
		boolean canReset,
		boolean resetHovered
	) {
		int pad = 6;
		int popupW = Math.max(square + 8 + Math.max(hueW, presetEditMode ? resetSize : hueW), 148);
		int hexH = 20;
		int popupH = square + hexH + pad * 4;
		boolean posePushed = false;
		if (UiAnimations.all() && !closing && progress < 0.999F) {
			float scaleY = 0.94F + 0.06F * progress;
			float scaleX = 0.992F + 0.008F * progress;
			float originX = x + popupW / 2.0F;
			float originY = y - pad;
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(originX, originY);
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(scaleX, scaleY);
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(-originX, -originY);
			posePushed = true;
		}
		float alpha = closing ? Mth.clamp(progress, 0.0F, 1.0F) : 1.0F;
		guiGraphics.fill(x - pad, y - pad, x + popupW + pad, y - pad + popupH, scaleAlpha(0xF0181818, alpha));
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x - pad, y - pad, popupW + pad * 2, popupH, scaleAlpha(0x90FFFFFF, alpha));

		int hueX = x + square + 8;
		renderSvSquare(guiGraphics, x, y, square, hueDeg, saturation, value, alpha);
		renderHueSlider(guiGraphics, hueX, y, hueW, square, hueDeg, alpha, true);

		int hexY = y + square + pad;
		if (colorHexField != null && !closing) {
			colorHexField.setX(x);
			colorHexField.setY(hexY);
			colorHexField.setWidth(square);
			CompatWidget.setHeight(colorHexField, hexH);
			colorHexField.visible = true;
			colorHexField.active = true;
			com.wwaypoints.client.compat.GuiCompat.render(colorHexField, guiGraphics, -99999, -99999, 0.0f);
		} else if (colorHexField != null) {
			colorHexField.visible = false;
			colorHexField.active = false;
		}
		if (presetEditMode) {
			renderResetButton(guiGraphics, resetIcon, hueX + (hueW - resetSize) / 2, hexY, resetSize, canReset, resetHovered);
		}
		if (posePushed) {
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
		}
	}

	static void renderResetButton(GuiGraphics guiGraphics, ResourceLocation icon, int x, int y, int size, boolean canReset, boolean hovered) {
		int bg = canReset ? (hovered ? 0x70402020 : 0x60382020) : UiTheme.CONTROL_BG_DISABLED;
		int border = canReset ? 0x70FF6B6B : 0x40555555;
		int tint = canReset ? 0xFFFFD8D8 : UiTheme.TEXT_SUBTLE;
		guiGraphics.fill(x, y, x + size, y + size, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, size, size, border);
		int iconSize = Math.min(10, Math.max(8, size - 6));
		WaypointListRenderUtil.blitTintedScaledIcon(guiGraphics, icon, x + (size - iconSize) / 2, y + (size - iconSize) / 2, iconSize, iconSize, 10, tint);
	}

	static void renderSwatches(
		GuiGraphics guiGraphics,
		AbstractWidget colorEyedropperButton,
		int swatchX,
		int swatchY,
		int swatchSize,
		int swatchGap,
		int count,
		int currentColorRgb,
		boolean locked,
		boolean wideEditor,
		boolean largeLayout,
		int availableWidth,
		IntFunction<Integer> swatchRgb
	) {
		for (int i = 0; i < count; i++) {
			int x = swatchX + i * (swatchSize + swatchGap);
			int rgb = swatchRgb.apply(i);
			int fill = locked ? (0xFF000000 | WaypointListRenderUtil.desaturatedGray(rgb)) : (0xFF000000 | rgb);
			guiGraphics.fill(x, swatchY, x + swatchSize, swatchY + swatchSize, fill);
			boolean selected = swatchMatches(currentColorRgb, rgb);
			renderSwatchOutline(guiGraphics, x, swatchY, swatchSize, rgb, selected, locked);
		}
		if (colorEyedropperButton != null) {
			colorEyedropperButton.setX(swatchX + count * (swatchSize + swatchGap) + 2);
			colorEyedropperButton.setY(swatchY);
			colorEyedropperButton.setWidth(swatchSize);
			CompatWidget.setHeight(colorEyedropperButton, swatchSize);
			colorEyedropperButton.setMessage(Component.empty());
			int indicatorX = colorEyedropperButton.getX() + swatchSize + 3;
			int indicatorW = indicatorWidthForAvailable(wideEditor, swatchSize, largeLayout, availableWidth, indicatorX - swatchX);
			int indicatorH = largeLayout ? swatchSize : (wideEditor ? swatchSize : swatchSize + 4);
			int indicatorY = largeLayout ? swatchY : (wideEditor ? swatchY : swatchY - 2);
			int indicatorColor = locked ? WaypointListRenderUtil.desaturatedGray(currentColorRgb & 0xFFFFFF) : (currentColorRgb & 0xFFFFFF);
			guiGraphics.fill(indicatorX, indicatorY, indicatorX + indicatorW, indicatorY + indicatorH, 0xFF000000 | indicatorColor);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, indicatorX, indicatorY, indicatorW, indicatorH, 0x77FFFFFF);
		}
	}

	static boolean swatchMatches(int currentColorRgb, int swatchRgb) {
		return Math.abs((currentColorRgb & 0xFFFFFF) - (swatchRgb & 0xFFFFFF)) < 2;
	}

	static void renderSwatchOutline(
		GuiGraphics guiGraphics,
		int x,
		int y,
		int size,
		int rgb,
		boolean selected,
		boolean locked
	) {
		int border = selected ? (rgb == 0xFFFFFF ? 0xFF000000 : 0xFFFFFFFF) : 0x55FFFFFF;
		if (locked) {
			border = 0x44555555;
		}
		if (selected && rgb == 0xFFFFFF && !locked) {
			UiRenderUtil.renderThickOutline(guiGraphics, x - 1, y - 1, size + 2, size + 2, 0xFFFFFFFF, 2);
			UiRenderUtil.renderThickOutline(guiGraphics, x + 1, y + 1, size - 2, size - 2, 0xFF000000, 1);
			return;
		}
		UiRenderUtil.renderThickOutline(guiGraphics, x, y, size, size, border, selected ? 2 : 1);
	}

	static boolean isCurrentSwatch(int currentColorRgb, int count, IntFunction<Integer> swatchRgb) {
		int rgb = currentColorRgb & 0xFFFFFF;
		for (int i = 0; i < count; i++) {
			if (swatchMatches(rgb, swatchRgb.apply(i))) {
				return true;
			}
		}
		return false;
	}

	static int swatchSize(boolean wideEditor, int detailsScrollWidth, int labelHeaderWidth) {
		return swatchSize(wideEditor, detailsScrollWidth, labelHeaderWidth, true);
	}

	static int swatchSize(boolean wideEditor, int detailsScrollWidth, int labelHeaderWidth, boolean largeLayout) {
		if (!largeLayout) {
			int available = wideEditor
				? Math.max(0, detailsScrollWidth - 64)
				: Math.max(0, labelHeaderWidth - 64);
			if (wideEditor) {
				return Math.max(22, Math.min(30, (available - 8 * 6) / 11));
			}
			return Math.max(18, Math.min(26, (available - 8 * 5) / 9));
		}
		int available = wideEditor
			? Math.max(0, detailsScrollWidth - 28)
			: Math.max(0, labelHeaderWidth - 28);
		return swatchSizeForAvailable(wideEditor, available, true);
	}

	static int swatchSizeForAvailable(boolean wideEditor, int availableWidth, boolean largeLayout) {
		if (!largeLayout) {
			if (wideEditor) {
				return Math.max(22, Math.min(30, (Math.max(0, availableWidth) - 8 * 6) / 11));
			}
			return Math.max(18, Math.min(26, (Math.max(0, availableWidth) - 8 * 5) / 9));
		}
		int max = wideEditor ? 24 : 24;
		int min = wideEditor ? 18 : 10;
		for (int size = max; size >= min; size--) {
			if (swatchStripWidth(WaypointListScreen.QUICK_COLOR_SWATCH_COUNT, size, wideEditor, true) <= availableWidth) {
				return size;
			}
		}
		return min;
	}

	static int swatchStripWidth(int count, int size) {
		return swatchStripWidth(count, size, false);
	}

	static int swatchGap(boolean wideEditor) {
		return swatchGap(wideEditor, true);
	}

	static int swatchGap(boolean wideEditor, boolean largeLayout) {
		return largeLayout ? (wideEditor ? 6 : 2) : 5;
	}

	private static int indicatorWidth(boolean wideEditor, int size) {
		return indicatorWidth(wideEditor, size, true);
	}

	private static int indicatorWidth(boolean wideEditor, int size, boolean largeLayout) {
		if (!largeLayout && !wideEditor) {
			return Math.max(7, size / 3);
		}
		return wideEditor ? Math.max(size + 12, size * 2) : Math.max(8, size / 3);
	}

	static int indicatorWidthForAvailable(boolean wideEditor, int size, boolean largeLayout, int availableWidth, int indicatorOffset) {
		int width = indicatorWidth(wideEditor, size, largeLayout);
		if (largeLayout && !wideEditor && availableWidth > 0) {
			width = Math.max(width, availableWidth - Math.max(0, indicatorOffset));
		}
		return Math.max(1, width);
	}

	private static int swatchStripWidth(int count, int size, boolean wideEditor) {
		return swatchStripWidth(count, size, wideEditor, true);
	}

	static int swatchStripWidth(int count, int size, boolean wideEditor, boolean largeLayout) {
		int gap = swatchGap(wideEditor, largeLayout);
		int buttonW = size;
		int indicatorW = indicatorWidth(wideEditor, size, largeLayout);
		return count * size + count * gap + 2 + buttonW + 3 + indicatorW;
	}

	static OpacityRowLayout renderOpacityRow(
		GuiGraphics guiGraphics,
		Font font,
		int x,
		int y,
		int w,
		String label,
		int pct,
		boolean enabled,
		boolean hasField
	) {
		OpacityRowLayout layout = opacityRowLayout(x, y, w, font.width("%") + 4, hasField);
		int labelX = layout.headerX();
		Component labelText = Component.literal(ellipsize(font, label, Math.max(0, layout.rowRight() - labelX)));
		guiGraphics.drawString(font, labelText, labelX, y, enabled ? UiTheme.TEXT : 0xFF596575, false);
		int sliderX = layout.headerX();
		int sliderY = layout.headerY() + 4;
		int sliderW = layout.headerW();
		if (!enabled) {
			guiGraphics.fill(sliderX - 4, y - 3, Math.min(x + w, layout.rowRight() + 4), y + 36, 0x22101010);
		}
		guiGraphics.fill(sliderX, sliderY, sliderX + sliderW, sliderY + 2, enabled ? 0xFF3EA4E8 : 0xFF2C333C);
		int knobX = sliderX + Math.round(Mth.clamp(pct, 0, 100) / 100.0f * sliderW);
		guiGraphics.fill(knobX - 4, sliderY - 4, knobX + 5, sliderY + 5, enabled ? 0xFFE6E6E6 : 0xFF555D67);
		if (hasField) {
			guiGraphics.drawString(font, Component.literal("%"), layout.percentX(), y + 19, enabled ? UiTheme.TEXT_SUBTLE : 0xFF596575, false);
		}
		return layout;
	}

	static OpacityRowLayout opacityRowLayout(int x, int y, int w, int percentW, boolean hasField) {
		int sidePad = w >= 220 ? Math.max(12, Math.min(22, (w - 180) / 2)) : 8;
		int contentX = x + Math.max(0, sidePad);
		int contentW = Math.max(0, w - sidePad * 2);
		int effectivePercentW = hasField ? Math.max(0, percentW) : 0;
		int valueW = hasField ? Math.min(46, Math.max(34, contentW / 5)) : 0;
		int sliderGap = hasField ? Math.min(16, Math.max(8, contentW / 12)) : 0;
		if (hasField && contentW < valueW + effectivePercentW + sliderGap + 32) {
			sliderGap = Math.min(sliderGap, 6);
			valueW = Math.max(28, Math.min(valueW, contentW - effectivePercentW - sliderGap - 32));
		}
		int sliderW = Math.max(24, contentW - valueW - effectivePercentW - sliderGap);
		if (sliderW + valueW + effectivePercentW + sliderGap > contentW) {
			sliderW = Math.max(1, contentW - valueW - effectivePercentW - sliderGap);
		}
		int valueX = contentX + sliderW + sliderGap;
		int percentX = valueX + valueW + (hasField ? 4 : 0);
		int rowRight = hasField ? percentX + effectivePercentW : contentX + sliderW;
		return new OpacityRowLayout(contentX, y + 16, sliderW, 12, valueX, y + 13, valueW, 20, percentX, effectivePercentW, Math.min(x + Math.max(0, w), rowRight));
	}

	private static String ellipsize(Font font, String label, int maxWidth) {
		String raw = label != null ? label : "";
		if (font.width(raw) <= maxWidth) {
			return raw;
		}
		String ellipsis = "...";
		if (maxWidth <= font.width(ellipsis)) {
			return "";
		}
		return font.plainSubstrByWidth(raw, maxWidth - font.width(ellipsis)) + ellipsis;
	}

	static OpacityRowsLayout renderBlockOpacityRows(
		GuiGraphics guiGraphics,
		Font font,
		AbstractWidget throughWallsRow,
		int fillPercent,
		int outlinePercent,
		boolean enabled,
		EditBox fillField,
		EditBox outlineField
	) {
		int x = throughWallsRow.getX();
		int w = throughWallsRow.getWidth();
		int rowH = throughWallsRow.getHeight();
		boolean tight = w < 260;
		int startY = throughWallsRow.getY() + rowH + (tight ? 22 : 34);
		int rowSpacing = tight ? 44 : 54;
		OpacityRowLayout fill = renderOpacityRow(guiGraphics, font, x, startY, w, "Fill Opacity", fillPercent, enabled, fillField != null);
		OpacityRowLayout outline = renderOpacityRow(guiGraphics, font, x, startY + rowSpacing, w, "Outline Opacity", outlinePercent, enabled, outlineField != null);
		return new OpacityRowsLayout(fill, outline);
	}

	static int expandedY(int hsvSquareY, int colorSwatchSize) {
		return hsvSquareY + colorSwatchSize + 8;
	}

	static int expandedSquareSize(int hsvSquareSize) {
		return Math.max(110, hsvSquareSize + 28);
	}

	static int expandedX(int hsvSquareX, int squareSize, int hsvHueWidth, boolean presetEditMode, AbstractWidget colorEyedropperButton) {
		int popupW = squareSize + 8 + Math.max(10, presetEditMode ? 20 : hsvHueWidth);
		if (colorEyedropperButton != null) {
			return Math.max(hsvSquareX, colorEyedropperButton.getX() + colorEyedropperButton.getWidth() - popupW);
		}
		return hsvSquareX;
	}

	static boolean isMouseOverOverlay(
		double mouseX,
		double mouseY,
		boolean expanded,
		int x,
		int y,
		int squareSize,
		int hsvHueWidth,
		boolean presetEditMode
	) {
		if (!expanded) {
			return false;
		}
		int pad = 6;
		int popupW = Math.max(squareSize + 8 + Math.max(10, presetEditMode ? 20 : hsvHueWidth), 148);
		int popupH = squareSize + 20 + pad * 4;
		return WaypointListRules.isMouseOverRect(mouseX, mouseY, x - pad, y - pad, popupW + pad * 2, popupH);
	}

	static boolean isMouseOverReset(double mouseX, double mouseY, boolean presetEditMode, int x, int y, int squareSize) {
		if (!presetEditMode) {
			return false;
		}
		int hueW = 14;
		int resetSize = 20;
		int resetX = x + squareSize + 8 + (hueW - resetSize) / 2;
		int resetY = y + squareSize + 6;
		return WaypointListRules.isMouseOverRect(mouseX, mouseY, resetX, resetY, resetSize, resetSize);
	}

	static boolean isMouseOverSquare(double mouseX, double mouseY, boolean expanded, int x, int y, int squareSize) {
		return expanded && mouseX >= x && mouseX <= x + squareSize && mouseY >= y && mouseY <= y + squareSize;
	}

	static boolean isMouseOverHue(double mouseX, double mouseY, boolean expanded, int x, int y, int squareSize, int hsvHueWidth) {
		int hueX = x + squareSize + 8;
		return expanded && mouseX >= hueX && mouseX <= hueX + hsvHueWidth && mouseY >= y && mouseY <= y + squareSize;
	}

	static boolean isMouseOverRect(double mouseX, double mouseY, int x, int y, int w, int h) {
		return WaypointListRules.isMouseOverRect(mouseX, mouseY, x, y, w, h);
	}

	record OpacityRowLayout(int headerX, int headerY, int headerW, int headerH, int valueX, int valueY, int valueW, int valueH, int percentX, int percentW, int rowRight) {
	}

	record OpacityRowsLayout(OpacityRowLayout fill, OpacityRowLayout outline) {
	}

	private static int scaleAlpha(int argb, float alphaMul) {
		int a = ColorUtil.clampChannel(Math.round(((argb >>> 24) & 0xFF) * Mth.clamp(alphaMul, 0.0F, 1.0F)));
		return (argb & 0x00FFFFFF) | (a << 24);
	}
}







