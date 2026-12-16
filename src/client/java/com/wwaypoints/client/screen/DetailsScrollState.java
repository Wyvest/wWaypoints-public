package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.components.AbstractWidget;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class DetailsScrollState {
	private final List<AbstractWidget> widgets = new ArrayList<>();
	private final Map<AbstractWidget, Integer> baseY = new IdentityHashMap<>();
	private final Map<AbstractWidget, Boolean> desiredVisible = new IdentityHashMap<>();
	private final Map<AbstractWidget, Boolean> desiredActive = new IdentityHashMap<>();
	private final Map<AbstractWidget, DetailsColumn> columns = new IdentityHashMap<>();

	boolean isEmpty() {
		return widgets.isEmpty();
	}

	List<AbstractWidget> widgets() {
		return widgets;
	}

	void clear() {
		widgets.clear();
		baseY.clear();
		desiredVisible.clear();
		desiredActive.clear();
		columns.clear();
	}

	void add(AbstractWidget widget, DetailsColumn column, int initialBaseY) {
		if (widget == null) {
			return;
		}
		widgets.add(widget);
		columns.put(widget, column != null ? column : DetailsColumn.LABEL);
		baseY.put(widget, initialBaseY);
		desiredVisible.put(widget, WidgetVisibility.get(widget));
		desiredActive.put(widget, widget.active);
	}

	void snapshotDesiredState() {
		for (AbstractWidget widget : widgets) {
			desiredVisible.put(widget, WidgetVisibility.get(widget));
			desiredActive.put(widget, widget.active);
		}
	}

	DetailsColumn column(AbstractWidget widget) {
		return columns.getOrDefault(widget, DetailsColumn.LABEL);
	}

	void putBaseY(AbstractWidget widget, int y) {
		baseY.put(widget, y);
	}

	Integer baseY(AbstractWidget widget) {
		return baseY.get(widget);
	}

	int baseYOr(AbstractWidget widget, int fallback) {
		return baseY.getOrDefault(widget, fallback);
	}

	boolean desiredVisible(AbstractWidget widget) {
		return desiredVisible.getOrDefault(widget, WidgetVisibility.get(widget));
	}

	boolean desiredActive(AbstractWidget widget) {
		return desiredActive.getOrDefault(widget, widget.active);
	}

	void applyScrollPositions(double scroll, int viewportTop, int viewportBottom) {
		if (isEmpty()) {
			return;
		}
		for (AbstractWidget widget : widgets) {
			Integer base = baseY.get(widget);
			if (base == null) {
				continue;
			}
			int y = (int) Math.round(base - scroll);
			widget.setY(y);
			boolean inViewport = y + widget.getHeight() >= viewportTop && y <= viewportBottom;
			WidgetVisibility.set(widget, desiredVisible(widget) && inViewport);
			widget.active = desiredActive(widget) && inViewport;
		}
	}
}
