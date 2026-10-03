package com.wwaypoints.client.screen;

final class SettingsInitCoordinator {
	private SettingsInitCoordinator() {
	}

	static void init(SettingsScreen screen) {
		UiDropdown.closeAnyMenu();
		resetInitState(screen);
		computeScaledLayout(screen);
		float ui = SettingsContentLayout.uiScale(screen.width);
		int margin = 8;
		computeFrameLayout(screen, margin);
		int headerHeight = SettingsTopControlsFactory.HEADER_HEIGHT - 6;
		int headerGap = Math.max(4, Math.round(6.0F * ui));
		int btnH = Math.max(14, Math.round(20.0F * ui));
		int rowGap = Math.max(3, Math.round(6.0F * ui));
		screen.contentBottom = screen.panelBottom - 6;
		screen.contentTop = screen.panelTop + 2 + headerHeight + headerGap;
		if (screen.detachedStylistActive()) {
			buildDetachedStylistInit(screen, margin, headerHeight, headerGap, btnH, rowGap);
			return;
		}
		buildSettingsInitContent(screen, headerHeight, headerGap, btnH, rowGap);
		finalizeInitScroll(screen);
	}

	static void resetInitState(SettingsScreen screen) {
		screen.sections.resetLayout();
		if (screen.page == SettingsScreen.Page.DEV && !SettingsDevPage.visible(screen)) {
			screen.page = SettingsScreen.Page.GENERAL;
		}
		if (screen.lastPage == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && screen.lastPage != screen.page && screen.forceComposerStylist) {
			SettingsStylistPreviewColorController.maybeSavePreviewColor(screen, true);
		}
		if (screen.lastPage != screen.page) {
			screen.contentScroll = 0;
			screen.lastPage = screen.page;
			if (screen.page != SettingsScreen.Page.TEMPLATES) {
				SettingsTemplatesPage.closeImportModal(screen);
			}
		}
		screen.clearSettingsWidgets();
		screen.tooltips.clear();
		screen.headers.clear();
		screen.rowTexts.clear();
		screen.stylistRowTexts.clear();
		screen.composerPropRowTexts.clear();
		screen.fixedWidgets.clear();
		screen.keybindButtons.clear();
		screen.contentBaseY.clear();
		screen.contentBaseActive.clear();
		screen.dynamicActiveBindings.clear();
		screen.sidebarRows.clear();
		screen.tabStripRows.clear();
		screen.secondaryTabStripRows.clear();
		screen.contentCards.clear();
		screen.searchState.resetForInit();
		screen.rowActionTargets.clear();
		screen.stylistLeftScrollWidgets.clear();
		screen.stylistLeftScrollBaseYByWidget.clear();
		screen.stylistLeftScrollDesiredVisible.clear();
		screen.stylistLeftScrollDesiredActive.clear();
		screen.composerPropsScrollWidgets.clear();
		screen.composerPropsScrollBaseYByWidget.clear();
		screen.composerPropsScrollDesiredVisible.clear();
		screen.composerPropsScrollDesiredActive.clear();
		screen.composerDisclosureClips.clear();
		screen.composerPropsDisclosureKeyByWidget.clear();
		screen.composerPropsDisclosureKeyByRow.clear();
		screen.composerPropsActiveDisclosureKey = null;
		screen.embeddedPresetLibrary = null;
		screen.embeddedPresetMouseActive = false;
		screen.settingsSearchBox = null;
		screen.jumpHighlightBaseX = -1;
		screen.jumpHighlightBaseY = -1;
	}

