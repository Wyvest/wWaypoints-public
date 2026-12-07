package com.wwaypoints.client.screen;

final class SettingsComposerPanelGeometry {
	static final int FRAME_INSET = 10;
	static final int PANEL_BORDER_INSET = 6;
	static final int PRESET_BAR_GAP = 8;
	static final int FOOTER_INSET = 8;
	static final int FOOTER_BUTTON_GAP = 6;
	static final int LAYER_ROW_INSET = 2;
	static final int LAYER_ROW_HIGHLIGHT_PAD = 2;
	private static final int LAYER_ROW_GAP = 8;
	private SettingsComposerPanelGeometry() {
	}

	static boolean contains(int x, int y, int w, int h, double mouseX, double mouseY) {
		return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
	}

	static boolean paddedPanelContains(int x, int y, int w, int h, int padX, int padTop, int padBottom, double mouseX, double mouseY) {
		int x0 = x - padX;
		int y0 = y - padTop;
		int x1 = x + w + padX;
		int y1 = y + h + padBottom;
		return mouseX >= x0 && mouseX <= x1 && mouseY >= y0 && mouseY <= y1;
	}

	static int layerRowHeight(int rowH) {
		return Math.max(26, rowH + 6);
	}

	static int layerRowY(int panelY, int rowH, int index) {
		return panelY + 30 + index * (layerRowHeight(rowH) + LAYER_ROW_GAP);
	}

	static int layerSlotAt(int panelY, int rowH, double mouseY) {
		double relative = mouseY - layerRowY(panelY, rowH, 0);
		return relative < 0 ? -1 : (int) (relative / (layerRowHeight(rowH) + LAYER_ROW_GAP));
	}

	static int layerRowAt(int panelY, int rowH, double mouseY) {
		int index = layerSlotAt(panelY, rowH, mouseY + LAYER_ROW_HIGHLIGHT_PAD);
		return index >= 0 && mouseY < layerRowY(panelY, rowH, index) + layerRowHeight(rowH) + LAYER_ROW_HIGHLIGHT_PAD
			? index : -1;
	}

	static int blockRenderRowY(int panelY, int panelH, int rowH, int layerCount) {
		int naturalY = layerRowY(panelY, rowH, layerCount);
		int bottomY = panelY + panelH - rowH - FOOTER_INSET;
		return Math.max(naturalY, bottomY);
	}

	static boolean blockRenderRowContains(
		int panelX,
		int panelW,
		int rowH,
		int rowY,
		double mouseX,
		double mouseY
	) {
		return mouseX >= panelX + 4 && mouseX < panelX + panelW - 2
			&& mouseY >= rowY && mouseY < rowY + rowH;
	}

	record PanelLayout(
		int layersX,
		int layersY,
		int layersW,
		int layersH,
		int canvasX,
		int canvasY,
		int canvasW,
		int canvasH,
		int propsX,
		int propsY,
		int propsW,
		int propsH,
		int propsScrollTop
	) {
	}

	static PanelLayout composerPanels(int outerX, int outerW, int areaY, int areaH, int outerGap) {
		int layersW = Math.min(160, Math.max(130, Math.round(outerW * 0.18F)));
		int propsW = Math.min(260, Math.max(210, Math.round(outerW * 0.28F)));
		int columnSpace = outerW - outerGap * 2;
		if (columnSpace < layersW + propsW + 160) {
			layersW = Math.min(layersW, Math.max(1, columnSpace / 3));
			propsW = Math.min(propsW, Math.max(1, columnSpace * 2 / 5));
		}
		int canvasW = Math.max(1, columnSpace - layersW - propsW);
		int layersX = outerX;
		int canvasX = layersX + layersW + outerGap;
		int propsX = canvasX + canvasW + outerGap;
		int propsScrollTop = areaY + 74;
		return new PanelLayout(
			layersX,
			areaY,
			layersW,
			areaH,
			canvasX,
			areaY,
			canvasW,
			areaH,
			propsX,
			areaY,
			propsW,
			areaH,
			propsScrollTop
		);
	}

}







