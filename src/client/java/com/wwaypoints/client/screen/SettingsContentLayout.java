package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Collection;
import java.util.function.BooleanSupplier;
import java.util.function.ToIntFunction;

final class SettingsContentLayout {
	private SettingsContentLayout() {
	}

	static void captureBaseY(
		Iterable<? extends GuiEventListener> children,
		Collection<AbstractWidget> fixedWidgets,
		Map<AbstractWidget, Integer> contentBaseY,
		Map<AbstractWidget, Boolean> contentBaseActive,
		int contentTop
	) {
		contentBaseY.clear();
		contentBaseActive.clear();
		for (GuiEventListener child : children) {
			if (child instanceof AbstractWidget widget) {
				int y = widget.getY();
				if (y >= contentTop && !fixedWidgets.contains(widget)) {
					contentBaseY.put(widget, y);
					contentBaseActive.put(widget, widget.active);
				}
			}
		}
	}

	static void setWidgetActive(AbstractWidget widget, boolean active, Map<AbstractWidget, Boolean> contentBaseActive) {
		if (widget == null) {
			return;
		}
		widget.active = active;
		if (contentBaseActive.containsKey(widget)) {
			contentBaseActive.put(widget, active);
		}
	}

	static int contentMaxScroll(
		Map<AbstractWidget, Integer> contentBaseY,
		List<RowText> rowTexts,
		List<SettingsHeader> headers,
		int contentTop,
		int contentBottom,
		ToIntFunction<RowText> rowTextHeight
	) {
		int viewH = Math.max(1, contentBottom - contentTop);
		int maxY = contentTop;
		for (Map.Entry<AbstractWidget, Integer> entry : contentBaseY.entrySet()) {
			AbstractWidget widget = entry.getKey();
			int by = entry.getValue();
			maxY = Math.max(maxY, by + widget.getHeight());
		}
		for (RowText row : rowTexts) {
			int rowBottom = row.y + rowTextHeight.applyAsInt(row);
			maxY = Math.max(maxY, rowBottom);
		}
		for (SettingsHeader header : headers) {
			maxY = Math.max(maxY, header.y + 9 + 2);
		}
		int contentH = Math.max(0, maxY - contentTop);
		return Math.max(0, contentH - viewH + 8);
	}

	static int currentBuiltBottom(
		int floorY,
		List<RowText> rowTexts,
		List<SettingsHeader> headers,
		Iterable<? extends GuiEventListener> children,
		Collection<AbstractWidget> fixedWidgets,
		ToIntFunction<RowText> rowTextHeight
	) {
		int maxY = floorY;
		for (RowText row : rowTexts) {
			maxY = Math.max(maxY, row.y + rowTextHeight.applyAsInt(row));
		}
		for (SettingsHeader header : headers) {
			maxY = Math.max(maxY, header.y + 9 + 2);
		}
		for (GuiEventListener child : children) {
			if (child instanceof AbstractWidget widget && !fixedWidgets.contains(widget)) {
				maxY = Math.max(maxY, widget.getY() + widget.getHeight());
			}
		}
		return maxY;
	}

	static void applyContentScroll(
		Map<AbstractWidget, Integer> contentBaseY,
		Map<AbstractWidget, Boolean> contentBaseActive,
		Map<AbstractWidget, Integer> stylistLeftScrollBaseYByWidget,
		boolean searchActive,
		SettingsScreen.Page page,
		int contentScroll,
		int contentTop,
		int contentBottom
	) {
		for (Map.Entry<AbstractWidget, Integer> entry : contentBaseY.entrySet()) {
			AbstractWidget widget = entry.getKey();
			if (searchActive || page != SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST || !stylistLeftScrollBaseYByWidget.containsKey(widget)) {
				int by = entry.getValue();
				int ny = by - contentScroll;
				widget.setY(ny);
				boolean visible = ny + widget.getHeight() >= contentTop && ny <= contentBottom;
				widget.visible = visible;
				boolean baseActive = contentBaseActive.getOrDefault(widget, Boolean.TRUE);
				widget.active = visible && baseActive;
			}
		}
	}

	static SettingsHeader clickableHeaderAt(
		List<SettingsHeader> headers,
		Font font,
		int mouseX,
		int mouseY,
		int contentScroll,
		int contentTop,
		int contentBottom,
		int panelLeft
	) {
		if (headers == null || headers.isEmpty() || font == null) {
			return null;
		}
		for (SettingsHeader header : headers) {
			if (header.targetPage() != null) {
				int yy = header.y - contentScroll;
				if (yy >= contentTop && yy <= contentBottom) {
					int x = panelLeft + 14;
					int w = font.width(header.text());
					int h = 9;
					if (mouseX >= x && mouseX <= x + w && mouseY >= yy && mouseY <= yy + h) {
						return header;
					}
				}
			}
		}

		return null;
	}

