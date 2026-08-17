package com.wwaypoints.client.screen;

final class PresetLibraryModalClickHandler {
	private PresetLibraryModalClickHandler() {
	}

	static boolean handleCreateModalClick(PresetLibraryScreen screen, double mouseX, double mouseY, int button) {
		if (button != 0 || !screen.createModalOpen) return true;
		int modalW = screen.createModalW();
		int modalH = screen.createModalH();
		int x = screen.createModalX();
		int y = screen.createModalY();
		int closeX = x + modalW - 27;
		int closeY = y + 16;
		if (mouseX >= closeX - 8 && mouseX <= closeX + 18 && mouseY >= closeY - 8 && mouseY <= closeY + 18) {
			screen.cancelCreateFlow();
			return true;
		}
		int buttonY = y + modalH - 34;
		int createW = 80;
		int cancelW = 80;
		int gap = 8;
		int createX = x + modalW - 24 - createW;
		int cancelX = createX - gap - cancelW;
		if (mouseY >= buttonY && mouseY <= buttonY + 22) {
			if (mouseX >= cancelX && mouseX <= cancelX + cancelW) {
				screen.cancelCreateFlow();
				return true;
			}
			if (mouseX >= createX && mouseX <= createX + createW) {
				screen.confirmCreatePreset();
				return true;
			}
		}
		if (screen.createNameBox != null && screen.createNameBox.isFocused()) {
			screen.createNameBox.setFocused(false);
			if (screen.getFocused() == screen.createNameBox) screen.setFocused(null);
		}
		var clicked = screen.builtInAt(mouseX, mouseY);
		if (clicked != null) {
			screen.selectedBuiltIn = clicked;
			screen.presetNameUserModified = false;
			screen.setCreateNameDraft(com.wwaypoints.client.label.preset.LabelPresetStore.suggestedNameForBuiltIn(clicked.builtInId()));
		}
		return true;
	}

	static boolean handleDuplicateModalClick(PresetLibraryScreen screen, double mouseX, double mouseY, int button) {
		if (button != 0 || screen.duplicateModalPreset == null) return true;
		int modalW = screen.duplicateModalW();
		int modalH = screen.duplicateModalH();
		int x = screen.duplicateModalX();
		int y = screen.duplicateModalY();
		int closeX = x + modalW - 27;
		int closeY = y + 16;
		if (mouseX >= closeX - 8 && mouseX <= closeX + 18 && mouseY >= closeY - 8 && mouseY <= closeY + 18) {
			screen.closeDuplicateModal();
			return true;
		}
		int buttonY = y + modalH - 36;
		int copyW = 82;
		int cancelW = 82;
		int gap = 8;
		int copyX = x + modalW - 24 - copyW;
		int cancelX = copyX - gap - cancelW;
		if (mouseY >= buttonY && mouseY <= buttonY + 24) {
			if (mouseX >= cancelX && mouseX <= cancelX + cancelW) {
				screen.closeDuplicateModal();
				return true;
			}
			if (mouseX >= copyX && mouseX <= copyX + copyW) {
				screen.confirmDuplicatePreset();
				return true;
			}
		}
		if (screen.duplicateNameBox != null && screen.duplicateNameBox.isFocused()) {
			screen.duplicateNameBox.setFocused(false);
			if (screen.getFocused() == screen.duplicateNameBox) screen.setFocused(null);
		}
		return true;
	}

	static boolean handleDeleteModalClick(PresetLibraryScreen screen, double mouseX, double mouseY, int button) {
		if (button != 0 || screen.deleteModalPreset == null) return true;
		int modalW = screen.deleteModalW();
		int modalH = screen.deleteModalH();
		int x = screen.deleteModalX();
		int y = screen.deleteModalY();
		int closeX = x + modalW - 27;
		int closeY = y + 16;
		if (mouseX >= closeX - 8 && mouseX <= closeX + 18 && mouseY >= closeY - 8 && mouseY <= closeY + 18) {
			screen.closeDeleteModal();
			return true;
		}
		int dropdownX = x + 18;
		int dropdownY = y + 170;
		int dropdownW = modalW - 36;
		int dropdownH = 46;
		boolean dropdownActive = screen.deleteModalShowImpact && !screen.deleteModalReplacements.isEmpty();
		if (screen.deleteModalDropdownOpen && dropdownActive) {
			int rowH = 46;
			int visible = Math.min(4, screen.deleteModalReplacements.size());
			int menuY = dropdownY + dropdownH + 3;
			if (mouseX >= dropdownX && mouseX <= dropdownX + dropdownW && mouseY >= menuY && mouseY <= menuY + visible * rowH) {
				int idx = (int)((mouseY - menuY + screen.deleteModalDropdownScroll) / rowH);
				if (idx >= 0 && idx < screen.deleteModalReplacements.size()) {
					screen.deleteModalReplacement = screen.deleteModalReplacements.get(idx);
				}
				screen.closeDeleteModalDropdown();
				return true;
			}
		}
		if (dropdownActive && mouseX >= dropdownX && mouseX <= dropdownX + dropdownW && mouseY >= dropdownY && mouseY <= dropdownY + dropdownH) {
			if (screen.deleteModalDropdownOpen) {
				screen.closeDeleteModalDropdown();
			} else {
				screen.deleteModalDropdownOpen = true;
				screen.deleteModalDropdownOpenedAtMs = System.currentTimeMillis();
				screen.deleteModalDropdownClosedAtMs = 0L;
				screen.deleteModalDropdownScroll = 0.0;
			}
			return true;
		}
		screen.closeDeleteModalDropdown();
		int buttonY = y + modalH - 42;
		int deleteX = x + 18;
		int deleteW = 146;
		int cancelW = 102;
		int cancelX = x + modalW - 18 - cancelW;
		if (mouseY >= buttonY && mouseY <= buttonY + 28) {
			if (mouseX >= deleteX && mouseX <= deleteX + deleteW) {
				screen.confirmDeleteModal();
				return true;
			}
			if (mouseX >= cancelX && mouseX <= cancelX + cancelW) {
				screen.closeDeleteModal();
				return true;
			}
		}
		return true;
	}

	static boolean handleImportModalClick(PresetLibraryScreen screen, double mouseX, double mouseY, int button) {
		if (button != 0 || !screen.importModalOpen) return true;
		int modalW = screen.importModalW();
		int modalH = screen.importModalH();
		int x = screen.importModalX();
		int y = screen.importModalY();
		int closeX = x + modalW - 27;
		int closeY = y + 16;
		if (mouseX >= closeX - 8 && mouseX <= closeX + 18 && mouseY >= closeY - 8 && mouseY <= closeY + 18) {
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
