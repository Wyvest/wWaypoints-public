package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.UiScale;
import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointListHeaderLayout {
	private WaypointListHeaderLayout() {
	}

	static Initial initial(boolean compact, boolean largeCompact, float uiScale, int listWidth) {
		int dimBtnW = UiScale.s(compact ? 112 : 124, uiScale, largeCompact ? 100 : 92);
		int dimBtnH = UiScale.s(20, uiScale, 14);
		int dimGap = largeCompact ? UiScale.s(4, uiScale, 3) : UiScale.s(6, uiScale, 3);
		int minSearchW = UiScale.s(largeCompact ? 32 : (compact ? 86 : 96), uiScale, largeCompact ? 24 : 64);
		int minDimW = UiScale.s(largeCompact ? 76 : (compact ? 92 : 98), uiScale, largeCompact ? 70 : 64);
		int minSearchFloor = largeCompact ? UiScale.s(18, uiScale, 14) : 40;
		int backW = dimBtnH;
		int backGap = dimGap;
		int folderToggleW = dimBtnH;
		int folderToggleGap = dimGap;
		int addWaypointW = dimBtnH;
		int addWaypointGap = dimGap;
		int dimW = Math.max(minDimW, dimBtnW - addWaypointW - addWaypointGap);
		int searchW = listWidth - backW - backGap - folderToggleW - folderToggleGap - addWaypointW - addWaypointGap - dimW - dimGap;
		if (searchW < minSearchW) {
			int deficit = minSearchW - searchW;
			int reduceDim = Math.min(deficit, Math.max(0, dimW - minDimW));
			dimW -= reduceDim;
			searchW = listWidth - backW - backGap - folderToggleW - folderToggleGap - addWaypointW - addWaypointGap - dimW - dimGap;
		}
		if (searchW < minSearchFloor) {
			int deficit = minSearchFloor - searchW;
			int hardMinDimW = UiScale.s(60, uiScale, 60);
			int reduceDim = Math.min(deficit, Math.max(0, dimW - hardMinDimW));
			dimW -= reduceDim;
			searchW = listWidth - backW - backGap - folderToggleW - folderToggleGap - addWaypointW - addWaypointGap - dimW - dimGap;
		}
		searchW = Math.max(minSearchFloor, searchW);
		return new Initial(dimBtnH, dimGap, dimW, backW, backGap, folderToggleW, folderToggleGap, addWaypointW, addWaypointGap, searchW);
	}

	static void applyToggleLayout(
		AbstractWidget backButton,
		AbstractWidget searchBox,
		AbstractWidget dimensionButton,
		AbstractWidget folderToggleButton,
		AbstractWidget addWaypointButton,
		AbstractWidget invitationButton,
		int listLeft,
		int listWidth,
		float uiScale,
		int baseDimensionWidth,
		boolean showBack,
		boolean showFolderToggle,
		boolean showInvitations,
		boolean largeCompact
	) {
		if (backButton == null || searchBox == null || dimensionButton == null || folderToggleButton == null || addWaypointButton == null || invitationButton == null) {
			return;
		}
		int dimGap = largeCompact ? UiScale.s(4, uiScale, 3) : UiScale.s(6, uiScale, 3);
		int backW = backButton.getWidth();
		int backGap = dimGap;
		int folderToggleW = folderToggleButton.getWidth();
		int folderToggleGap = dimGap;
		int addWaypointW = addWaypointButton.getWidth();
		int addWaypointGap = dimGap;
		int inboxExtra = showInvitations ? invitationButton.getWidth() + dimGap : 0;
		int dimW = Math.max(UiScale.s(60, uiScale, 60), baseDimensionWidth - inboxExtra);
		int backExtra = showBack ? backW + backGap : 0;
		int folderExtra = showFolderToggle ? (folderToggleW + folderToggleGap) : 0;
		WidgetVisibility.set(backButton, showBack);
		folderToggleButton.setX(listLeft + backExtra);
		int addWaypointX = listLeft + backExtra + folderExtra;
		addWaypointButton.setX(addWaypointX);
		int searchX = addWaypointX + addWaypointW + addWaypointGap;
		int searchW = listWidth - backExtra - folderExtra - addWaypointW - addWaypointGap - dimW - dimGap - inboxExtra;
		int minSearchFloor = largeCompact ? UiScale.s(18, uiScale, 14) : 40;
		if (searchW < minSearchFloor && largeCompact) {
			int hardMinDimW = UiScale.s(60, uiScale, 60);
			int reduceDim = Math.min(minSearchFloor - searchW, Math.max(0, dimW - hardMinDimW));
			dimW -= reduceDim;
			dimensionButton.setWidth(dimW);
			searchW = listWidth - backExtra - folderExtra - addWaypointW - addWaypointGap - dimW - dimGap - inboxExtra;
		}
		searchW = Math.max(minSearchFloor, searchW);
		SearchEditBoxFactory.setBounds(searchBox, searchX, searchBox.getY(), searchW, searchBox.getHeight());
		dimensionButton.setX(searchX + searchW + dimGap);
		dimensionButton.setWidth(dimW);
		invitationButton.setX(listLeft + listWidth - invitationButton.getWidth());
		WidgetVisibility.set(invitationButton, showInvitations);
	}

	record Initial(
		int buttonHeight,
		int gap,
		int dimensionWidth,
		int backWidth,
		int backGap,
		int folderToggleWidth,
		int folderToggleGap,
		int addWaypointWidth,
		int addWaypointGap,
		int searchWidth
	) {
	}
}







