package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

final class SettingsNavigationRenderCoordinator {
	private SettingsNavigationRenderCoordinator() {
	}

	static void renderSettingsNavigation(SettingsScreen screen, GuiGraphics guiGraphics, int mx, int my) {
		tickPillIndicators(screen);
		SettingsScreen.Page activeSidebar = SettingsNavigationModel.sidebarOf(screen.page);
		SettingsExtensions.Entry activeExtension = SettingsExtensions.active(screen);
		int sidebarTargetIdx = -1;
		if (screen.pillPressGroup == SettingsPillGroup.SIDEBAR && screen.pillPressHoverIdx >= 0 && screen.pillPressHoverIdx < screen.sidebarRows.size()) {
			sidebarTargetIdx = screen.pillPressHoverIdx;
		} else if (!screen.isSearchActive()) {
			for (int i = 0; i < screen.sidebarRows.size(); i++) {
				SettingsSidebarRow row = screen.sidebarRows.get(i);
				if (activeExtension != null && row.extension != null && row.extension.id().equals(activeExtension.id())) {
					sidebarTargetIdx = i;
					break;
				}
				if (activeExtension == null && row.page != null && row.page == activeSidebar
					&& (row.page != SettingsScreen.Page.IMPORT || row.subTab == screen.importSubTab)) {
					sidebarTargetIdx = i;
					break;
				}
			}
		}
		if (sidebarTargetIdx >= 0 && !screen.sidebarViewport.rowVisible(screen.sidebarRows.get(sidebarTargetIdx))) sidebarTargetIdx = -1;
		screen.sidebarViewport.begin(screen, guiGraphics);
		if (sidebarTargetIdx >= 0) {
			SettingsSidebarRow tr = screen.sidebarRows.get(sidebarTargetIdx);
			screen.sidebarIndicator.setTarget(tr.x + 4, tr.y + 1, tr.x + tr.w - 4, tr.y + tr.h - 1);
		} else {
			screen.sidebarIndicator.reset();
		}
		boolean haveSidebarInd = sidebarTargetIdx >= 0 && screen.sidebarIndicator.initialized;
		if (haveSidebarInd) {
			int ix0 = Math.round(screen.sidebarIndicator.x0);
			int iy0 = Math.round(screen.sidebarIndicator.y0);
			int ix1 = Math.round(screen.sidebarIndicator.x1);
			int iy1 = Math.round(screen.sidebarIndicator.y1);
			UiRenderUtil.fillRounded(guiGraphics, ix0, iy0, ix1, iy1, UiTheme.rowSelectedBg());
			UiRenderUtil.outlineRounded(guiGraphics, ix0, iy0, ix1, iy1, UiTheme.panelBorder());
			guiGraphics.fill(ix0, iy0, ix0 + 2, iy1, UiTheme.rowSelectedStrip());
		}
		SettingsNavigationRenderer.renderSidebarRows(
			guiGraphics,
			screen.screenFont(),
			screen.sidebarRows,
			screen.sidebarIndicator,
			screen.pillPressGroup,
			haveSidebarInd,
			mx,
			my,
			row -> row.label(),
			row -> row.icon(),
			screen.sidebarViewport
		);
		screen.sidebarViewport.end(screen, guiGraphics);
		renderPageHeading(screen, guiGraphics);
		renderTabStrip(screen, guiGraphics, mx, my, screen.tabStripRows, true);
		renderTabStrip(screen, guiGraphics, mx, my, screen.secondaryTabStripRows, false);
		SettingsContentRows.applyContentScroll(screen);
	}

	private static void renderPageHeading(SettingsScreen screen, GuiGraphics graphics) {
		if (screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && screen.forceComposerStylist) return;
		String title = screen.page != null ? SettingsNavigationModel.sidebarLabelFor(screen.page) : "Settings";
		String group = "Settings";
		SettingsExtensions.Entry extension = SettingsExtensions.active(screen);
		for (SettingsSidebarRow row : screen.sidebarRows) {
			if (extension != null ? row.extension == extension : row.page == SettingsNavigationModel.sidebarOf(screen.page)
				&& (row.page != SettingsScreen.Page.IMPORT || row.subTab == screen.importSubTab)) {
				title = row.label(); group = row.group; break;
			}
		}
		if (screen.isSearchActive()) { title = "Search results"; group = "Settings"; }
		var groupText = net.minecraft.network.chat.Component.literal(group + "  /  ");
		var titleText = net.minecraft.network.chat.Component.literal(title).withStyle(net.minecraft.ChatFormatting.BOLD);
		if (UiTheme.followsOneClient()) {
			groupText.withStyle(style -> style.withColor(UiTheme.textMuted() & 0xFFFFFF));
			titleText.withStyle(style -> style.withColor(UiTheme.text() & 0xFFFFFF));
		} else {
			groupText.withStyle(net.minecraft.ChatFormatting.GRAY);
			titleText.withStyle(net.minecraft.ChatFormatting.WHITE);
		}
		graphics.drawString(screen.screenFont(), groupText.append(titleText),
			screen.panelLeft + 14, screen.panelTop + 2, 0xFFE8E9EC, false);
	}

	static void renderTabStrip(SettingsScreen screen, GuiGraphics g, int mx, int my, java.util.List<SettingsTabStripRow> rows, boolean primary) {
		SettingsNavigationRenderer.renderTabStrip(
			g,
			screen.screenFont(),
			mx,
			my,
			rows,
			primary,
			primary ? screen.primaryTabIndicator : screen.secondaryTabIndicator,
			screen.pillPressGroup,
			screen.pillPressHoverIdx,
			row -> SettingsNavigationModel.isTabActive(screen.page, screen.importSubTab, row, primary)
		);
	}

	static void tickPillIndicators(SettingsScreen screen) {
		long now = System.currentTimeMillis();
		long dt = screen.pillLastTickMs == 0L ? 0L : now - screen.pillLastTickMs;
		screen.pillLastTickMs = now;
		screen.sidebarIndicator.tick(dt);
		screen.primaryTabIndicator.tick(dt);
		screen.secondaryTabIndicator.tick(dt);
	}
}







