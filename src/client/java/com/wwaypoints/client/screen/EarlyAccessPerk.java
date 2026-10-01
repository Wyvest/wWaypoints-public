package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Shared tier clarification; hover uses modal coordinates and the tooltip uses screen coordinates. */
final class EarlyAccessPerk {
	static final String TITLE = "Early access*";
	static final String PARTY_TITLE = "Early access to mods and releases*";
	static final String TOOLTIP = "Early access is not included in the $3/month wWaypoint Sharing tier. "
		+ "Choose Early Access or Early Access + wWaypoint Sharing on Patreon. "
		+ "Early Access alone does not include waypoint sharing.";
	private int hoverMouseX, hoverMouseY;
	private boolean hovered;

	void beginFrame(int logicalMouseX, int logicalMouseY) {
		hoverMouseX = logicalMouseX;
		hoverMouseY = logicalMouseY;
		hovered = false;
	}

	void render(GuiGraphics graphics, Font font, String text, int x, int y, int width, int color) {
		MembershipOfferRenderer.wrapped(graphics, font, text, x, y, width, color, Integer.MAX_VALUE);
		if (!text.endsWith("*")) return;
		var lines = font.split(Component.literal(text), width);
		if (lines.isEmpty()) return;
		int last = lines.size() - 1;
		MarkerBounds marker = markerBounds(x, y, font.width(lines.get(last)), last,
			font.lineHeight + 2, font.width("*"), font.lineHeight);
		hovered |= marker.contains(hoverMouseX, hoverMouseY);
	}

	/** Called only after the modal pose has been restored. Vanilla handles wrapping and screen edges. */
	void renderTooltip(GuiGraphics graphics, int screenMouseX, int screenMouseY) {
		if (hovered) GuiCompat.tooltip(graphics, Component.literal(TOOLTIP), screenMouseX, screenMouseY);
	}

	static MarkerBounds markerBounds(int x, int y, int lastLineWidth, int lastLineIndex,
		int lineStep, int markerWidth, int lineHeight) {
		return new MarkerBounds(x + lastLineWidth - markerWidth - 2, y + lastLineIndex * lineStep - 2,
			markerWidth + 4, lineHeight + 4);
	}

	record MarkerBounds(int x, int y, int width, int height) {
		boolean contains(int mouseX, int mouseY) {
			return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
		}
	}
}
