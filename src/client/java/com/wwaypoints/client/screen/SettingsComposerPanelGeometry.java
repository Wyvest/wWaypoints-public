package com.wwaypoints.client.screen;

final class SettingsComposerPanelGeometry {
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

	static int layerIndexAt(int panelY, int rowH, double mouseY) {
		int baseY = panelY + 30;
		int layerRowH = Math.max(26, rowH + 6);
		int layerRowGap = 8;
		int rel = (int)(mouseY - baseY);
		if (rel < 0) {
			return -1;
		}
		int stride = layerRowH + layerRowGap;
		return rel / stride;
	}

	static int blockRenderRowY(int panelY, int panelH, int rowH, int layerCount) {
		int baseY = panelY + 30;
		int layerRowH = Math.max(26, rowH + 6);
		int layerRowGap = 8;
		int naturalY = baseY + layerCount * (layerRowH + layerRowGap) + 10;
		int bottomY = panelY + panelH - layerRowH - 14;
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
		int layerRowH = Math.max(26, rowH + 6);
		int rowLeft = panelX + 2;
		int rowRight = panelX + panelW - 2;
		return mouseX >= rowLeft && mouseX <= rowRight && mouseY >= rowY - 2 && mouseY <= rowY + layerRowH + 2;
	}

	static boolean blockRenderCheckContains(int panelX, int panelW, double mouseX, double mouseY, boolean rowContains) {
		if (!rowContains) {
			return false;
		}
		int rowRight = panelX + panelW - 2;
		int checkSize = 14;
		int checkX = rowRight - checkSize - 8;
		return mouseX >= checkX - 4 && mouseX <= checkX + checkSize + 4;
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
		int propsScrollTop,
		int propsScrollBottom
	) {
	}

	static PanelLayout composerPanels(int outerX, int outerW, int areaY, int areaH, int outerGap, int rowH) {
		int layersW = Math.min(160, Math.max(130, Math.round(outerW * 0.18F)));
		int propsW = Math.min(260, Math.max(210, Math.round(outerW * 0.28F)));
		int canvasW = Math.max(160, outerW - layersW - propsW - outerGap * 2);
		int layersX = outerX;
		int canvasX = layersX + layersW + outerGap;
		int propsX = canvasX + canvasW + outerGap;
		int propsScrollTop = areaY + 74;
		int propsScrollBottom = areaY + areaH - Math.max(16, rowH) - 32;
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
			propsScrollTop,
			propsScrollBottom
		);
	}

}







