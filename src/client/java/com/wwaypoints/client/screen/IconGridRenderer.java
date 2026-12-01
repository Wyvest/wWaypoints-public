package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

final class IconGridRenderer {
	private IconGridRenderer() {
	}

	static int scaledMouse(double coordinate, float screenScale) {
		return (int)Math.floor(coordinate / screenScale);
	}

	static void renderFrame(
		GuiGraphics g,
		Font font,
		Component title,
		int screenWidth,
		int screenHeight,
		float screenScale,
		int panelX,
		int panelY,
		int panelW,
		int panelH
	) {
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(screenScale, screenScale);
		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			g.fill(0, 0, screenWidth, screenHeight, 0xA0000000);
		}
		g.fill(panelX - 4, panelY - 4, panelX + panelW + 4, panelY + panelH + 4,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupPanelShadow() : 0x50000000);
		g.fill(panelX, panelY, panelX + panelW, panelY + panelH,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupPanelBg() : 0xC0101010);
		g.fill(panelX, panelY, panelX + panelW, panelY + 24,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupHeaderBg() : 0x80202020);
		g.drawCenteredString(font, title, panelX + panelW / 2, panelY + 8, 0xFFFFFFFF);
	}

	static <T> void render(
		GuiGraphics g,
		Font font,
		List<T> cells,
		Grid grid,
		int hoverIndex,
		int separatorStartCell,
		int separatorEndCell,
		String separatorLabel,
		CellState<T> state,
		CellPainter<T> painter
	) {
		g.enableScissor(grid.scissorX1, grid.scissorY1, grid.scissorX2, grid.scissorY2);
		int start = grid.scrollRow * grid.cols;
		int end = Math.min(cells.size(), start + (grid.visibleRows + 1) * grid.cols);
		for (int i = start; i < end; i++) {
			int local = i - start;
			int row = local / grid.cols;
			int col = local % grid.cols;
			int x = grid.x + col * grid.cell;
			int y = grid.y + row * grid.cell;

			if (separatorStartCell >= 0 && i >= separatorStartCell && i < separatorEndCell) {
				if (col == 0) {
					int mid = y + grid.cell / 2;
					g.fill(grid.x, mid, grid.x + grid.w, mid + 1, 0x304C9AFF);
					g.drawString(font, Component.literal(separatorLabel), grid.x + 2, y + 4, 0xFF8FA0B3, false);
				}
				continue;
			}

			T cell = cells.get(i);
			if (cell == null) {
				continue;
			}

			g.fill(x, y, x + grid.cell, y + grid.cell, 0x12000000);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, grid.cell, grid.cell, 0x20000000);
			if (state.pinned(cell)) {
				com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x + 1, y + 1, grid.cell - 2, grid.cell - 2, 0xFFE7C14D);
			}
			if (state.selected(cell)) {
				com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, grid.cell, grid.cell, 0xFFFFFFFF);
				com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x + 1, y + 1, grid.cell - 2, grid.cell - 2, 0xFF111111);
			}
			if (i == hoverIndex) {
				g.fill(x, y, x + grid.cell, y + grid.cell, 0x204C9AFF);
				com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, grid.cell, grid.cell, 0xFF4C9AFF);
			}
			painter.paint(g, cell, x, y, grid.cell);
		}
		g.disableScissor();
	}

	record Grid(
		int x,
		int y,
		int w,
		int h,
		int cell,
		int cols,
		int visibleRows,
		int scrollRow,
		int scissorX1,
		int scissorY1,
		int scissorX2,
		int scissorY2
	) {
	}

	interface CellState<T> {
		boolean pinned(T cell);

		boolean selected(T cell);
	}

	interface CellPainter<T> {
		void paint(GuiGraphics g, T cell, int x, int y, int cellSize);
	}
}
