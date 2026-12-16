package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.UiScale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

final class SettingsContentRows {
	private SettingsContentRows() {
	}

	static void captureContentBaseY(SettingsScreen screen) {
		SettingsContentLayout.captureBaseY(screen.children(), screen.fixedWidgets, screen.contentBaseY, screen.contentBaseActive, screen.contentTop);
	}

	static void setContentWidgetActive(SettingsScreen screen, AbstractWidget widget, boolean active) {
		SettingsContentLayout.setWidgetActive(widget, active, screen.contentBaseActive);
	}

	static void bindContentWidgetActive(SettingsScreen screen, AbstractWidget widget, BooleanSupplier activeSupplier) {
		if (screen == null || widget == null || activeSupplier == null) {
			return;
		}
		screen.dynamicActiveBindings.add(new DynamicActiveBinding(widget, activeSupplier));
		boolean active = activeSupplier.getAsBoolean();
		widget.active = WidgetVisibility.get(widget) && active;
		if (screen.contentBaseActive.containsKey(widget)) {
			screen.contentBaseActive.put(widget, active);
		}
	}

	static void updateDynamicContentActive(SettingsScreen screen) {
		if (screen == null || screen.dynamicActiveBindings.isEmpty()) {
			return;
		}
		for (DynamicActiveBinding binding : screen.dynamicActiveBindings) {
			if (binding == null || binding.widget == null) {
				continue;
			}
			boolean active = binding.active();
			if (screen.contentBaseActive.containsKey(binding.widget)) {
				screen.contentBaseActive.put(binding.widget, active);
			}
			binding.widget.active = WidgetVisibility.get(binding.widget) && active;
		}
	}

	static void recomputeContentScrollBounds(SettingsScreen screen) {
		screen.contentMaxScroll = SettingsContentLayout.contentMaxScroll(
			screen.contentBaseY, screen.rowTexts, screen.headers, screen.contentTop, screen.contentBottom, row -> row.boxHeight
		);
		screen.contentScroll = UiListViewport.clampPixelScroll(screen.contentScroll, screen.contentMaxScroll);
	}

	static void scrollTo(SettingsScreen screen, int scroll) {
		screen.contentScroll = UiListViewport.clampPixelScroll(scroll, screen.contentMaxScroll);
		applyContentScroll(screen);
	}

	static void applyContentScroll(SettingsScreen screen) {
		SettingsContentLayout.applyContentScroll(
			screen.contentBaseY,
			screen.contentBaseActive,
			screen.stylistLeftScrollBaseYByWidget,
			screen.isSearchActive(),
			screen.page,
			screen.contentScroll,
			screen.contentTop,
			screen.contentBottom
		);
	}

	static int addHeader(SettingsScreen screen, int y, String text) {
		screen.currentSectionHeader = text;
		if (screen.searchIndexingMode) {
			screen.searchIndexSection = text;
		}

		if (screen.searchFilterMode) {
			screen.pendingSearchSectionHeader = text;
			return y;
		}
		screen.headers.add(new SettingsHeader(y, text, null, UiTheme.ACCENT));
		return y + headerBodyOffset(screen);
	}

	static int addHeaderLink(SettingsScreen screen, int y, String text, SettingsScreen.Page targetPage) {
		screen.currentSectionHeader = text;
		if (screen.searchIndexingMode) {
			screen.searchIndexSection = text;
		}

		if (screen.searchFilterMode) {
			screen.pendingSearchSectionHeader = text;
			return y;
		}
		screen.headers.add(new SettingsHeader(y, text, targetPage, UiTheme.ACCENT));
		return y + headerBodyOffset(screen);
	}

	private static int headerBodyOffset(SettingsScreen screen) {
		return !screen.detachedStylistActive() && SettingsShellRenderer.pageUsesCards(screen.page, screen.isSearchActive())
			? SettingsShellRenderer.SECTION_BODY_OFFSET : 16;
	}

