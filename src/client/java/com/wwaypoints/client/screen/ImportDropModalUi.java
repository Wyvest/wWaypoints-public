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
		if (UiDialogClose.contains(x + modalW, y, ImportUiChrome.HEADER_HEIGHT, mouseX, mouseY)) {
			return Action.CLOSE;
		}
		int openX = x + modalW / 2 - BROWSE_W / 2;
		int openY = browseY(y, modalH);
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
		String dropText,
		Component feedback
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
		ImportUiChrome.frame(graphics, font, Component.literal(title), x, y, modalW, modalH);
		UiDialogClose.render(graphics, x + modalW, y, ImportUiChrome.HEADER_HEIGHT, mouseX, mouseY);

		int dropX = x + 18;
		int dropY = y + DROP_Y;
		int dropW = modalW - 36;
		int dropH = dropHeight(modalH);
		boolean dropHovered = mouseX >= dropX && mouseX <= dropX + dropW && mouseY >= dropY && mouseY <= dropY + dropH;
		graphics.fill(dropX, dropY, dropX + dropW, dropY + dropH, dropHovered ? 0x321F4D8D : 0x2A111820);
		drawDashedOutline(graphics, dropX, dropY, dropW, dropH, dropHovered ? UiTheme.ACCENT : 0x907A8490);

		int openY = browseY(y, modalH);
		int iconSize = 32;
		int iconX = x + modalW / 2 - iconSize / 2;
		int lineStep = font.lineHeight + 7;
		int textBlockH = font.lineHeight + lineStep;
		int contentH = iconSize + 10 + textBlockH;
		int iconY = dropY + Math.max(4, (openY - dropY - 8 - contentH) / 2);
		com.wwaypoints.client.compat.GuiCompat.blit(graphics, PresetLibraryScreen.IMPORT_DROP_ICON, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, 16, 16, 16, 16, UiTheme.TEXT);
		int textY = iconY + iconSize + 10;
		graphics.drawCenteredString(font, Component.literal(dropText), x + modalW / 2, textY, UiTheme.TEXT);
		Component detail = feedback == null ? Component.literal("or click the button below to browse") : feedback;
		graphics.drawCenteredString(font, detail, x + modalW / 2, textY + lineStep, UiTheme.TEXT_MUTED);

		int openX = x + modalW / 2 - BROWSE_W / 2;
		renderButton(graphics, font, openX, openY, BROWSE_W, BROWSE_H, "Browse File", false, true, true, mouseX, mouseY);

		int cancelX = x + modalW - 18 - CANCEL_W;
		int cancelY = y + modalH - 34;
		renderButton(graphics, font, cancelX, cancelY, CANCEL_W, CANCEL_H, "Cancel", false, false, true, mouseX, mouseY);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}

	private static int dropHeight(int modalH) {
		return Math.max(118, modalH - 96);
	}

	private static int browseY(int y, int modalH) {
		return y + DROP_Y + dropHeight(modalH) - BROWSE_H - 12;
	}

	private static void renderButton(GuiGraphics graphics, Font font, int x, int y, int w, int h, String label, boolean danger, boolean primary, boolean active, int mouseX, int mouseY) {
		boolean hovered = active && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
		int bg = !active ? UiTheme.CONTROL_BG_DISABLED
			: primary ? (hovered ? 0x66396FB3 : 0x402B5F9F)
			: (hovered ? UiTheme.CONTROL_BG_HOVER : UiTheme.CONTROL_BG);
		int border = danger ? (hovered ? 0xFFFF5555 : 0xB0AA3333)
			: primary ? 0xFF4DA3FF
			: (hovered ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER);
		int color = danger ? 0xFFFF6666 : (active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE);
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

}
