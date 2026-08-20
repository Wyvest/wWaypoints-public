package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.IconElement;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Locale;
import java.util.function.Supplier;

final class WaypointListRowIconRenderer {
	private WaypointListRowIconRenderer() {
	}

	static int renderPrefix(
		GuiGraphics guiGraphics,
		Font font,
		Waypoint waypoint,
		IconElement.Source source,
		Supplier<String> blockIconId,
		Supplier<String> customIconFile,
		int textX,
		int drawY,
		int rowHeight,
		int backgroundRgb,
		float entryAnim,
		boolean initialAlwaysCapitalize
	) {
		if (source == IconElement.Source.FIRST_LETTER) {
			String letter = waypoint != null ? waypoint.getFirstLetterOrW() : "";
			if (initialAlwaysCapitalize && letter != null && !letter.isEmpty()) {
				letter = letter.toUpperCase(Locale.ROOT);
			}
			if (letter == null) {
				letter = "";
			}
			int boxSize = 14;
			int boxX = textX;
			int boxY = drawY + Math.max(0, (rowHeight - boxSize) / 2);
			guiGraphics.fill(boxX, boxY, boxX + boxSize, boxY + boxSize, scaleAlpha(0x20101010, entryAnim));
			int outlineColor = scaleAlpha(0xFF000000 | (waypoint != null ? waypoint.getColor() & 0xFFFFFF : 0), entryAnim);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, boxX, boxY, boxSize, boxSize, outlineColor);
			int ly = boxY + Math.max(0, (boxSize - font.lineHeight) / 2) + 1;
			guiGraphics.drawCenteredString(font, Component.literal(letter), boxX + (boxSize / 2), ly, scaleAlpha(0xFFFFFFFF, entryAnim));
			return textX + 18;
		}
		if (source == IconElement.Source.BLOCK) {
			int iconFadeMaskRgb = backgroundRgb != 0 ? backgroundRgb : 0x14101010;
			WaypointListAnimatedIconRenderer.render(guiGraphics, blockIconId.get(), textX, drawY + 3, entryAnim, iconFadeMaskRgb);
			return textX + 18;
		}
		if (source == IconElement.Source.CUSTOM) {
			WaypointIconPreviewRenderer.renderCustom(guiGraphics, font, customIconFile.get(), textX, drawY + 3, 16, 16);
			return textX + 18;
		}
		return textX;
	}

	private static int scaleAlpha(int argb, float scale) {
		int a = ColorUtil.clampChannel(Math.round(((argb >>> 24) & 255) * Mth.clamp(scale, 0.0F, 1.0F)));
		return (argb & 0x00FFFFFF) | (a << 24);
	}
}







