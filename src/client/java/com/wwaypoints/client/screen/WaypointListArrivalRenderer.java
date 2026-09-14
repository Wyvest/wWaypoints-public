package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ReceivedWaypointHighlights;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.GuiGraphics;

final class WaypointListArrivalRenderer {
	private WaypointListArrivalRenderer() { }

	static void render(GuiGraphics graphics, String id, int left, int right, int top, int height, float reveal) {
		float strength = ReceivedWaypointHighlights.visibleStrength(WaypointsClient.waypointManager, id) * reveal;
		int alpha = Math.round(255 * strength);
		if (alpha <= 0 || right - left < 6 || height < 6) return;
		// Inset from the existing row edges so selection and drag indicators stay readable.
		GuiCompat.renderOutline(graphics, left + 1, top + 1, right - left - 2, height - 2,
			(alpha << 24) | 0xFFFFFF);
		GuiCompat.renderOutline(graphics, left + 2, top + 2, right - left - 4, height - 4,
			(Math.round(alpha * 0.16f) << 24) | 0xFFFFFF);
	}
}