	static int addSectionSpacer(SettingsScreen screen, int y, int gap) {
		return screen != null && screen.searchFilterMode ? y : y + Math.max(0, gap);
	}

	static int controlWidthForRows(SettingsScreen screen) {
		return SettingsContentLayout.controlWidthForRows(screen.panelWidth);
	}

	static int preferredControlWidth(SettingsScreen screen, AbstractWidget control, int fallback) {
		return SettingsContentLayout.preferredControlWidth(screen.screenFont(), control, fallback);
	}

	static int addSettingRow(SettingsScreen screen, int y, int rowH, int rowGap, String label, String description, AbstractWidget control) {
		return addSettingRow(screen, y, rowH, rowGap, label, description, control, null);
	}

	static int addSettingRow(SettingsScreen screen, int y, int rowH, int rowGap, String label, String description, AbstractWidget control, Runnable labelAction) {
		return SettingsRowControls.addSettingRow(screen, y, rowH, rowGap, label, description, control, labelAction);
	}

	static int addKeybindRow(SettingsScreen screen, int y, int rowH, int rowGap, String label, String description, KeyMapping mapping) {
		return addKeybindRow(screen, y, rowH, rowGap, label, description, mapping, null);
	}

	static int addKeybindRow(SettingsScreen screen, int y, int rowH, int rowGap, String label, String description, KeyMapping mapping, Runnable labelAction) {
		return SettingsRowControls.addKeybindRow(screen, y, rowH, rowGap, label, description, mapping, labelAction);
	}

	static int addStyledKeybindRow(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		Component labelComponent,
		Component descriptionComponent,
		KeyMapping mapping
	) {
		return SettingsRowControls.addStyledKeybindRow(screen, y, rowH, rowGap, label, description, labelComponent, descriptionComponent, mapping);
	}

	static int addToggleRow(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		boolean enabled
	) {
		return SettingsRowControls.addToggleRow(screen, y, rowH, rowGap, label, description, getter, setter, enabled);
	}

	static int addToggleRow(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		BooleanSupplier enabledSupplier
	) {
		return SettingsRowControls.addToggleRow(screen, y, rowH, rowGap, label, description, getter, setter, enabledSupplier);
	}

	static int addToggleRowWithButton(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		boolean enabled,
		String buttonLabel,
		Runnable buttonAction
	) {
		return SettingsRowControls.addToggleRowWithButton(screen, y, rowH, rowGap, label, description, getter, setter, enabled, buttonLabel, buttonAction);
	}

	static int addToggleRowWithButton(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		BooleanSupplier enabledSupplier,
		String buttonLabel,
		Runnable buttonAction
	) {
		return SettingsRowControls.addToggleRowWithButton(screen, y, rowH, rowGap, label, description, getter, setter, enabledSupplier, buttonLabel, buttonAction);
	}

	static int addToggleRowWithKeybindButton(
		SettingsScreen screen, int y, int rowH, int rowGap, String label, String description, BooleanSupplier getter, Consumer<Boolean> setter, boolean enabled, KeyMapping mapping
	) {
		return SettingsRowControls.addToggleRowWithKeybindButton(screen, y, rowH, rowGap, label, description, getter, setter, enabled, mapping);
	}


	static int addToggleRowWithKeybindButton(
		SettingsScreen screen, int y, int rowH, int rowGap, String label, String description, BooleanSupplier getter, Consumer<Boolean> setter, BooleanSupplier enabled, KeyMapping mapping
	) {
		return SettingsRowControls.addToggleRowWithKeybindButton(screen, y, rowH, rowGap, label, description, getter, setter, enabled, mapping);
	}

	static int addRowText(SettingsScreen screen, int y, String label, String description, int x, int w, int rowH) {
		return addRowText(screen, y, label, description, x, w, UiTheme.TEXT, UiTheme.TEXT_SUBTLE, rowH, null);
	}

