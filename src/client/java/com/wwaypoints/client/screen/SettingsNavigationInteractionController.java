package com.wwaypoints.client.screen;

import net.minecraft.client.input.MouseButtonEvent;



final class SettingsNavigationInteractionController {
	private SettingsNavigationInteractionController() {
	}

	static boolean handleNavigationClick(SettingsScreen screen, MouseButtonEvent scaled) {
		if (scaled.button() != 0) {
			return false;
		}
		RowActionTarget rowActionTarget = SettingsSearchInteractionCoordinator.findRowActionTargetAt(screen, (int)scaled.x(), (int)scaled.y());
		if (rowActionTarget != null && rowActionTarget.action() != null) {
			SettingsKeybindCaptureController.cancel(screen, false);
			rowActionTarget.action().run();
			return true;
		}
		SettingsSearchJumpTarget searchTarget = SettingsSearchInteractionCoordinator.findSearchJumpTargetAt(screen, (int)scaled.x(), (int)scaled.y());
		if (searchTarget != null) {
			SettingsKeybindCaptureController.cancel(screen, false);
			SettingsSearchCoordinator.openResult(screen, new SettingsSearchEntry(searchTarget.page(), searchTarget.section(), searchTarget.label(), "", 0));
			return true;
		}
		SettingsHeader headerLink = SettingsSearchInteractionCoordinator.findClickableHeaderAt(screen, (int)scaled.x(), (int)scaled.y());
		if (headerLink != null && headerLink.targetPage() != null) {
			SettingsKeybindCaptureController.cancel(screen, false);
			SettingsSearchCoordinator.clearAndOpenPage(screen, headerLink.targetPage());
			return true;
		}
		return handleSidebarClick(screen, scaled);
	}

	private static boolean handleSidebarClick(SettingsScreen screen, MouseButtonEvent scaled) {
		if (!screen.sidebarViewport.contains(screen, scaled.x(), scaled.y())) return false;
		for (int i = 0; i < screen.sidebarRows.size(); i++) {
			SettingsSidebarRow row = screen.sidebarRows.get(i);
			if (screen.sidebarViewport.rowVisible(row) && scaled.x() >= row.x && scaled.x() <= row.x + row.w && scaled.y() >= row.y && scaled.y() <= row.y + row.h) {
				UiDropdown.closeAnyMenu();
				SettingsKeybindCaptureController.cancel(screen, false);
				screen.pillPressGroup = SettingsPillGroup.SIDEBAR;
				screen.pillPressHoverIdx = i;
				return true;
			}
		}
		return false;
	}

	static boolean handlePillRelease(SettingsScreen screen, MouseButtonEvent scaled) {
		if (scaled.button() != 0 || screen.pillPressGroup == SettingsPillGroup.NONE) {
			return false;
		}
		SettingsPillGroup group = screen.pillPressGroup;
		int idx = screen.pillPressHoverIdx;
		screen.pillPressGroup = SettingsPillGroup.NONE;
		screen.pillPressHoverIdx = -1;
		if (group == SettingsPillGroup.SIDEBAR && idx >= 0 && idx < screen.sidebarRows.size()) {
			int hit = SettingsNavigationModel.sidebarIndexAt(screen.sidebarRows, scaled.x(), scaled.y());
			if (hit >= 0 && screen.sidebarViewport.contains(screen, scaled.x(), scaled.y())) {
				SettingsSidebarRow row = screen.sidebarRows.get(hit);
				if (!screen.sidebarViewport.rowVisible(row)) return true;
				if (row.extension != null) {
					SettingsExtensions.open(screen, row.extension);
					return true;
				}
				if (screen.isSearchActive()
					|| SettingsExtensions.active(screen) != null
					|| SettingsNavigationModel.sidebarOf(screen.page) != row.page
					|| (row.page == SettingsScreen.Page.IMPORT && screen.importSubTab != row.subTab)
					|| (row.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && screen.forceComposerStylist)) {
					if (row.page == SettingsScreen.Page.IMPORT) {
						screen.importSubTab = row.subTab;
					}

					SettingsScreen.Page target = row.page;


					SettingsSearchCoordinator.clearAndOpenPage(screen, target);
				}
			}

			return true;
		} else {
			return true;
		}
	}

	static boolean handlePillDrag(SettingsScreen screen, MouseButtonEvent scaled) {
		if (scaled.button() != 0 || screen.pillPressGroup == SettingsPillGroup.NONE) {
			return false;
		}
		int hit = -1;
		if (screen.pillPressGroup == SettingsPillGroup.SIDEBAR) {
			hit = SettingsNavigationModel.sidebarIndexAt(screen.sidebarRows, scaled.x(), scaled.y());
		}

		if (hit >= 0) {
			screen.pillPressHoverIdx = hit;
		}

		return true;
	}
}







