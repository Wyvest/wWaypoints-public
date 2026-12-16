package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.components.AbstractWidget;

final class SettingsComposerPropsCoordinator {
	private SettingsComposerPropsCoordinator() {
	}

	static String disclosureKey(String kind, String property) {
		return SettingsComposerDisclosureModel.key(kind, property);
	}

	static float disclosureProgress(SettingsScreen screen, String key, boolean expanded) {
		return SettingsComposerDisclosureModel.progress(screen.composerDisclosureStates, key, expanded);
	}

	static void startDisclosureAnimation(SettingsScreen screen, String key, boolean expanded) {
		SettingsComposerDisclosureModel.startAnimation(screen.composerDisclosureStates, key, expanded);
	}

	static boolean updateDisclosureAnimations(SettingsScreen screen) {
		return SettingsComposerDisclosureModel.updateAnimations(
			screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST,
			screen.composerDisclosureStates
		);
	}

	static void beginDisclosureGroup(SettingsScreen screen, String key) {
		screen.composerPropsActiveDisclosureKey = key;
	}

	static int endDisclosureGroup(SettingsScreen screen, String key, int startY, int fullY, boolean expanded) {
		screen.composerPropsActiveDisclosureKey = null;
		SettingsComposerDisclosureModel.EndResult result = SettingsComposerDisclosureModel.endGroup(
			screen.composerDisclosureStates,
			screen.composerDisclosureClips,
			key,
			startY,
			fullY,
			expanded,
			screen.composerPropsScrollContentBottom
		);
		screen.composerPropsScrollContentBottom = result.scrollContentBottom();
		return result.animatedBottom();
	}

	static void addRowText(SettingsScreen screen, int y, String label, String description, int x, int w, int rowH) {
		if (label == null) {
			label = "";
		}
		if (description != null && description.isBlank()) {
			description = null;
		}
		screen.recordSearchEntry(label, description);
		RowText row = new RowText(y, label, description, null, rowH, x, Math.max(0, w), UiTheme.TEXT, UiTheme.TEXT_SUBTLE, null);
		screen.composerPropRowTexts.add(row);
		if (screen.composerPropsActiveDisclosureKey != null) {
			screen.composerPropsDisclosureKeyByRow.put(row, screen.composerPropsActiveDisclosureKey);
		} else {
			screen.composerPropsScrollContentBottom = Math.max(screen.composerPropsScrollContentBottom, y + rowH);
		}
	}

	static void registerScrollWidget(SettingsScreen screen, AbstractWidget widget) {
		if (widget == null) {
			return;
		}
		screen.composerPropsScrollWidgets.add(widget);
		screen.composerPropsScrollBaseYByWidget.put(widget, widget.getY());
		screen.composerPropsScrollDesiredVisible.put(widget, WidgetVisibility.get(widget));
		screen.composerPropsScrollDesiredActive.put(widget, widget.active);
		if (screen.composerPropsActiveDisclosureKey != null) {
			screen.composerPropsDisclosureKeyByWidget.put(widget, screen.composerPropsActiveDisclosureKey);
		} else {
			screen.composerPropsScrollContentBottom = Math.max(screen.composerPropsScrollContentBottom, widget.getY() + widget.getHeight());
		}
		if (!screen.fixedWidgets.contains(widget)) {
			screen.fixedWidgets.add(widget);
		}
	}

	static void updateScrollPositions(SettingsScreen screen) {
		int viewportH = Math.max(1, screen.composerPropsScrollBottom - screen.composerPropsScrollTop);
		int contentH = Math.max(0, screen.composerPropsScrollContentBottom - screen.composerPropsScrollTop);
		double maxScroll = Math.max(0.0, (double)(contentH - viewportH));
		screen.composerPropsScroll = UiListViewport.clampPixelScroll(screen.composerPropsScroll, maxScroll);
		for (AbstractWidget widget : screen.composerPropsScrollWidgets) {
			Integer baseY = screen.composerPropsScrollBaseYByWidget.get(widget);
			if (baseY != null) {
				int yy = (int)Math.round(baseY - screen.composerPropsScroll);
				boolean inViewport = controlFitsViewport(yy, widget.getHeight(), screen.composerPropsScrollTop, screen.composerPropsScrollBottom);
				boolean desiredVisible = screen.composerPropsScrollDesiredVisible.getOrDefault(widget, WidgetVisibility.get(widget));
				boolean desiredActive = screen.composerPropsScrollDesiredActive.getOrDefault(widget, widget.active);
				String disclosureKey = screen.composerPropsDisclosureKeyByWidget.get(widget);
				if (disclosureKey != null) {
					ComposerDisclosureClip clip = screen.composerDisclosureClips.get(disclosureKey);
					if (clip != null) {
						int clipTop = (int)Math.round(clip.startY - screen.composerPropsScroll);
						int clipBottom = (int)Math.round(clip.animatedBottom - screen.composerPropsScroll);
						boolean inDisclosure = clipBottom > clipTop && yy < clipBottom && yy + widget.getHeight() > clipTop;
						boolean interactive = clip.animatedBottom >= clip.fullBottom - 1;
						inViewport = inViewport && inDisclosure;
						desiredActive = desiredActive && interactive;
					}
				}
				widget.setY(yy);
				WidgetVisibility.set(widget, desiredVisible && inViewport);
				widget.active = desiredActive && inViewport;
			}
		}
	}

	static boolean controlFitsViewport(int widgetTop, int widgetHeight, int viewportTop, int viewportBottom) {
		return widgetHeight > 0 && widgetTop >= viewportTop && widgetTop + widgetHeight <= viewportBottom;
	}

	static boolean intersectsViewport(int widgetTop, int widgetHeight, int viewportTop, int viewportBottom) {
		return widgetHeight > 0 && widgetTop + widgetHeight > viewportTop && widgetTop < viewportBottom;
	}
}







