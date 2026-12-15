package com.wwaypoints.client.screen;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.util.Mth;

final class WaypointListLayoutCacheModel {
	private static final float MIN_REVEAL_SPAN = 0.001f;

	private static final Result EMPTY = new Result(null, null, null, null, 0.0);

	private final Function<ListEntry, Float> entryProgress;
	private final Function<String, Float> folderProgress;
	private final Function<String, Float> groupProgress;
	private Result layout = EMPTY;
	private int count = -1;
	private int top;
	private int height;
	private double scroll;
	private int spacing;
	private int gap;
	private boolean animated;

	WaypointListLayoutCacheModel(Function<ListEntry, Float> entryProgress,
		Function<String, Float> folderProgress, Function<String, Float> groupProgress) {
		this.entryProgress = entryProgress;
		this.folderProgress = folderProgress;
		this.groupProgress = groupProgress;
	}

	// Content and animation can change without changing the number of rows.
	void invalidate() {
		count = -1;
	}

	Result layout(List<ListEntry> entries, int top, int height, double scroll, int spacing, int gap, boolean animated) {
		boolean sameBounds = count == entries.size() && this.top == top && this.height == height
			&& this.spacing == spacing && this.gap == gap && this.animated == animated;
		if (sameBounds && this.scroll == scroll) return layout;

		this.count = entries.size();
		this.top = top;
		this.height = height;
		this.scroll = scroll;
		this.spacing = spacing;
		this.gap = gap;
		this.animated = animated;
		if (count == 0) {
			layout = EMPTY;
		} else if (!animated) {
			// The tree has already omitted folded children. Only an active transition changes row heights.
			if (!sameBounds) {
				double contentHeight = Math.max(0, count * spacing - gap);
				layout = layout.rowTops == null || layout.rowTops.length != count
					? new Result(new double[count], new double[count], new double[count], new float[count], contentHeight)
					: new Result(layout.rowTops, layout.rowClipTops, layout.rowClipBottoms, layout.rowReveal, contentHeight);
				Arrays.fill(layout.rowClipTops, top);
				Arrays.fill(layout.rowClipBottoms, top + height);
				Arrays.fill(layout.rowReveal, 1.0f);
			}
			double y = top - scroll;
			for (int i = 0; i < count; i++, y += spacing) layout.rowTops[i] = y;
		} else {
			layout = compute(entries, layout.rowTops, layout.rowClipTops, layout.rowClipBottoms, layout.rowReveal,
				top, height, scroll, spacing, gap, entryProgress, folderProgress, groupProgress);
		}
		return layout;
	}

	// During a fold, rows can overlap and their tops need not increase. Preserve draw order in that case.
	int firstVisible(int rowHeight) {
		if (animated || spacing <= 0 || count == 0) return 0;
		return Math.max(0, (int) Math.floor((scroll - rowHeight) / spacing));
	}

	int endVisible() {
		if (animated || spacing <= 0) return count;
		return Math.min(count, (int) Math.ceil((scroll + height) / spacing) + 1);
	}

	boolean uniform() {
		return !animated && spacing > 0;
	}

