package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
		int hueRgb = ColorUtil.hsvToRgb(hueDeg, 1.0f, 1.0f) & 0xFFFFFF;
		guiGraphics.fill(x, y, x + size, y + size, scaleAlpha(0xFF000000 | hueRgb, alpha));
		int strips = Math.min(64, size);
		int stripW = Math.max(1, size / strips);
		for (int i = 0; i < strips; i++) {
			int x0 = x + i * stripW;
			int x1 = (i == strips - 1) ? (x + size) : Math.min(x + size, x0 + stripW);
			float t = strips <= 1 ? 1.0f : (float)i / (float)(strips - 1);
			int a = ColorUtil.clampChannel(Math.round(255.0f * (1.0f - t)));
			guiGraphics.fill(x0, y, x1, y + size, scaleAlpha((a << 24) | 0xFFFFFF, alpha));
		}
		guiGraphics.fillGradient(x, y, x + size, y + size, 0x00000000, scaleAlpha(0xFF000000, alpha));
		guiGraphics.renderOutline(x, y, size, size, scaleAlpha(0xC0FFFFFF, alpha));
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
		guiGraphics.renderOutline(x, y, width, size, scaleAlpha(0xC0FFFFFF, alpha));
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
		Identifier resetIcon,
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
			guiGraphics.pose().pushMatrix();
			guiGraphics.pose().translate(originX, originY);
			guiGraphics.pose().scale(scaleX, scaleY);
			guiGraphics.pose().translate(-originX, -originY);
			posePushed = true;
		}
		float alpha = closing ? Mth.clamp(progress, 0.0F, 1.0F) : 1.0F;
		guiGraphics.fill(x - pad, y - pad, x + popupW + pad, y - pad + popupH, scaleAlpha(0xF0181818, alpha));
		guiGraphics.renderOutline(x - pad, y - pad, popupW + pad * 2, popupH, scaleAlpha(0x90FFFFFF, alpha));

		int hueX = x + square + 8;
		renderSvSquare(guiGraphics, x, y, square, hueDeg, saturation, value, alpha);
		renderHueSlider(guiGraphics, hueX, y, hueW, square, hueDeg, alpha, true);

		int hexY = y + square + pad;
		if (colorHexField != null && !closing) {
			colorHexField.setX(x);
			colorHexField.setY(hexY);
			colorHexField.setWidth(square);
			colorHexField.setHeight(hexH);
			colorHexField.visible = true;
			colorHexField.active = true;
			colorHexField.render(guiGraphics, -99999, -99999, 0.0f);
		} else if (colorHexField != null) {
			colorHexField.visible = false;
			colorHexField.active = false;
		}
		if (presetEditMode) {
			renderResetButton(guiGraphics, resetIcon, hueX + (hueW - resetSize) / 2, hexY, resetSize, canReset, resetHovered);
		}
		if (posePushed) {
			guiGraphics.pose().popMatrix();
		}
	}

	static void renderResetButton(GuiGraphics guiGraphics, Identifier icon, int x, int y, int size, boolean canReset, boolean hovered) {
		int bg = canReset ? (hovered ? 0x70402020 : 0x60382020) : UiTheme.CONTROL_BG_DISABLED;
		int border = canReset ? 0x70FF6B6B : 0x40555555;
		int tint = canReset ? 0xFFFFD8D8 : UiTheme.TEXT_SUBTLE;
		guiGraphics.fill(x, y, x + size, y + size, bg);
		guiGraphics.renderOutline(x, y, size, size, border);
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
		IntFunction<Integer> swatchRgb
	) {
		for (int i = 0; i < count; i++) {
			int x = swatchX + i * (swatchSize + swatchGap);
			int rgb = swatchRgb.apply(i);
			int fill = locked ? (0xFF000000 | WaypointListRenderUtil.desaturatedGray(rgb)) : (0xFF000000 | rgb);
			guiGraphics.fill(x, swatchY, x + swatchSize, swatchY + swatchSize, fill);
			boolean selected = Math.abs((currentColorRgb & 0xFFFFFF) - rgb) < 2;
			int border = selected ? (rgb == 0xFFFFFF ? 0xFF000000 : 0xFFFFFFFF) : 0x55FFFFFF;
			if (locked) {
				border = 0x44555555;
			}
			if (selected && rgb == 0xFFFFFF && !locked) {
				UiRenderUtil.renderThickOutline(guiGraphics, x - 1, swatchY - 1, swatchSize + 2, swatchSize + 2, 0xFFFFFFFF, 2);
				UiRenderUtil.renderThickOutline(guiGraphics, x + 1, swatchY + 1, swatchSize - 2, swatchSize - 2, 0xFF000000, 1);
			} else {
				int t = selected ? 2 : 1;
				UiRenderUtil.renderThickOutline(guiGraphics, x, swatchY, swatchSize, swatchSize, border, t);
			}
		}
		if (colorEyedropperButton != null) {
			colorEyedropperButton.setX(swatchX + count * (swatchSize + swatchGap) + 2);
			colorEyedropperButton.setY(swatchY);
			colorEyedropperButton.setWidth(swatchSize);
			colorEyedropperButton.setHeight(swatchSize);
			colorEyedropperButton.setMessage(Component.empty());
			int indicatorX = colorEyedropperButton.getX() + swatchSize + 3;
			int indicatorW = wideEditor ? Math.max(swatchSize + 12, swatchSize * 2) : Math.max(7, swatchSize / 3);
			int indicatorH = wideEditor ? swatchSize : swatchSize + 4;
			int indicatorY = wideEditor ? swatchY : swatchY - 2;
			int indicatorColor = locked ? WaypointListRenderUtil.desaturatedGray(currentColorRgb & 0xFFFFFF) : (currentColorRgb & 0xFFFFFF);
			guiGraphics.fill(indicatorX, indicatorY, indicatorX + indicatorW, indicatorY + indicatorH, 0xFF000000 | indicatorColor);
			guiGraphics.renderOutline(indicatorX, indicatorY, indicatorW, indicatorH, 0x77FFFFFF);
		}
	}

	static boolean isCurrentSwatch(int currentColorRgb, int count, IntFunction<Integer> swatchRgb) {
		int rgb = currentColorRgb & 0xFFFFFF;
		for (int i = 0; i < count; i++) {
			if (Math.abs(swatchRgb.apply(i) - rgb) < 2) {
				return true;
			}
		}
		return false;
	}

	static int swatchSize(boolean wideEditor, int detailsScrollWidth, int labelHeaderWidth) {
		int available = wideEditor
			? Math.max(0, detailsScrollWidth - 64)
			: Math.max(0, labelHeaderWidth - 64);
		if (wideEditor) {
			return Math.max(22, Math.min(30, (available - 8 * 6) / 11));
		}
		return Math.max(18, Math.min(26, (available - 8 * 5) / 9));
	}

	static int swatchStripWidth(int count, int size) {
		int gap = 5;
		int buttonW = size;
		int indicatorW = Math.max(7, size / 3);
		return count * size + (count - 1) * gap + 2 + buttonW + 3 + indicatorW;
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
		int valueW = 46;
		int percentW = font.width("%") + 4;
		int contentW = Math.min(Math.max(180, w - 70), 430);
		int contentX = x + Math.max(22, (w - contentW) / 2);
		int labelX = contentX;
		guiGraphics.drawString(font, Component.literal(label), labelX, y, enabled ? UiTheme.TEXT : 0xFF596575, false);
		int sliderX = labelX;
		int sliderY = y + 20;
		int sliderW = Math.max(90, contentW - valueW - percentW - 18);
		if (!enabled) {
			guiGraphics.fill(sliderX - 4, y - 3, sliderX + sliderW + valueW + percentW + 24, y + 36, 0x22101010);
		}
		guiGraphics.fill(sliderX, sliderY, sliderX + sliderW, sliderY + 2, enabled ? 0xFF3EA4E8 : 0xFF2C333C);
		int knobX = sliderX + Math.round(Mth.clamp(pct, 0, 100) / 100.0f * sliderW);
		guiGraphics.fill(knobX - 4, sliderY - 4, knobX + 5, sliderY + 5, enabled ? 0xFFE6E6E6 : 0xFF555D67);
		int valueX = sliderX + sliderW + 16;
		if (hasField) {
			guiGraphics.drawString(font, Component.literal("%"), valueX + valueW + 4, y + 19, enabled ? UiTheme.TEXT_SUBTLE : 0xFF596575, false);
		}
		return new OpacityRowLayout(sliderX, sliderY - 4, sliderW, 12, valueX, y + 13, valueW, 20);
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
		int startY = throughWallsRow.getY() + rowH + 34;
		OpacityRowLayout fill = renderOpacityRow(guiGraphics, font, x, startY, w, "Fill Opacity", fillPercent, enabled, fillField != null);
		OpacityRowLayout outline = renderOpacityRow(guiGraphics, font, x, startY + 54, w, "Outline Opacity", outlinePercent, enabled, outlineField != null);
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

	record OpacityRowLayout(int headerX, int headerY, int headerW, int headerH, int valueX, int valueY, int valueW, int valueH) {
	}

	record OpacityRowsLayout(OpacityRowLayout fill, OpacityRowLayout outline) {
	}

	private static int scaleAlpha(int argb, float alphaMul) {
		int a = ColorUtil.clampChannel(Math.round(((argb >>> 24) & 0xFF) * Mth.clamp(alphaMul, 0.0F, 1.0F)));
		return (argb & 0x00FFFFFF) | (a << 24);
	}
}