	static RowActionTarget rowActionTargetAt(
		List<RowActionTarget> targets,
		int mouseX,
		int mouseY,
		int contentScroll,
		int contentTop,
		int contentBottom
	) {
		if (targets == null || targets.isEmpty()) {
			return null;
		}
		for (RowActionTarget target : targets) {
			int yy = target.y() - contentScroll;
			if (yy + target.h() >= contentTop
				&& yy <= contentBottom
				&& mouseX >= target.x()
				&& mouseX <= target.x() + target.w()
				&& mouseY >= yy
				&& mouseY <= yy + target.h()) {
				return target;
			}
		}

		return null;
	}

	static int preferredSearchControlWidth(Font font, AbstractWidget control, int fallback, boolean searchFilterMode) {
		if (!searchFilterMode || control == null) {
			return fallback;
		}
		String className = control.getClass().getSimpleName();
		if (control instanceof AbstractSliderButton) {
			return Math.min(320, Math.max(240, fallback));
		}
		if (className != null && className.toLowerCase(java.util.Locale.ROOT).contains("dropdown")) {
			return Math.min(320, Math.max(240, fallback));
		}
		if (control instanceof UiButton button) {
			int textW = font != null ? font.width(button.getMessage()) : 80;
			return Math.min(220, Math.max(132, textW + 34));
		}
		return Math.min(220, Math.max(164, fallback));
	}

	static int controlWidthForRows(int panelWidth) {
		int innerW = Math.max(1, panelWidth - 28);
		return Math.min(260, Math.max(160, (int)Math.round(innerW * 0.34)));
	}

	static RowLayout rowLayout(
		boolean searchFilterMode,
		int panelLeft,
		int panelRight,
		int panelWidth,
		int controlWidth,
		boolean allowStack
	) {
		int pad = searchFilterMode ? 40 : 14;
		int innerX = panelLeft + pad;
		int innerW = Math.max(1, panelWidth - pad * 2);
		int gap = searchFilterMode ? 18 : 12;
		boolean stackControl = allowStack && !searchFilterMode && innerW < controlWidth + gap + 160;
		int resolvedControlW = controlWidth;
		int controlX;
		int labelW;
		if (searchFilterMode) {
			controlX = panelRight - pad - resolvedControlW;
			labelW = Math.max(160, controlX - innerX - gap);
		} else {
			labelW = Math.min(380, Math.max(200, innerW - controlWidth - gap));
			controlX = innerX + labelW + gap;
		}
		if (controlX + controlWidth > panelRight - pad) {
			controlX = panelRight - pad - controlWidth;
			labelW = Math.max(0, controlX - innerX - gap);
		}
		if (stackControl) {
			labelW = innerW;
			resolvedControlW = Math.min(controlWidth, innerW);
			controlX = innerX;
		}
		return new RowLayout(pad, innerX, innerW, gap, labelW, controlX, resolvedControlW, stackControl);
	}

	static float uiScale(int screenWidth) {
		if (screenWidth <= 0) {
			return 1.0F;
		}
		float t = screenWidth / 520.0F;
		return Math.max(0.75F, Math.min(1.0F, t));
	}

	static int scFloor(int value) {
		return value;
	}

	static int scCeil(int value) {
		return value;
	}

	static boolean runWithScrollableWidgetsDisabledIfOutside(
		Collection<AbstractWidget> scrollableWidgets,
		double mouseY,
		int contentTop,
		int contentBottom,
		BooleanSupplier action
	) {
		if (action == null) {
			return false;
		}
		if (mouseY >= contentTop && mouseY <= contentBottom) {
			return action.getAsBoolean();
		}
		ArrayList<AbstractWidget> disabled = new ArrayList<>();
		ArrayList<Boolean> previousActive = new ArrayList<>();
		if (scrollableWidgets != null) {
			for (AbstractWidget widget : scrollableWidgets) {
				if (widget != null) {
					disabled.add(widget);
					previousActive.add(widget.active);
					widget.active = false;
				}
			}
		}
		try {
			return action.getAsBoolean();
		} finally {
			for (int i = 0; i < disabled.size(); i++) {
				disabled.get(i).active = previousActive.get(i);
			}
		}
	}

	record RowLayout(int pad, int innerX, int innerW, int gap, int labelW, int controlX, int controlW, boolean stackControl) {
	}
}







