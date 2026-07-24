package com.wwaypoints.client.screen;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.util.Mth;

final class WaypointListLayoutCacheModel {
	private static final float MIN_REVEAL_SPAN = 0.001f;

	private WaypointListLayoutCacheModel() {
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

		int[] headerChildCounts = childCounts(entries, count);
		Map<String, Integer> folderIndex = new HashMap<>();
		Map<String, Integer> groupIndex = new HashMap<>();
		int[] stackIndent = new int[count];
		double[] stackCollapseOffset = new double[count];
		double[] stackEffectiveTop = new double[count];
		double[] stackEffectiveBottom = new double[count];
		int[] stackRemainingChildren = new int[count];
		int stackSize = 0;
		double y = listTop - listScroll;
		double offset = 0.0;
		double listClipTop = listTop;
		double listClipBottom = listTop + listHeight;
		float staggerStep = 0.07f;

		for (int i = 0; i < count; i++) {
			ListEntry entry = entries.get(i);
			if (entry == null) {
				double clipTop = stackSize == 0 ? listClipTop : Math.max(listClipTop, stackEffectiveTop[stackSize - 1]);
				double clipBottom = stackSize == 0 ? listClipBottom : Math.min(listClipBottom, stackEffectiveBottom[stackSize - 1]);
				rowTops[i] = y - offset;
				rowClipTops[i] = clipTop;
				rowClipBottoms[i] = clipBottom;
				rowReveal[i] = 1.0f;
				y += listSpacing;
				continue;
			}

			while (stackSize > 0 && entry.indent <= stackIndent[stackSize - 1]) {
				stackSize--;
				offset += stackCollapseOffset[stackSize];
			}

			double clipTop = stackSize == 0 ? listClipTop : Math.max(listClipTop, stackEffectiveTop[stackSize - 1]);
			double clipBottom = stackSize == 0 ? listClipBottom : Math.min(listClipBottom, stackEffectiveBottom[stackSize - 1]);

			rowTops[i] = y - offset;
			rowClipTops[i] = clipTop;
			rowClipBottoms[i] = clipBottom;
			rowReveal[i] = revealFor(entry, entryAnimProgress, folderIndex, groupIndex, staggerStep);

			for (int j = 0; j < stackSize; j++) {
				stackRemainingChildren[j]--;
			}

			if (entry.waypoint != null && (entry.folderHeader || entry.groupHeader)) {
				int childCount = headerChildCounts[i];
				if (childCount > 0) {
					String id = entry.waypoint.getId();
					float progress = entry.folderHeader ? value(folderProgress, id) : value(groupProgress, id);
					progress = Mth.clamp(progress, 0.0f, 1.0f);
					if (progress < 1.0f && stackSize == 0) {
						double fullHeight = childCount * listSpacing;
						double childTop = rowTops[i] + listSpacing;
						double childBottom = childTop + (double)progress * fullHeight;
						double effectiveTop = Math.max(clipTop, childTop);
						double effectiveBottom = Math.min(clipBottom, childBottom);
						double collapseOffset = (1.0 - progress) * fullHeight;
						stackIndent[stackSize] = entry.indent;
						stackCollapseOffset[stackSize] = collapseOffset;
						stackEffectiveTop[stackSize] = effectiveTop;
						stackEffectiveBottom[stackSize] = effectiveBottom;
						stackRemainingChildren[stackSize] = childCount;
						stackSize++;
					}
				}
			}

			while (stackSize > 0 && stackRemainingChildren[stackSize - 1] <= 0) {
				stackSize--;
				offset += stackCollapseOffset[stackSize];
			}

			y += listSpacing;
		}

		return new Result(rowTops, rowClipTops, rowClipBottoms, rowReveal, Math.max(0.0, (count * listSpacing) - listRowGap - offset));
	}

	private static int[] childCounts(List<ListEntry> entries, int count) {
		int[] headerChildCounts = new int[count];
		ArrayDeque<Integer> countStack = new ArrayDeque<>();
		for (int i = 0; i < count; i++) {
			ListEntry entry = entries.get(i);
			if (entry == null) {
				continue;
			}
			while (!countStack.isEmpty()) {
				int topIdx = countStack.peek();
				ListEntry topEntry = entries.get(topIdx);
				if (topEntry == null || entry.indent <= topEntry.indent) {
					countStack.pop();
					continue;
				}
				break;
			}
			for (int idx : countStack) {
				headerChildCounts[idx]++;
			}
			if (entry.folderHeader || entry.groupHeader) {
				countStack.push(i);
			}
		}
		return headerChildCounts;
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







