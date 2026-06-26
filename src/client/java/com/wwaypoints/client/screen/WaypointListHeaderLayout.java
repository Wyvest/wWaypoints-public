package com.wwaypoints.client.screen;

import com.wwaypoints.client.UiScale;
import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointListHeaderLayout {
	private WaypointListHeaderLayout() {
	}

	static Initial initial(boolean compact, float uiScale, int listWidth) {
		int dimBtnW = UiScale.s(compact ? 112 : 124, uiScale, 92);
		int dimBtnH = UiScale.s(20, uiScale, 14);
		int dimGap = UiScale.s(6, uiScale, 3);
		int minSearchW = UiScale.s(compact ? 86 : 96, uiScale, 64);
		int minDimW = UiScale.s(compact ? 92 : 98, uiScale, 70);
		int dimW = dimBtnW;
		int backW = dimBtnH;
		int backGap = dimGap;
		int folderToggleW = dimBtnH;
		int folderToggleGap = dimGap;
		int searchW = listWidth - backW - backGap - folderToggleW - folderToggleGap - dimW - dimGap;
		if (searchW < minSearchW) {
			int deficit = minSearchW - searchW;
			int reduceDim = Math.min(deficit, Math.max(0, dimW - minDimW));
			dimW -= reduceDim;
			searchW = listWidth - backW - backGap - folderToggleW - folderToggleGap - dimW - dimGap;
			searchW = Math.max(40, searchW);
		}
		return new Initial(dimBtnH, dimGap, dimW, backW, backGap, folderToggleW, folderToggleGap, searchW);
	}

	static void applyToggleLayout(
		AbstractWidget backButton,
		AbstractWidget searchBox,
		AbstractWidget dimensionButton,
		AbstractWidget folderToggleButton,
		int listLeft,
		int listWidth,
		float uiScale,
		boolean showFolderToggle
	) {
		if (backButton == null || searchBox == null || dimensionButton == null || folderToggleButton == null) {
			return;
		}
		int dimGap = UiScale.s(6, uiScale, 3);
		int backW = backButton.getWidth();
		int backGap = dimGap;
		int folderToggleW = folderToggleButton.getWidth();
		int folderToggleGap = dimGap;
		int dimW = dimensionButton.getWidth();
		int extra = showFolderToggle ? (folderToggleW + folderToggleGap) : 0;
		int searchX = listLeft + backW + backGap + extra;
		int searchW = listWidth - backW - backGap - extra - dimW - dimGap;
		searchW = Math.max(40, searchW);
		searchBox.setX(searchX);
		searchBox.setWidth(searchW);
		dimensionButton.setX(searchX + searchW + dimGap);
	}

	record Initial(
		int buttonHeight,
		int gap,
		int dimensionWidth,
		int backWidth,
		int backGap,
		int folderToggleWidth,
		int folderToggleGap,
		int searchWidth
	) {
	}
}







