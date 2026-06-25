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
		int body = active ? 0xA0181818 : 0x50181818;
		int border = active ? 0x805A6470 : 0x40485058;
		guiGraphics.fill(x, y, x + w, y + h, body);
		guiGraphics.renderOutline(x, y, w, h, border);

		int pad = 8;
		int trackH = 3;
		int trackX0 = x + pad;
		int trackX1 = x + w - pad;
		int trackY = y + Math.max(1, (h - trackH) / 2);
		int trackBg = active ? 0x66383838 : 0x30303030;
		guiGraphics.fill(trackX0, trackY, trackX1, trackY + trackH, trackBg);
		int knobW = 8;
		int knobH = Math.max(10, h - 4);
		int knobHalf = knobW / 2;
		double clampedValue = Mth.clamp(value, 0.0, 1.0);
		int centerMin = trackX0 + knobHalf;
		int centerMax = trackX1 - knobHalf;
		int centerX = (int)Math.round(Mth.lerp(clampedValue, centerMin, Math.max(centerMin, centerMax)));
		if (Double.isFinite(defaultValue01)) {
			int notchX = (int)Math.round(Mth.lerp(Mth.clamp(defaultValue01, 0.0, 1.0), centerMin, Math.max(centerMin, centerMax)));
			guiGraphics.fill(notchX, trackY - 4, notchX + 1, trackY + trackH + 4, active ? 0x80FFFFFF : 0x40808080);
		}

		int knobX = centerX - knobHalf;
		int knobY = y + Math.max(1, (h - knobH) / 2);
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
		guiGraphics.renderOutline(knobX, knobY, knobW, knobH, active ? 0xCC9FD5FF : 0x40808080);
		if (message != null) {
			int color = active ? -1381654 : -9667957;
			Font font = Minecraft.getInstance().font;
			guiGraphics.drawCenteredString(font, message, x + w / 2, y + Math.max(0, (h - font.lineHeight) / 2), color);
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
		Font font = Minecraft.getInstance().font;
		String raw = value != null ? value : "";
		String s = suffix != null ? suffix : "";
		renderSlider(guiGraphics, 0, 0, x, y, w, h, sliderValue, defaultValue01, null, false, false);
		int bw = Mth.clamp(font.width(raw + s) + 12, 38, Math.max(38, w - 32));
		int bh = Math.max(14, Math.min(16, h - 8));
		int bx = x + Math.max(0, (w - bw) / 2);
		int by = y + 2;
		guiGraphics.fill(bx, by, bx + bw, by + bh, active ? 0xB0101010 : 0x70101010);
		guiGraphics.renderOutline(bx, by, bw, bh, active ? 0xCC69B0FF : 0x60708090);
		int textX = bx + Math.max(3, (bw - font.width(raw + s)) / 2);
		int textY = by + Math.max(0, (bh - font.lineHeight) / 2);
		if (selectionAll && !raw.isEmpty()) {
			int sw = Math.min(bw - 10, font.width(raw));
			guiGraphics.fill(textX - 1, textY - 1, textX + sw + 1, textY + font.lineHeight, 0x904C8FD8);
		}
		guiGraphics.drawString(font, Component.literal(raw + s), textX, textY, active ? 0xFFFFFFFF : 0xFFB8C4D0, false);
		boolean showCaret = (System.currentTimeMillis() / 450L) % 2L == 0L;
		if (showCaret && !selectionAll) {
			int clampedCaret = Mth.clamp(caret, 0, raw.length());
			int caretX = textX + font.width(raw.substring(0, clampedCaret));
			if (clampedCaret < raw.length()) {
				guiGraphics.fill(caretX, textY - 1, caretX + 1, textY + font.lineHeight, 0xFFFFFFFF);
			} else {
				guiGraphics.fill(caretX, textY + font.lineHeight, caretX + Math.max(4, font.width("_")), textY + font.lineHeight + 1, 0xFFFFFFFF);
			}
		}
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
		if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
			return Integer.toString(key - GLFW.GLFW_KEY_0);
		}
		if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) {
			return Integer.toString(key - GLFW.GLFW_KEY_KP_0);
		}
		if (allowDecimal && (key == GLFW.GLFW_KEY_PERIOD || key == GLFW.GLFW_KEY_KP_DECIMAL)) {
			return ".";
		}
		if (allowMinus && (key == GLFW.GLFW_KEY_MINUS || key == GLFW.GLFW_KEY_KP_SUBTRACT)) {
			return "-";
		}
		return null;
	}

	static boolean sliderInlineHotspot(AbstractWidget widget, double mouseX, double mouseY) {
		return widget != null
			&& mouseX >= widget.getX()
			&& mouseX <= widget.getX() + widget.getWidth()
			&& mouseY >= widget.getY()
			&& mouseY <= widget.getY() + Math.max(10, widget.getHeight() - 10);
	}
}