	static int addRowText(SettingsScreen screen, int y, String label, String description, int x, int w, int labelColor, int descColor, int rowH) {
		return addRowText(screen, y, label, description, x, w, labelColor, descColor, rowH, null);
	}

	static int addRowText(SettingsScreen screen, int y, String label, String description, int x, int w, int rowH, Runnable action) {
		return addRowText(screen, y, label, description, x, w, UiTheme.TEXT, UiTheme.TEXT_SUBTLE, rowH, action);
	}

	static int addRowText(SettingsScreen screen, int y, String label, String description, int x, int w, int labelColor, int descColor, int rowH, Runnable action) {
		return addRowText(screen, y, label, description, x, w, labelColor, descColor, rowH, action, null);
	}

	static int addRowText(
		SettingsScreen screen,
		int y,
		String label,
		String description,
		int x,
		int w,
		int labelColor,
		int descColor,
		int rowH,
		Runnable action,
		BooleanSupplier enabledSupplier
	) {
		return SettingsRowTextModel.add(
			screen.rowTexts,
			screen.screenFont(),
			screen.searchFilterMode,
			screen.searchRowTextAllowed,
			screen::currentSearchMetaLine,
			screen::recordSearchEntry,
			y,
			label,
			description,
			x,
			w,
			labelColor,
			descColor,
			rowH,
			action,
			enabledSupplier
		);
	}

	static int addStyledRowText(
		SettingsScreen screen,
		int y,
		String label,
		String description,
		Component labelComponent,
		Component descriptionComponent,
		int x,
		int w,
		int rowH
	) {
		return SettingsRowTextModel.addStyled(
			screen.rowTexts,
			screen.screenFont(),
			screen.searchFilterMode,
			screen.searchRowTextAllowed,
			screen::currentSearchMetaLine,
			screen::recordSearchEntry,
			y,
			label,
			description,
			labelComponent,
			descriptionComponent,
			x,
			w,
			UiTheme.TEXT,
			UiTheme.TEXT_SUBTLE,
			rowH,
			null
		);
	}

	static void addRowText(SettingsScreen screen, int y, String label, String description, int x, int w) {
		addRowText(screen, y, label, description, x, w, 20);
	}

	static void addRowText(SettingsScreen screen, int y, String label, String description, int x, int w, int labelColor, int descColor) {
		addRowText(screen, y, label, description, x, w, labelColor, descColor, 20);
	}

	static int addStylistRowText(SettingsScreen screen, int y, String label, String description, int x, int w, int rowH) {
		return SettingsRowTextModel.add(
			screen.stylistRowTexts,
			screen.screenFont(),
			screen.searchFilterMode,
			screen.searchRowTextAllowed,
			screen::currentSearchMetaLine,
			screen::recordSearchEntry,
			y,
			label,
			description,
			x,
			w,
			UiTheme.TEXT,
			UiTheme.TEXT_SUBTLE,
			rowH,
			null
		);
	}

	static void addStylistRowText(SettingsScreen screen, int y, String label, String description, int x, int w) {
		addStylistRowText(screen, y, label, description, x, w, 20);
	}

	static void renderRowTextsWrapped(SettingsScreen screen, GuiGraphics guiGraphics) {
		SettingsRowTextRenderer.renderWrapped(
			guiGraphics,
			screen.screenFont(),
			screen.rowTexts,
			screen.contentScroll,
			screen.contentTop,
			screen.contentBottom,
			false,
			screen.resultCardX(),
			screen.resultCardW(),
			row -> SettingsSearchInteractionCoordinator.findSearchJumpTargetForRow(screen, row)
		);
	}

	static boolean runWithScrollableWidgetsDisabledIfOutside(SettingsScreen screen, double mouseY, BooleanSupplier action) {
		return SettingsContentLayout.runWithScrollableWidgetsDisabledIfOutside(screen.contentBaseY.keySet(), mouseY, screen.contentTop, screen.contentBottom, action);
	}
}