	static Result compute(
		List<ListEntry> entries,
		double[] rowTops,
		double[] rowClipTops,
		double[] rowClipBottoms,
		float[] rowReveal,
		int listTop,
		int listHeight,
		double listScroll,
		int listSpacing,
		int listRowGap,
		Function<ListEntry, Float> entryAnimProgress,
		Function<String, Float> folderProgress,
		Function<String, Float> groupProgress
	) {
		int count = entries != null ? entries.size() : 0;
		if (count == 0) {
			return new Result(null, null, null, null, 0.0);
		}
		if (rowTops == null || rowTops.length != count) {
			rowTops = new double[count];
			rowClipTops = new double[count];
			rowClipBottoms = new double[count];
			rowReveal = new float[count];
		}

		Map<String, Integer> folderIndex = new HashMap<>();
		Map<String, Integer> groupIndex = new HashMap<>();
		double y = listTop - listScroll;
		double offset = 0.0;
		double clipTop = listTop;
		double clipBottom = listTop + listHeight;
		double collapseOffset = 0.0;
		int remaining = 0;

		// Only the outermost closing or opening header clips a subtree. Count its children once,
		// then skip nested headers until the end of that span. Sibling spans never overlap.
		for (int i = 0; i < count; i++, y += listSpacing) {
			ListEntry entry = entries.get(i);
			rowTops[i] = y - offset;
			rowClipTops[i] = clipTop;
			rowClipBottoms[i] = clipBottom;
			if (entry == null) {
				rowReveal[i] = 1.0f;
				continue;
			}
			rowReveal[i] = revealFor(entry, entryAnimProgress, folderIndex, groupIndex, 0.07f);
			if (remaining > 0) {
				if (--remaining == 0) {
					offset += collapseOffset;
					clipTop = listTop;
					clipBottom = listTop + listHeight;
				}
				continue;
			}
			if (entry.waypoint == null || !(entry.folderHeader || entry.groupHeader)) continue;
			String id = entry.waypoint.getId();
			float progress = Mth.clamp(value(entry.folderHeader ? folderProgress : groupProgress, id), 0.0f, 1.0f);
			if (!(progress < 1.0f)) continue;
			for (int j = i + 1; j < count; j++) {
				ListEntry child = entries.get(j);
				if (child == null) continue;
				if (child.indent <= entry.indent) break;
				remaining++;
			}
			if (remaining == 0) continue;
			double fullHeight = remaining * listSpacing;
			double childTop = rowTops[i] + listSpacing;
			clipTop = Math.max(listTop, childTop);
			clipBottom = Math.min(listTop + listHeight, childTop + progress * fullHeight);
			collapseOffset = (1.0 - progress) * fullHeight;
		}

		return new Result(rowTops, rowClipTops, rowClipBottoms, rowReveal, Math.max(0.0, (count * listSpacing) - listRowGap - offset));
	}

	private static float revealFor(
		ListEntry entry,
		Function<ListEntry, Float> entryAnimProgress,
		Map<String, Integer> folderIndex,
		Map<String, Integer> groupIndex,
		float staggerStep
	) {
		float baseProgress = value(entryAnimProgress, entry);
		if (entry.folderHeader || entry.groupHeader) {
			return 1.0f;
		}
		int idx = 0;
		if (entry.groupId != null) {
			idx = groupIndex.getOrDefault(entry.groupId, 0);
			groupIndex.put(entry.groupId, idx + 1);
		} else if (entry.folderId != null) {
			idx = folderIndex.getOrDefault(entry.folderId, 0);
			folderIndex.put(entry.folderId, idx + 1);
		}
		float safeStaggerStep = Math.max(0.0f, staggerStep);
		int maxStaggerIndex = safeStaggerStep > 0.0f
			? Math.max(0, (int)Math.floor((1.0f - MIN_REVEAL_SPAN) / safeStaggerStep))
			: 0;
		float start = Math.min(idx, maxStaggerIndex) * safeStaggerStep;
		float denom = Math.max(MIN_REVEAL_SPAN, 1.0f - start);
		return Mth.clamp((baseProgress - start) / denom, 0.0f, 1.0f);
	}

	private static float value(Function<ListEntry, Float> function, ListEntry entry) {
		Float value = function != null ? function.apply(entry) : null;
		return value != null ? value : 1.0f;
	}

	private static float value(Function<String, Float> function, String id) {
		Float value = function != null ? function.apply(id) : null;
		return value != null ? value : 1.0f;
	}

	record Result(
		double[] rowTops,
		double[] rowClipTops,
		double[] rowClipBottoms,
		float[] rowReveal,
		double contentHeight
	) {
	}
}