	static void computeScaledLayout(SettingsScreen screen) {
		int actualW = SettingsScaleAnimation.actualGuiWidth(screen);
		int actualH = SettingsScaleAnimation.actualGuiHeight(screen);
		boolean actualSizeChanged = screen.lastActualGuiWidth > 0
			&& screen.lastActualGuiHeight > 0
			&& (screen.lastActualGuiWidth != actualW || screen.lastActualGuiHeight != actualH);
		if (actualSizeChanged) {
			SettingsScaleAnimation.reset(screen);
		}
		screen.lastActualGuiWidth = actualW;
		screen.lastActualGuiHeight = actualH;
		SettingsFrameLayout.Scale layout = SettingsFrameLayout.scale(screen.minecraftClient());
		screen.screenScale = layout.screenScale();
		screen.width = layout.width();
		screen.height = layout.height();
		if (screen.prevScreenW != screen.width || screen.prevScreenH != screen.height) {
			screen.sidebarIndicator.reset();
			screen.primaryTabIndicator.reset();
			screen.secondaryTabIndicator.reset();
		}
		screen.prevScreenW = screen.width;
		screen.prevScreenH = screen.height;
	}

	static void computeFrameLayout(SettingsScreen screen, int margin) {
		SettingsFrameLayout.Frame layout = SettingsFrameLayout.frame(SettingsScreen.windowedMode, screen.width, screen.height, margin);
		screen.frameLeft = layout.frameLeft();
		screen.frameTop = layout.frameTop();
		screen.frameRight = layout.frameRight();
		screen.frameBottom = layout.frameBottom();
		screen.panelTop = layout.panelTop();
		screen.panelBottom = layout.panelBottom();
		screen.sidebarLeft = layout.sidebarLeft();
		screen.sidebarRight = layout.sidebarRight();
		screen.sidebarWidth = layout.sidebarWidth();
		screen.panelLeft = layout.panelLeft();
		screen.panelRight = layout.panelRight();
		screen.panelWidth = layout.panelWidth();
	}

	static void buildDetachedStylistInit(SettingsScreen screen, int margin, int headerHeight, int headerGap, int btnH, int rowGap) {
		screen.panelLeft = screen.frameLeft + margin;
		screen.panelRight = Math.max(screen.panelLeft + 1, screen.frameRight - margin);
		screen.panelWidth = Math.max(1, screen.panelRight - screen.panelLeft);
		screen.sidebarLeft = screen.frameLeft + margin;
		screen.sidebarRight = screen.sidebarLeft;
		screen.sidebarWidth = 0;
		screen.contentBottom = screen.panelBottom - 6;
		screen.contentTop = screen.panelTop + 2 + headerHeight + headerGap;
		screen.prepareDetachedStylistConfig();
		screen.buildLabelComposerPage(screen.contentTop, btnH, rowGap);
		addDetachedStylistCloseButton(screen);
		SettingsContentRows.captureContentBaseY(screen);
		screen.contentScroll = 0;
		screen.contentMaxScroll = 0;
		SettingsContentRows.applyContentScroll(screen);
	}

	static void addDetachedStylistCloseButton(SettingsScreen screen) {
		UiTextureButton closeBtn = SettingsTopControlsFactory.detachedCloseButton(screen.frameRight, screen.frameTop,
			SettingsTopControlsFactory::closeIcon, screen::closeScreen);
		screen.addSettingsWidget(closeBtn);
		screen.putTip(closeBtn, "Close label editor");
		screen.fixedWidgets.add(closeBtn);
	}

