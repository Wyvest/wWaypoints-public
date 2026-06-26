package com.wwaypoints.client.screen;

import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.components.AbstractWidget;

final class SettingsStylistLeftScrollModel {
	private SettingsStylistLeftScrollModel() {
	}

	static int registerWidget(
		AbstractWidget widget,
		List<AbstractWidget> widgets,
		Map<AbstractWidget, Integer> baseYByWidget,
		Map<AbstractWidget, Boolean> desiredVisible,
		Map<AbstractWidget, Boolean> desiredActive,
		int contentBottom
	) {
		if (widget == null) {
			return contentBottom;
		}
		widgets.add(widget);
		baseYByWidget.put(widget, widget.getY());
		desiredVisible.put(widget, widget.visible);
		desiredActive.put(widget, widget.active);
		return Math.max(contentBottom, widget.getY() + widget.getHeight());
	}

	static UpdateResult updatePositions(
		List<AbstractWidget> widgets,
		Map<AbstractWidget, Integer> baseYByWidget,
		Map<AbstractWidget, Boolean> desiredVisible,
		Map<AbstractWidget, Boolean> desiredActive,
		double scroll,
		int scrollTop,
		int scrollBottom,
		int contentBottom,
		int hsvSquareBaseY,
		int hsvHueBaseY
	) {
		int viewportH = scrollBottom - scrollTop;
		int contentH = Math.max(0, contentBottom - scrollTop);
		double maxScroll = Math.max(0.0, (double)(contentH - viewportH));
		scroll = UiListViewport.clampPixelScroll(scroll, maxScroll);

		for (AbstractWidget widget : widgets) {
			Integer baseY = baseYByWidget.get(widget);
			if (baseY != null) {
				int yy = (int)Math.round(baseY.intValue() - scroll);
				widget.setY(yy);
				boolean inViewport = yy + widget.getHeight() >= scrollTop && yy <= scrollBottom;
				boolean visible = desiredVisible.getOrDefault(widget, widget.visible);
				boolean active = desiredActive.getOrDefault(widget, widget.active);
				widget.visible = visible && inViewport;
				widget.active = active && inViewport;
			}
		}

		return new UpdateResult(
			scroll,
			(int)Math.round(hsvSquareBaseY - scroll),
			(int)Math.round(hsvHueBaseY - scroll)
		);
	}

	record UpdateResult(double scroll, int hsvSquareY, int hsvHueY) {
	}
}







