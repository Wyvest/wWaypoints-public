package com.wwaypoints.client.screen;

import net.minecraft.client.input.MouseButtonEvent;

import java.util.List;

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
		if (handleSidebarClick(screen, scaled)) {
			return true;
		}
		if (handleTabStripClick(screen, scaled, screen.tabStripRows, SettingsPillGroup.PRIMARY_TAB)) {
			return true;
		}
		return handleTabStripClick(screen, scaled, screen.secondaryTabStripRows, SettingsPillGroup.SECONDARY_TAB);
	}

	private static boolean handleSidebarClick(SettingsScreen screen, MouseButtonEvent scaled) {
		if (!screen.sidebarViewport.contains(screen, scaled.x(), scaled.y())) return false;
		for (int i = 0; i < screen.sidebarRows.size(); i++) {
			SettingsSidebarRow row = screen.sidebarRows.get(i);
			if (screen.sidebarViewport.rowVisible(row) && scaled.x() >= row.x && scaled.x() <= row.x + row.w && scaled.y() >= row.y && scaled.y() <= row.y + row.h) {
				UiDropdown.closeAnyMenu();
				SettingsTemplatesPage.closeContextMenu(screen);
				SettingsKeybindCaptureController.cancel(screen, false);
				screen.pillPressGroup = SettingsPillGroup.SIDEBAR;
				screen.pillPressHoverIdx = i;
				return true;
			}
		}
		return false;
	}

	private static boolean handleTabStripClick(SettingsScreen screen, MouseButtonEvent scaled, List<SettingsTabStripRow> rows, SettingsPillGroup group) {
		for (int i = 0; i < rows.size(); i++) {
			SettingsTabStripRow tab = rows.get(i);
			if (scaled.x() >= tab.x && scaled.x() <= tab.x + tab.w && scaled.y() >= tab.y && scaled.y() <= tab.y + tab.h) {
				UiDropdown.closeAnyMenu();
				SettingsTemplatesPage.closeContextMenu(screen);
				SettingsKeybindCaptureController.cancel(screen, false);
				screen.pillPressGroup = group;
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
		} else if (group == SettingsPillGroup.PRIMARY_TAB && idx >= 0 && idx < screen.tabStripRows.size()) {
			int hit = SettingsNavigationModel.tabStripIndexAt(screen.tabStripRows, scaled.x(), scaled.y());
			if (hit >= 0) {
				SettingsTabStripRow tab = screen.tabStripRows.get(hit);
				if (tab.target == SettingsScreen.Page.IMPORT) {
					boolean changed = screen.importSubTab != tab.subTab || screen.page != SettingsScreen.Page.IMPORT || screen.isSearchActive();
					screen.importSubTab = tab.subTab;
					if (changed) {
						SettingsSearchCoordinator.clearAndOpenPage(screen, SettingsScreen.Page.IMPORT);
					}
				} else if (screen.isSearchActive() || screen.page != tab.target) {
					SettingsSearchCoordinator.clearAndOpenPage(screen, tab.target);
				}
			}

			return true;
		} else if (group == SettingsPillGroup.SECONDARY_TAB && idx >= 0 && idx < screen.secondaryTabStripRows.size()) {
			int hit = SettingsNavigationModel.tabStripIndexAt(screen.secondaryTabStripRows, scaled.x(), scaled.y());
			if (hit >= 0) {
				SettingsTabStripRow tab = screen.secondaryTabStripRows.get(hit);
				if (screen.isSearchActive() || screen.page != tab.target) {
					SettingsSearchCoordinator.clearAndOpenPage(screen, tab.target);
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
		} else if (screen.pillPressGroup == SettingsPillGroup.PRIMARY_TAB) {
			hit = SettingsNavigationModel.tabStripIndexAt(screen.tabStripRows, scaled.x(), scaled.y());
		} else if (screen.pillPressGroup == SettingsPillGroup.SECONDARY_TAB) {
			hit = SettingsNavigationModel.tabStripIndexAt(screen.secondaryTabStripRows, scaled.x(), scaled.y());
		}

		if (hit >= 0) {
			screen.pillPressHoverIdx = hit;
		}

		return true;
	}
}







