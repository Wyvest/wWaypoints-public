package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.compat.WidgetVisibility;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;

/** Keeps one inline form at a fixed font scale, with its footer outside the scrollable body. */
final class XaeroFormViewport {
	record Entry(AbstractWidget widget, int originalY, boolean enabled, int rowY, int rowHeight) {}
	final List<Entry> entries = new ArrayList<>();
	int top, bottom, contentBottom, scroll;
	void reset(int top, int bottom) { entries.clear(); this.top = top; this.bottom = bottom; }
	void add(AbstractWidget widget) { add(widget, widget.getY(), widget.getHeight()); }
	void add(AbstractWidget widget, int rowY, int rowHeight) {
		entries.add(new Entry(widget, widget.getY(), widget.active, rowY, rowHeight));
	}
	int maxScroll() { return Math.max(0, contentBottom - bottom); }
	void apply(boolean busy) {
		scroll = Math.max(0, Math.min(maxScroll(), scroll));
		for (Entry entry : entries) {
			var widget = entry.widget();
			widget.setY(entry.originalY() - scroll);
			WidgetVisibility.set(widget, containsRow(entry.rowY() - scroll, entry.rowHeight(), top, bottom));
			widget.active = entry.enabled() && !busy;
		}
	}
	void reveal(int index, boolean busy) {
		if (index < 0 || index >= entries.size()) return;
		Entry entry = entries.get(index);
		if (entry.rowY() < top + scroll) scroll = entry.rowY() - top;
		if (entry.rowY() + entry.rowHeight() > bottom + scroll)
			scroll = entry.rowY() + entry.rowHeight() - bottom;
		apply(busy);
	}
	static boolean containsRow(int y, int height, int top, int bottom) { return y >= top && y + height <= bottom; }
}
