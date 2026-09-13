package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** Shared electric-gold treatment for party sponsorship actions, not an access indicator. */
final class PartyPowerActionVisuals {
	static final Identifier BOLT = CompatId.of("wwaypoints", "textures/gui/icons/membership_power.png");
	static final int ICON_WIDTH = 16;
	static final int ICON_GAP = 6;
	private static final int GOLD = 0xEDC878;

	private PartyPowerActionVisuals() { }

	static void background(GuiGraphics graphics, int x, int y, int width, int height,
		boolean highlighted, PartyPowerPulse pulse) {
		float intensity = pulse.actionIntensity(highlighted);
		int glow = 28 + Math.round(intensity * 50);
		for (int distance = 1; distance <= 3; distance++) {
			GuiCompat.renderOutline(graphics, x - distance, y - distance, width + distance * 2,
				height + distance * 2, ((glow / (distance * distance)) << 24) | GOLD);
		}
		graphics.fill(x, y, x + width, y + height, 0xFF211B12);
		for (int row = 1; row < height - 1; row++) {
			int alpha = 12 + Math.round(intensity * 24) + (height - row) * 22 / height;
			graphics.fill(x + 1, y + row, x + width - 1, y + row + 1, (alpha << 24) | GOLD);
		}
		GuiCompat.renderOutline(graphics, x, y, width, height, highlighted ? 0xFFFFE6A4 : 0xFFEDC878);
		graphics.hLine(x + 1, x + width - 2, y + 1, ((32 + Math.round(intensity * 45)) << 24) | 0xFFF0BC);
	}

	static void bolt(GuiGraphics graphics, int x, int y, int color) {
		GuiCompat.blit(graphics, BOLT, x, y, 0, 0, ICON_WIDTH, ICON_WIDTH, ICON_WIDTH, ICON_WIDTH, color);
	}
}
