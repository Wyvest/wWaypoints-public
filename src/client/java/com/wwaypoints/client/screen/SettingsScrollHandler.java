package com.wwaypoints.client.screen;

import net.minecraft.util.Mth;

interface SettingsScrollFallback {
	boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY);
}

final class SettingsScrollHandler {
	private SettingsScrollHandler() {
	}

	static boolean mouseScrolled(
		SettingsScreen screen,
		double mouseX,
		double mouseY,
		double deltaX,
		double deltaY,
		SettingsScrollFallback fallback
	) {
		double mx = SettingsScaleAnimation.scaledMouseX(screen, mouseX);
		double my = SettingsScaleAnimation.scaledMouseY(screen, mouseY);
		if (UiDropdown.handleGlobalScroll(mx, my, deltaY)) {
			return true;
		} else if (PresetLibraryDropdownInput.capturesPointer(screen.embeddedPresetLibrary)) {
            //? if >=1.20.2 {
            return screen.embeddedPresetLibrary.mouseScrolled(mx, my, deltaX, deltaY);
            //?} else {
            /*return screen.embeddedPresetLibrary.mouseScrolled(mx, my, deltaY);
            *///?}
        } else if (screen.sidebarViewport.contains(screen, mx, my)) {
            screen.sidebarViewport.scroll(screen, deltaY); return true;
        } else if (screen.embeddedPresetLibraryHit(mx, my)) {
			//? if >=1.20.2 {
			return screen.embeddedPresetLibrary.mouseScrolled(mx, my, deltaX, deltaY);
			//?} else {
			/*return screen.embeddedPresetLibrary.mouseScrolled(mx, my, deltaY);
			*///?}
		} else if (!screen.isSearchActive()
			&& screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
			&& UiInputUtil.isCtrlDown()
			&& screen.composerCanvasInnerContains(mx, my)) {
			float factor = (float)Math.pow(1.06, deltaY);
			screen.composerCanvasZoom = Mth.clamp(screen.composerCanvasZoom * factor, 0.25F, 4.0F);
			return true;
		} else if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && screen.isMouseOverStylistLeftPanel(mx, my)) {
			int viewportH = screen.stylistLeftScrollBottom - screen.stylistLeftScrollTop;
			int contentH = Math.max(0, screen.stylistLeftScrollContentBottom - screen.stylistLeftScrollTop);
			double maxScroll = Math.max(0.0, (double)(contentH - viewportH));
			screen.stylistLeftScroll = UiListViewport.scrollPixelsByWheel(screen.stylistLeftScroll, deltaY, 12.0, maxScroll);
			screen.updateStylistLeftScrollPositions();
			return true;
		} else if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && screen.isMouseOverComposerPropsPanel(mx, my)) {
			int viewportH = Math.max(1, screen.composerPropsScrollBottom - screen.composerPropsScrollTop);
			int contentH = Math.max(0, screen.composerPropsScrollContentBottom - screen.composerPropsScrollTop);
			double maxScroll = Math.max(0.0, (double)(contentH - viewportH));
			screen.composerPropsScroll = UiListViewport.scrollPixelsByWheel(screen.composerPropsScroll, deltaY, 14.0, maxScroll);
			screen.updateComposerPropsScrollPositions();
			return true;
		} else {
			if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.TEMPLATES) {
				boolean overTemplatesContent = mx >= screen.panelLeft && mx <= screen.panelRight && my >= screen.contentTop && my <= screen.contentBottom;
				if (overTemplatesContent) {
					SettingsTemplatesPage.closeContextMenu(screen);
					if (screen.templates.size() > screen.templatesVisibleRows) {
						screen.templatesScrollRow = UiListViewport.scrollRowByWheel(screen.templatesScrollRow, deltaY, screen.templates.size(), screen.templatesVisibleRows);
					}

					return true;
				}
			}

			if (screen.contentMaxScroll > 0) {
				int step = 12;
				screen.contentScroll = UiListViewport.clampPixelScroll(screen.contentScroll - (int)Math.round(deltaY * step), screen.contentMaxScroll);
				SettingsContentRows.applyContentScroll(screen);
				return true;
			} else {
				return fallback.mouseScrolled(mx, my, deltaX, deltaY);
			}
		}
	}
}







