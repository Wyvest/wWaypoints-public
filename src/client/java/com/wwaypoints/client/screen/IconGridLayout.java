package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

final class IconGridLayout {
	private IconGridLayout() {
	}

	static boolean contains(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
	}

	static int rowCount(int itemCount, int columns) {
		return columns <= 0 ? 0 : (itemCount + columns - 1) / columns;
	}

	static int indexAt(
		double mouseX,
		double mouseY,
		int gridX,
		int gridY,
		int cellSize,
		int columns,
		int visibleRows,
		int scrollRow
	) {
		if (cellSize <= 0 || columns <= 0) {
			return -1;
		}
		int column = (int)((mouseX - gridX) / cellSize);
		int row = (int)((mouseY - gridY) / cellSize);
		if (column < 0 || column >= columns || row < 0 || row >= visibleRows) {
			return -1;
		}
		return (scrollRow + row) * columns + column;
	}

	static int menuIndexAt(double mouseX, double mouseY, boolean open, int[] anchor, int width, int rowHeight, int itemCount) {
		if (!open || anchor == null || anchor.length < 4) {
			return -1;
		}
		int left = anchor[0] + anchor[2] - width;
		int top = anchor[1] + anchor[3] + 2;
		if (mouseX < left || mouseX > left + width) {
			return -1;
		}
		int index = (int)Math.floor((mouseY - top) / rowHeight);
		return index >= 0 && index < itemCount ? index : -1;
	}

	static int clampPopupX(int requestedX, int width, int panelX, int panelWidth) {
		int minimum = panelX + 6;
		int maximum = panelX + panelWidth - width - 6;
		return UiRenderUtil.clampInt(requestedX, minimum, Math.max(minimum, maximum));
	}

	static int clampPopupY(int requestedY, int height, int panelY, int panelHeight, int headerHeight) {
		int minimum = panelY + headerHeight + 4;
		int maximum = panelY + panelHeight - height - 6;
		return UiRenderUtil.clampInt(requestedY, minimum, Math.max(minimum, maximum));
	}

	static void renderScrollbar(
		GuiGraphics graphics,
		int rows,
		int visibleRows,
		int scrollRow,
		int gridX,
		int gridY,
		int gridWidth,
		int gridHeight
	) {
		if (rows <= visibleRows) {
			return;
		}
		int trackX = gridX + gridWidth + 3;
		int trackBottom = gridY + gridHeight;
		int thumbHeight = Math.max(18, (int)Math.round((double)visibleRows / rows * gridHeight));
		int maximumRow = Math.max(1, rows - visibleRows);
		int thumbY = gridY + (int)Math.round((scrollRow / (double)maximumRow) * (gridHeight - thumbHeight));
		graphics.fill(trackX, gridY, trackX + 2, trackBottom, 0x3FFFFFFF);
		graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, 0xB0FFFFFF);
	}
}
