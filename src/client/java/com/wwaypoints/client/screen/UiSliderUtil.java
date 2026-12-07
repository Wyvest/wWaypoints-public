package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

final class UiSliderUtil {
	private static final int ACCENT = -11756801;

	private UiSliderUtil() {
	}

	static int clampPercent(int value) {
		return UiConfigValues.percent(value);
	}

	static void renderSlider(
		GuiGraphics guiGraphics,
		int mouseX,
		int mouseY,
		int x,
		int y,
		int w,
		int h,
		double value,
		double defaultValue01,
		Component message,
		boolean active,
		boolean hovered
	) {
		int pad = 8;
		int trackH = 3;
		int trackX0 = x + pad;
		int trackX1 = x + w - pad;
		int trackY = UiSliderLayout.trackY(y, h);
		int trackBg = active ? 0x66383838 : 0x30303030;
		guiGraphics.fill(trackX0, trackY, trackX1, trackY + trackH, trackBg);
		int knobW = 6;
		int knobH = 7;
		int knobHalf = knobW / 2;
		double clampedValue = Mth.clamp(value, 0.0, 1.0);
		int centerMin = trackX0 + knobHalf;
		int centerMax = trackX1 - knobHalf;
		int centerX = (int)Math.round(Mth.lerp(clampedValue, centerMin, Math.max(centerMin, centerMax)));
		if (Double.isFinite(defaultValue01)) {
			int notchX = (int)Math.round(Mth.lerp(Mth.clamp(defaultValue01, 0.0, 1.0), centerMin, Math.max(centerMin, centerMax)));
			guiGraphics.fill(notchX, trackY - 1, notchX + 1, trackY + trackH + 1, active ? 0x80FFFFFF : 0x40808080);
		}

		int knobX = centerX - knobHalf;
		int knobY = trackY - 2;
		int fillX = knobX + knobW / 2;
		if (fillX > trackX0) {
			int fill = active ? ACCENT : 0x40305078;
			guiGraphics.fill(trackX0, trackY, Math.min(fillX, trackX1), trackY + trackH, fill);
		}

		int knob;
		if (!active) {
			knob = 0x605A626B;
		} else if (hovered) {
			knob = 0xFF73BCFF;
		} else {
			knob = ACCENT;
		}

		guiGraphics.fill(knobX, knobY, knobX + knobW, knobY + knobH, knob);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, knobX, knobY, knobW, knobH, active ? 0xCC9FD5FF : 0x40808080);
		if (message != null) {
			int color = active ? -1381654 : -9667957;
			Font font = Minecraft.getInstance().font;
			guiGraphics.drawCenteredString(font, message, x + w / 2, UiSliderLayout.textY(y, h, font.lineHeight), color);
		}
	}

	static void renderInlineEdit(
		GuiGraphics guiGraphics,
		int x,
		int y,
		int w,
		int h,
		String value,
		String suffix,
		int caret,
		boolean selectionAll,
		boolean active,
		double sliderValue,
		double defaultValue01
	) {
		renderSlider(guiGraphics, 0, 0, x, y, w, h, sliderValue, defaultValue01, null, false, false);
		renderInlineEditBox(guiGraphics, x, y, w, h, value, suffix, caret, selectionAll, active);
	}

	static void renderInlineEditBox(GuiGraphics graphics, int x, int y, int w, int h,
		String value, String suffix, int caret, boolean selectionAll, boolean active) {
		if (w <= 0) return;
		Font font = Minecraft.getInstance().font;
		String raw = value != null ? value : "";
		String s = suffix != null ? suffix : "";
		int maxWidth = Math.min(w, Math.max(38, w - 32));
		int bw = Mth.clamp(font.width(raw + s) + 12, Math.min(38, maxWidth), maxWidth);
		int bh = UiSliderLayout.valueBoxHeight(h);
		int bx = x + (w - bw) / 2;
		graphics.fill(bx, y, bx + bw, y + bh, active ? 0xB0101010 : 0x70101010);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, bx, y, bw, bh, active ? 0xCC69B0FF : 0x60708090);
		renderInlineText(graphics, font, bx, y, bw, bh, raw, s, caret, selectionAll, active ? 0xFFFFFFFF : 0xFFB8C4D0);
	}

	static void renderInlineText(GuiGraphics graphics, Font font, int x, int y, int width, int height,
		String raw, String suffix, int caret, boolean selectionAll, int color) {
		int left = x + 3;
		int right = x + width - 3;
		if (left >= right || height <= 2) return;
		int caretIndex = Mth.clamp(caret, 0, raw.length());
		int caretOffset = font.width(raw.substring(0, caretIndex));
		int caretWidth = caretIndex == raw.length() ? Math.max(4, font.width("_")) : 1;
		int trailingWidth = caretIndex == raw.length() ? Math.max(caretWidth, font.width(suffix)) : caretWidth;
		String text = raw + suffix;
		int centeredX = left + Math.max(0, (right - left - font.width(text)) / 2);
		int textX = Math.min(centeredX, right - caretOffset - trailingWidth);
		int textY = Math.max(y, Math.min(y + height - font.lineHeight - 1,
			UiRenderUtil.centeredTextY(y, height, font.lineHeight)));
		int textBottom = Math.min(y + height - 1, textY + font.lineHeight);
		graphics.enableScissor(left, y + 1, right, y + height - 1);
		if (selectionAll && !raw.isEmpty()) {
			graphics.fill(textX - 1, textY - 1, textX + font.width(raw) + 1, textBottom, 0x904C8FD8);
		}
		graphics.drawString(font, text, textX, textY, color, false);
		if (!selectionAll && (System.currentTimeMillis() / 450L) % 2L == 0L) {
			int caretX = textX + caretOffset;
			int caretY = caretIndex < raw.length() ? textY - 1 : textBottom - 1;
			graphics.fill(caretX, caretY, caretX + caretWidth, textBottom, 0xFFFFFFFF);
		}
		graphics.disableScissor();
	}

	static int inlineEditMoveCaret(String value, int caret, int key) {
		int len = value != null ? value.length() : 0;
		if (key == GLFW.GLFW_KEY_HOME) {
			return 0;
		}
		if (key == GLFW.GLFW_KEY_END) {
			return len;
		}
		if (key == GLFW.GLFW_KEY_LEFT) {
			return Math.max(0, caret - 1);
		}
		if (key == GLFW.GLFW_KEY_RIGHT) {
			return Math.min(len, caret + 1);
		}
		return Mth.clamp(caret, 0, len);
	}

	static String inlineNumberKeyText(int key, boolean allowDecimal, boolean allowMinus) {
		String text = com.wwaypoints.client.compat.NumericKeyInput.text(key);
		if (!allowDecimal && ".".equals(text) || !allowMinus && "-".equals(text)) return null;
		return text;
	}

	static boolean sliderInlineHotspot(AbstractWidget widget, double mouseX, double mouseY) {
		return widget != null
			&& mouseX >= widget.getX()
			&& mouseX <= widget.getX() + widget.getWidth()
			&& mouseY >= widget.getY()
			&& mouseY <= widget.getY() + Math.max(10, widget.getHeight() - 10);
	}
}
