package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class WaypointListRowTransientRenderer {
	private WaypointListRowTransientRenderer() {
	}

	static void renderDraggingPlaceholder(
		GuiGraphics guiGraphics,
		int rowLeft,
		int rowRight,
		int drawY,
		int listRowHeight,
		float entryAnim
	) {
		int placeholderBg = scaleAlpha(0x0C000000, entryAnim);
		guiGraphics.fill(rowLeft + 4, drawY + 2, rowRight - 4, drawY + listRowHeight - 2, placeholderBg);
	}

	static boolean pushDeleteTransform(
		GuiGraphics guiGraphics,
		WaypointListDeleteActions.RowAnimationState deleteState,
		int rowLeft,
		int drawY,
		int listWidth,
		int listRowHeight
	) {
		if (deleteState == null || !deleteState.deleting()) {
			return false;
		}
		float cx = rowLeft + (listWidth / 2.0f);
		float cy = drawY + (listRowHeight / 2.0f);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(cx, cy);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(deleteState.scale(), deleteState.scale());
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(-cx, -cy);
		return true;
	}

	static void renderDeleteOverlayAndPop(
		GuiGraphics guiGraphics,
		WaypointListDeleteActions.RowAnimationState deleteState,
		int rowLeft,
		int rowRight,
		int drawY,
		int listRowHeight
	) {
		if (deleteState != null && deleteState.overlayArgb() != 0) {
			guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + listRowHeight, deleteState.overlayArgb());
		}
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	static void renderEmptyMessage(GuiGraphics guiGraphics, Font font, int listLeft, int listTop) {
		guiGraphics.drawString(font, Component.literal("No waypoints yet"), listLeft + 8, listTop + 6, UiTheme.themedColor(0xFFAAAAAA, UiTheme.textMuted()), false);
	}

	private static int scaleAlpha(int argb, float scale) {
		int a = ColorUtil.clampChannel(Math.round(((argb >>> 24) & 255) * Mth.clamp(scale, 0.0F, 1.0F)));
		return (argb & 0x00FFFFFF) | (a << 24);
	}
}







