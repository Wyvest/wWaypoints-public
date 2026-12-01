package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class ImportDropModalUi {
	enum Action {
		NONE,
		BROWSE,
		CLOSE
	}

	private static final int CLOSE_OFFSET_X = 27;
	private static final int CLOSE_Y = 16;
	private static final int DROP_Y = 46;
	private static final int BROWSE_W = 128;
	private static final int BROWSE_H = 22;
	private static final int CANCEL_W = 82;
	private static final int CANCEL_H = 24;

	private ImportDropModalUi() {
	}

	static Action click(int x, int y, int modalW, int modalH, double mouseX, double mouseY, int button) {
		if (button != 0) {
			return Action.NONE;
		}
		int closeX = x + modalW - CLOSE_OFFSET_X;
		int closeY = y + CLOSE_Y;
		if (mouseX >= closeX - 8 && mouseX <= closeX + 18 && mouseY >= closeY - 8 && mouseY <= closeY + 18) {
			return Action.CLOSE;
		}
		int dropH = dropHeight(modalH);
		int openX = x + modalW / 2 - BROWSE_W / 2;
		int openY = y + DROP_Y + dropH - BROWSE_H - 22;
		if (mouseX >= openX && mouseX <= openX + BROWSE_W && mouseY >= openY && mouseY <= openY + BROWSE_H) {
			return Action.BROWSE;
		}
		int cancelX = x + modalW - 18 - CANCEL_W;
		int cancelY = y + modalH - 34;
		if (mouseX >= cancelX && mouseX <= cancelX + CANCEL_W && mouseY >= cancelY && mouseY <= cancelY + CANCEL_H) {
			return Action.CLOSE;
		}
		return Action.NONE;
	}

	static void render(
		GuiGraphics graphics,
		Font font,
		int dimX,
		int dimY,
		int dimW,
		int dimH,
		int x,
		int y,
		int modalW,
		int modalH,
		long openedAtMs,
		int mouseX,
		int mouseY,
		String title,
		String dropText
	) {
		com.wwaypoints.client.compat.GuiCompat.beginOverlay(graphics);
		float modalT = PresetLibraryRenderer.smoothAnimationProgress(openedAtMs, 170L);
		int dimAlpha = (int)(0x18 + 0x68 * modalT);
		graphics.fill(dimX, dimY, dimX + dimW, dimY + dimH, dimAlpha << 24);
		float scale = 0.96F + 0.04F * modalT;
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(x + modalW / 2.0F, y + modalH / 2.0F);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		graphics.fill(x - 3, y - 3, x + modalW + 3, y + modalH + 3, 0x70353D48);
		graphics.fill(x, y, x + modalW, y + modalH, 0xF011161C);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, modalW, modalH, 0x90606A75);

		graphics.drawCenteredString(font, Component.literal(title), x + modalW / 2, y + 16, UiTheme.text());
		drawCloseX(graphics, font, x + modalW - CLOSE_OFFSET_X, y + CLOSE_Y, mouseX, mouseY);

		int dropX = x + 18;
		int dropY = y + DROP_Y;
		int dropW = modalW - 36;
		int dropH = dropHeight(modalH);
		boolean dropHovered = mouseX >= dropX && mouseX <= dropX + dropW && mouseY >= dropY && mouseY <= dropY + dropH;
		graphics.fill(dropX, dropY, dropX + dropW, dropY + dropH, dropHovered ? 0x321F4D8D : 0x2A111820);
		drawDashedOutline(graphics, dropX, dropY, dropW, dropH, dropHovered ? UiTheme.accent() : 0x907A8490);

		int iconSize = 34;
		int iconX = x + modalW / 2 - iconSize / 2;
		int iconY = dropY + 24;
		com.wwaypoints.client.compat.GuiCompat.blit(graphics, PresetLibraryScreen.IMPORT_DROP_ICON, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, 16, 16, 16, 16, UiTheme.text());
		graphics.drawCenteredString(font, Component.literal(dropText), x + modalW / 2, iconY + iconSize + 20, UiTheme.text());
		graphics.drawCenteredString(font, Component.literal("or click the button below to browse"), x + modalW / 2, iconY + iconSize + 38, UiTheme.textMuted());

		int openX = x + modalW / 2 - BROWSE_W / 2;
		int openY = dropY + dropH - BROWSE_H - 22;
		renderButton(graphics, font, openX, openY, BROWSE_W, BROWSE_H, "Browse File", false, true, true, mouseX, mouseY);

		int cancelX = x + modalW - 18 - CANCEL_W;
		int cancelY = y + modalH - 34;
		renderButton(graphics, font, cancelX, cancelY, CANCEL_W, CANCEL_H, "Cancel", false, false, true, mouseX, mouseY);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}

	private static int dropHeight(int modalH) {
		return Math.max(118, modalH - 96);
	}

	private static void renderButton(GuiGraphics graphics, Font font, int x, int y, int w, int h, String label, boolean danger, boolean primary, boolean active, int mouseX, int mouseY) {
		boolean hovered = active && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
		int bg = !active ? UiTheme.controlBgDisabled()
			: primary ? (hovered ? 0x66396FB3 : 0x402B5F9F)
			: (hovered ? UiTheme.controlBgHover() : UiTheme.controlBg());
		int border = danger ? (hovered ? 0xFFFF5555 : 0xB0AA3333)
			: primary ? 0xFF4DA3FF
			: (hovered ? UiTheme.controlBorderHover() : UiTheme.controlBorder());
		int color = danger ? 0xFFFF6666 : (active ? UiTheme.text() : UiTheme.textSubtle());
		graphics.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, w, h, border);
		graphics.hLine(x + 1, x + w - 2, y + 1, 0x16FFFFFF);
		graphics.drawCenteredString(font, Component.literal(label != null ? label : ""), x + w / 2, y + (h - font.lineHeight) / 2 + 1, color);
	}

	private static void drawDashedOutline(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		int dash = 5;
		int gap = 4;
		for (int xx = x; xx < x + w; xx += dash + gap) {
			graphics.fill(xx, y, Math.min(xx + dash, x + w), y + 1, color);
			graphics.fill(xx, y + h - 1, Math.min(xx + dash, x + w), y + h, color);
		}
		for (int yy = y; yy < y + h; yy += dash + gap) {
			graphics.fill(x, yy, x + 1, Math.min(yy + dash, y + h), color);
			graphics.fill(x + w - 1, yy, x + w, Math.min(yy + dash, y + h), color);
		}
	}

	private static void drawCloseX(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
		boolean hovered = mouseX >= x - 8 && mouseX <= x + 18 && mouseY >= y - 8 && mouseY <= y + 18;
		int color = hovered ? 0xFFFFFFFF : UiTheme.textSubtle();
		graphics.drawString(font, Component.literal("x"), x, y - 3, color, false);
	}
}
