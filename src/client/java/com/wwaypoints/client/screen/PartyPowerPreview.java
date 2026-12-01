package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** A single personal focal point: the current player's skin energizes the existing folder icon. */
final class PartyPowerPreview {
	private static final Identifier FOLDER = CompatId.of("wwaypoints", "textures/gui/icons/folder_closed.png");
	private static final int GOLD = 0xEDC878;
	private static final int TILE = 24;

	private PartyPowerPreview() { }

	static void render(GuiGraphics graphics, Font font, int x, int y, PartyPowerPulse pulse) {
		int sourceX = x + 4;
		int folderX = x + MembershipOfferLayout.PARTY_VISUAL_WIDTH - TILE - 4;
		int lineStart = sourceX + TILE + 3, lineEnd = folderX - 3, lineY = y + TILE / 2;
		graphics.fill(lineStart, lineY, lineEnd, lineY + 1, 0x35EDC878);
		int center = lineStart + Math.round(pulse.position() * (lineEnd - lineStart));
		for (int band = 0; band < 7; band++) {
			int bandX = center - band * 2;
			if (bandX < lineStart || bandX + 2 > lineEnd) continue;
			int alpha = Math.round(pulse.strength() * (170 - band * 20));
			graphics.fill(bandX, lineY - 1, bandX + 2, lineY + 2, (alpha << 24) | GOLD);
		}
		int boltX = (lineStart + lineEnd - PartyPowerActionVisuals.ICON_WIDTH) / 2;
		PartyPowerActionVisuals.bolt(graphics, boltX, lineY - 8,
			((180 + Math.round(pulse.strength() * 75)) << 24) | GOLD);
		tile(graphics, sourceX, y, 24);
		tile(graphics, folderX, y, 24 + Math.round(pulse.arrival() * 38));
		var user = Minecraft.getInstance().getUser();
		SharePlayerFace.render(graphics, user.getName(), user.getProfileId().toString(), sourceX + 4, y + 4, 16);
		GuiCompat.blit(graphics, FOLDER, folderX + 4, y + 4, 0, 0, 16, 16, 16, 16, 0xFFEDC878);
		if (pulse.arrival() > 0) GuiCompat.blit(graphics, FOLDER, folderX + 4, y + 4, 0, 0, 16, 16, 16, 16,
			(Math.round(pulse.arrival() * 100) << 24) | 0xFFF0BC);
		graphics.drawString(font, "YOU", sourceX, y + TILE + 3, UiTheme.textMuted(), false);
		graphics.drawString(font, "PARTY", x + MembershipOfferLayout.PARTY_VISUAL_WIDTH - font.width("PARTY"),
			y + TILE + 3, 0xFFEDC878, false);
	}

	private static void tile(GuiGraphics graphics, int x, int y, int glowAlpha) {
		graphics.fill(x, y, x + TILE, y + TILE, 0xFF211E17);
		GuiCompat.renderOutline(graphics, x, y, TILE, TILE, 0x907E693D);
		for (int inset = 1; inset <= 3; inset++) {
			GuiCompat.renderOutline(graphics, x - inset, y - inset, TILE + inset * 2, TILE + inset * 2,
				((glowAlpha / inset) << 24) | GOLD);
		}
	}
}
