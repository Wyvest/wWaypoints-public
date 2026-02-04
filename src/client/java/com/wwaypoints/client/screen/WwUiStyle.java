package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Small shared drawing helpers for wWaypoints UI so screens can keep a consistent look.
 */
public final class WwUiStyle {
	private WwUiStyle() {
	}

	// Panels
	public static final int PANEL_BG = 0x16000000;
	public static final int PANEL_OUTLINE = 0x30FFFFFF;

	// Section headers
	// Slightly lighter than rows to help visually separate sections (e.g. "Block", "Label").
	public static final int SECTION_BG = 0x18FFFFFF;
	public static final int SECTION_DIVIDER = 0x28000000;

	// Rows
	public static final int ROW_BG = 0x24000000;
	public static final int ROW_BG_HOVER = 0x2E2A2A2A;
	public static final int ROW_BG_PRESSED = 0x34303030;
	public static final int ROW_DIVIDER = 0x1FFFFFFF;

	// Embedded segments (toggle/dropdown right-side)
	public static final int SEGMENT_DIVIDER = 0x28FFFFFF;

	public static void drawPanelContainer(GuiGraphics guiGraphics, int x, int y, int w, int h) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		guiGraphics.fill(x, y, x + w, y + h, PANEL_BG);
		guiGraphics.renderOutline(x, y, w, h, PANEL_OUTLINE);
	}

	public static void drawSectionHeader(GuiGraphics guiGraphics, int x, int y, int w, int h, String title) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		guiGraphics.fill(x, y, x + w, y + h, SECTION_BG);
		guiGraphics.fill(x, y + h - 1, x + w, y + h, SECTION_DIVIDER);
		if (title != null && !title.isBlank()) {
			var font = Minecraft.getInstance().font;
			int ty = y + Math.max(0, (h - font.lineHeight) / 2);
			guiGraphics.drawString(font, Component.literal(title), x + 10, ty, GlassyTheme.TEXT, false);
		}
	}

	public static void drawRowBackground(GuiGraphics guiGraphics, int x, int y, int w, int h, boolean hovered, boolean pressed, boolean active) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int bg;
		if (!active) {
			bg = GlassyTheme.CONTROL_BG_DISABLED;
		} else if (pressed && hovered) {
			bg = ROW_BG_PRESSED;
		} else if (hovered) {
			bg = ROW_BG_HOVER;
		} else {
			bg = ROW_BG;
		}
		guiGraphics.fill(x, y, x + w, y + h, bg);
	}

	public static void drawRowDivider(GuiGraphics guiGraphics, int x, int y, int w) {
		if (guiGraphics == null || w <= 0) {
			return;
		}
		guiGraphics.fill(x, y, x + w, y + 1, ROW_DIVIDER);
	}

	public static void drawToggleSegment(GuiGraphics guiGraphics, int x, int y, int w, int h, boolean on, boolean hovered, boolean active) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int bg;
		int text;
		if (!active) {
			bg = 0x40101010;
			text = GlassyTheme.TEXT_SUBTLE;
		} else if (on) {
			// More opaque fill to avoid underlying UI seams showing through.
			bg = hovered ? 0xC0337F33 : 0xB0327A32;
			text = 0xFFBFFFBF;
		} else {
			bg = hovered ? 0xC05A2A2A : 0xB0522626;
			text = 0xFFFFBFBF;
		}
		guiGraphics.fill(x, y, x + w, y + h, bg);
		guiGraphics.renderOutline(x, y, w, h, 0x22FFFFFF);

		String stateText = on ? "ON" : "OFF";
		var font = Minecraft.getInstance().font;
		int stateY = y + Math.max(0, (h - 8) / 2);
		guiGraphics.drawCenteredString(font, Component.literal(stateText), x + w / 2, stateY, text);
	}

	/**
	 * Animated variant of {@link #drawToggleSegment} used by the editor ON/OFF buttons.
	 * Keeps the control as a button (not a slider), but provides a premium-feeling state transition.
	 */
	public static void drawToggleSegmentAnimated(
		GuiGraphics guiGraphics,
		int x,
		int y,
		int w,
		int h,
		float onVisual,
		float pulse,
		boolean hovered,
		boolean active
	) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		onVisual = net.minecraft.util.Mth.clamp(onVisual, 0.0f, 1.0f);
		pulse = net.minecraft.util.Mth.clamp(pulse, 0.0f, 1.0f);

		int offBg = hovered ? 0xC05A2A2A : 0xB0522626;
		int onBg = hovered ? 0xC0337F33 : 0xB0327A32;
		int offText = 0xFFFFBFBF;
		int onText = 0xFFBFFFBF;

		int bg;
		int text;
		if (!active) {
			bg = 0x40101010;
			text = GlassyTheme.TEXT_SUBTLE;
		} else {
			bg = lerpArgb(offBg, onBg, onVisual);
			text = lerpArgb(offText, onText, onVisual);
		}

		guiGraphics.fill(x, y, x + w, y + h, bg);
		guiGraphics.renderOutline(x, y, w, h, 0x22FFFFFF);

		// Subtle click/press pulse: an inner outline and faint fill. Kept minimal to avoid "button flash".
		if (pulse > 0.0f && w > 4 && h > 4) {
			int innerAlpha = Math.max(0, Math.min(255, Math.round(130.0f * pulse)));
			int inner = (innerAlpha << 24) | 0xFFFFFF;
			guiGraphics.renderOutline(x + 1, y + 1, w - 2, h - 2, inner);
			int fillAlpha = Math.max(0, Math.min(255, Math.round(28.0f * pulse)));
			if (fillAlpha > 0) {
				guiGraphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, (fillAlpha << 24) | 0xFFFFFF);
			}
		}

		String stateText = onVisual >= 0.5f ? "ON" : "OFF";
		var font = Minecraft.getInstance().font;
		int stateY = y + Math.max(0, (h - 8) / 2);
		guiGraphics.drawCenteredString(font, Component.literal(stateText), x + w / 2, stateY, text);
	}

	private static int lerpArgb(int a, int b, float t) {
		t = net.minecraft.util.Mth.clamp(t, 0.0f, 1.0f);
		int aA = (a >>> 24) & 0xFF;
		int aR = (a >>> 16) & 0xFF;
		int aG = (a >>> 8) & 0xFF;
		int aB = a & 0xFF;
		int bA = (b >>> 24) & 0xFF;
		int bR = (b >>> 16) & 0xFF;
		int bG = (b >>> 8) & 0xFF;
		int bB = b & 0xFF;
		int oA = aA + Math.round((bA - aA) * t);
		int oR = aR + Math.round((bR - aR) * t);
		int oG = aG + Math.round((bG - aG) * t);
		int oB = aB + Math.round((bB - aB) * t);
		return (oA << 24) | (oR << 16) | (oG << 8) | oB;
	}

	public static void drawDropdownCaret(GuiGraphics guiGraphics, int x, int y, int w, int h, boolean active) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int cx = x + (w - 6) / 2;
		int cy = y + h / 2;
		int caret = active ? 0xCCFFFFFF : 0x55FFFFFF;
		guiGraphics.fill(cx, cy - 1, cx + 6, cy, caret);
		guiGraphics.fill(cx + 1, cy, cx + 5, cy + 1, caret);
		guiGraphics.fill(cx + 2, cy + 1, cx + 4, cy + 2, caret);
	}
}
