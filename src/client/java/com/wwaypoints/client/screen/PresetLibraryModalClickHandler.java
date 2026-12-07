package com.wwaypoints.client.screen;

final class PresetLibraryModalClickHandler {
	private PresetLibraryModalClickHandler() {
	}

	static boolean handleImportModalClick(PresetLibraryScreen screen, double mouseX, double mouseY, int button) {
		if (button != 0 || !screen.importModalOpen) return true;
		int modalW = screen.importModalW();
		int modalH = screen.importModalH();
		int x = screen.importModalX();
		int y = screen.importModalY();
		if (UiDialogClose.contains(x + modalW, y, PresetLibraryScreenState.MODAL_HEADER_HEIGHT, mouseX, mouseY)) {
			screen.closeImportModal();
			return true;
		}
		int dropY = y + 46;
		int dropH = Math.max(118, modalH - 96);
		int openW = 118;
		int openH = 22;
		int openX = x + modalW / 2 - openW / 2;
		int openY = dropY + dropH - openH - 22;
		if (mouseX >= openX && mouseX <= openX + openW && mouseY >= openY && mouseY <= openY + openH) {
			PresetLibraryImportExport.browseImportPreset(screen);
			return true;
		}
		int cancelW = 82;
		int cancelH = 24;
		int cancelX = x + modalW - 18 - cancelW;
		int cancelY = y + modalH - 34;
		if (mouseX >= cancelX && mouseX <= cancelX + cancelW && mouseY >= cancelY && mouseY <= cancelY + cancelH) {
			screen.closeImportModal();
			return true;
		}
		return true;
	}
}
