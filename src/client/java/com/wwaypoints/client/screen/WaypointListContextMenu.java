package com.wwaypoints.client.screen;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class WaypointListContextMenu {
	private WaypointListContextMenu() {
	}

	static boolean handleClick(
		boolean open,
		List<ContextAction> actions,
		Font font,
		int contextMenuX,
		int contextMenuY,
		int windowLeft,
		int windowTop,
		int windowWidth,
		int windowHeight,
		int contextPad,
		int contextRowHeight,
		int contextHpad,
		double mouseX,
		double mouseY,
		Runnable close
	) {
		if (!open || actions.isEmpty()) {
			return false;
		}
		int menuX = left(font, actions, contextMenuX, windowLeft, windowWidth, contextHpad);
		int menuY = top(actions, contextMenuY, windowTop, windowHeight, contextPad, contextRowHeight);
		int width = width(font, actions, contextHpad);
		int height = height(actions, contextPad, contextRowHeight);
		if (mouseX < menuX || mouseX > menuX + width || mouseY < menuY || mouseY > menuY + height) {
			return false;
		}
		int rowIndex = UiListViewport.rowIndexAt(mouseY, menuY + contextPad, contextRowHeight, actions.size());
		if (rowIndex < 0) {
			return true;
		}
		ContextAction action = actions.get(rowIndex);
		action.action.run();
		close.run();
		return true;
	}

	static boolean isMouseOver(
		boolean open,
		List<ContextAction> actions,
		Font font,
		int contextMenuX,
		int contextMenuY,
		int windowLeft,
		int windowTop,
		int windowWidth,
		int windowHeight,
		int contextPad,
		int contextRowHeight,
		int contextHpad,
		double mouseX,
		double mouseY
	) {
		if (!open || actions.isEmpty()) {
			return false;
		}
		int menuX = left(font, actions, contextMenuX, windowLeft, windowWidth, contextHpad);
		int menuY = top(actions, contextMenuY, windowTop, windowHeight, contextPad, contextRowHeight);
		int width = width(font, actions, contextHpad);
		int height = height(actions, contextPad, contextRowHeight);
		return mouseX >= menuX && mouseX <= menuX + width && mouseY >= menuY && mouseY <= menuY + height;
	}

	static void render(
		GuiGraphics guiGraphics,
		Font font,
		boolean open,
		List<ContextAction> actions,
		int contextMenuX,
		int contextMenuY,
		int windowLeft,
		int windowTop,
		int windowWidth,
		int windowHeight,
		int contextPad,
		int contextRowHeight,
		int contextHpad,
		int mouseX,
		int mouseY
	) {
		if (!open || actions.isEmpty()) {
			return;
		}
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		int menuX = left(font, actions, contextMenuX, windowLeft, windowWidth, contextHpad);
		int menuY = top(actions, contextMenuY, windowTop, windowHeight, contextPad, contextRowHeight);
		int width = width(font, actions, contextHpad);
		int height = height(actions, contextPad, contextRowHeight);
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + height, 0xFF101010);
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + 1, 0xFF4C9AFF);
		guiGraphics.fill(menuX, menuY + height - 1, menuX + width, menuY + height, 0xFF4C9AFF);
		int rowY = menuY + contextPad;
		for (ContextAction action : actions) {
			boolean hovered = mouseX >= menuX && mouseX <= menuX + width && mouseY >= rowY && mouseY <= rowY + contextRowHeight;
			if (hovered) {
				guiGraphics.fill(menuX + 1, rowY, menuX + width - 1, rowY + contextRowHeight, 0x2A4C9AFF);
			}
			int color = action.colorOverride != -1 ? action.colorOverride : (action.destructive ? 0xFFDD6B6B : 0xFFE6E6E6);
			guiGraphics.drawString(font, Component.literal(action.label), menuX + contextHpad, rowY + 5, color, false);
			rowY += contextRowHeight;
		}
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	static int width(Font font, List<ContextAction> actions, int contextHpad) {
		int width = 0;
		for (ContextAction action : actions) {
			width = Math.max(width, font.width(action.label));
		}
		return Math.max(140, width + contextHpad * 2);
	}

	static int height(List<ContextAction> actions, int contextPad, int contextRowHeight) {
		return contextPad * 2 + actions.size() * contextRowHeight;
	}

	static int left(Font font, List<ContextAction> actions, int contextMenuX, int windowLeft, int windowWidth, int contextHpad) {
		int width = width(font, actions, contextHpad);
		int minX = windowLeft + 6;
		int maxX = windowLeft + windowWidth - width - 6;
		return UiRenderUtil.clampInt(contextMenuX, minX, Math.max(minX, maxX));
	}

	static int top(List<ContextAction> actions, int contextMenuY, int windowTop, int windowHeight, int contextPad, int contextRowHeight) {
		int height = height(actions, contextPad, contextRowHeight);
		int minY = windowTop + 6;
		int maxY = windowTop + windowHeight - height - 6;
		return UiRenderUtil.clampInt(contextMenuY, minY, Math.max(minY, maxY));
	}
}







