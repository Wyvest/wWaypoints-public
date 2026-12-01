package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class ScaledPanelFrame {
	private ScaledPanelFrame() {
	}

	static Mouse render(
		GuiGraphics g,
		Font font,
		Component title,
		int mouseX,
		int mouseY,
		int width,
		int height,
		float scale,
		int panelX,
		int panelY,
		int panelW,
		int panelH
	) {
		Mouse mouse = scaledMouse(mouseX, mouseY, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(scale, scale);
		g.fill(0, 0, width, height, UiTheme.overlayDim());
		g.fill(panelX - 6, panelY - 6, panelX + panelW + 6, panelY + panelH + 6, 0x30000000);
		g.fill(panelX, panelY, panelX + panelW, panelY + panelH, UiTheme.panelBg());
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, panelX, panelY, panelW, panelH, UiTheme.panelBorder());
		g.fill(panelX, panelY, panelX + panelW, panelY + 24, UiTheme.panelHeaderBg());
		g.drawCenteredString(font, title, panelX + panelW / 2, panelY + 8, UiTheme.text());
		return mouse;
	}

	static Mouse scaledMouse(int mouseX, int mouseY, float scale) {
		return new Mouse((int)Math.round(mouseX / scale), (int)Math.round(mouseY / scale));
	}

	record Mouse(int x, int y) {
	}
}