	static void buildSettingsInitContent(SettingsScreen screen, int headerHeight, int headerGap, int btnH, int rowGap) {
		screen.searchState.entries().addAll(SettingsSearchCoordinator.buildIndexSnapshot(screen, screen.contentTop, btnH, rowGap));
		if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && !SettingsPageRouter.showingEmbeddedPresetLibrary(screen)) {
			screen.syncActiveLabelPresetIntoConfig();
		}
		addSettingsSearchBox(screen);
		buildSidebarRows(screen, headerHeight, headerGap);
		if (SettingsExtensions.active(screen) != null && !screen.isSearchActive()) {
			screen.tabStripRows.clear();
			screen.secondaryTabStripRows.clear();
		} else {
			screen.contentTop = SettingsNavigationModel.layoutTabStrips(
				screen.tabStripRows,
				screen.secondaryTabStripRows,
				screen.page,
				screen.isSearchActive(),
				screen.contentTop,
				screen.panelLeft,
				screen.panelRight
			);
		}
		SettingsPageRouter.buildContent(screen, screen.contentTop, btnH, rowGap);
		SettingsShellRenderer.buildCards(
			screen.contentCards,
			SettingsShellRenderer.pageUsesCards(screen.page, screen.isSearchActive()),
			screen.headers,
			screen.contentBaseY,
			screen.rowTexts,
			screen.contentTop
		);
		addTopButtons(screen);
		if (screen.isSearchActive() && screen.settingsSearchBox != null) {
			screen.settingsSearchBox.setFocused(true);
			screen.settingsSearchBox.setCursorPosition(screen.settingsSearchBox.getValue().length());
			screen.settingsSearchBox.setHighlightPos(screen.settingsSearchBox.getCursorPosition());
		}
	}

	static void addSettingsSearchBox(SettingsScreen screen) {
		screen.settingsSearchBox = SettingsSearchBoxFactory.create(
			screen.screenFont(),
			screen.panelLeft,
			screen.panelTop,
			screen.panelWidth,
			screen.searchState.query(),
			screen::onSearchQueryChanged
		);
		screen.addSettingsWidget(screen.settingsSearchBox);
		screen.fixedWidgets.add(screen.settingsSearchBox);
	}

	static void buildSidebarRows(SettingsScreen screen, int headerHeight, int headerGap) {
		SettingsNavigationModel.buildSidebarRows(
			screen.sidebarRows,
			screen.panelTop,
			screen.sidebarLeft,
			screen.sidebarWidth,
			headerHeight,
			headerGap,
			SettingsContentLayout.uiScale(screen.width),
			SettingsDevPage.visible(screen)
		);
	}

	static void addTopButtons(SettingsScreen screen) {
		SettingsTopControlsFactory.TopButtons buttons = SettingsTopControlsFactory.topButtons(
			screen.frameRight,
			screen.frameTop,
			SettingsScreen.windowedMode,
			SettingsExtensions.active(screen) != null ? null : screen.page,
			SettingsTopControlsFactory::closeIcon,
			() -> SettingsTopControlsFactory.expandIcon(SettingsScreen.windowedMode),
			() -> ComposerResetButton.RESET_ICON,
			screen::closeScreen,
			screen::toggleWindowedMode,
			screen::resetCurrentPageToDefaults
		);
		screen.addSettingsWidget(buttons.closeButton());
		screen.putTip(buttons.closeButton(), buttons.closeTip());
		screen.fixedWidgets.add(buttons.closeButton());
		screen.addSettingsWidget(buttons.expandButton());
		screen.putTip(buttons.expandButton(), buttons.expandTip());
		screen.expandButton = buttons.expandButton();
		screen.fixedWidgets.add(buttons.expandButton());
		screen.addSettingsWidget(buttons.resetPageButton());
		screen.putTip(buttons.resetPageButton(), buttons.resetTip());
		screen.fixedWidgets.add(buttons.resetPageButton());
	}

	static void finalizeInitScroll(SettingsScreen screen) {
		SettingsContentRows.captureContentBaseY(screen);
		SettingsContentRows.recomputeContentScrollBounds(screen);
		if (!screen.isSearchActive() && screen.jumpHighlightUntilMs > System.currentTimeMillis() && screen.jumpHighlightBaseY >= 0) {
			screen.contentScroll = UiListViewport.clampPixelScroll(screen.jumpHighlightBaseY - screen.contentTop - 12, screen.contentMaxScroll);
		}

		if (!screen.isSearchActive() && (screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST || screen.page == SettingsScreen.Page.TEMPLATES)) {
			screen.contentScroll = 0;
			screen.contentMaxScroll = 0;
		}

		SettingsContentRows.applyContentScroll(screen);
		screen.sections.capture(screen);
	}
}







