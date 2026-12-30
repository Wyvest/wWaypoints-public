package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

import java.util.List;

final class IconGridLayout {
	private IconGridLayout() {
	}

	static boolean contains(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
	}

	static int arrowStep(int key, int columns) {
		return switch (key) {
			case GLFW.GLFW_KEY_LEFT -> -1;
			case GLFW.GLFW_KEY_RIGHT -> 1;
			case GLFW.GLFW_KEY_UP -> -columns;
			case GLFW.GLFW_KEY_DOWN -> columns;
			default -> 0;
		};
	}

	static int moveFocus(List<?> cells, int current, int step) {
		if (step == 0) return current;
		int start = current < 0 ? (step < 0 ? cells.size() - 1 : 0) : current + step;
		int stride = current < 0 ? Integer.signum(step) : step;
		for (int next = start; next >= 0 && next < cells.size(); next += stride) {
			if (cells.get(next) != null) return next;
		}
		return current;
	}

	static int revealRow(int row, int scrollRow, int visibleRows, int rowsTotal) {
		int next = Math.min(scrollRow, row);
		next = Math.max(next, row - visibleRows + 1);
		return UiListViewport.clampScrollRow(next, rowsTotal, visibleRows);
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
		int gridHeight,
		int scrollRow
	) {
		// The grid also draws the visible top of the next row, so its height is the limit, not the count of full rows.
		if (cellSize <= 0 || columns <= 0 || mouseY >= gridY + gridHeight) {
			return -1;
		}
		int column = (int)((mouseX - gridX) / cellSize);
		int row = (int)((mouseY - gridY) / cellSize);
		if (column < 0 || column >= columns || row < 0) {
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
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(gridY, gridHeight, visibleRows, rows, scrollRow, 18);
		if (thumb == null) {
			return;
		}
		graphics.fill(trackX, gridY, trackX + 2, trackBottom, 0x3FFFFFFF);
		graphics.fill(trackX, thumb.y(), trackX + 2, thumb.y() + thumb.height(), 0xB0FFFFFF);
	}
}
