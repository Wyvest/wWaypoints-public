package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;

final class WaypointListHitGeometry {
	private WaypointListHitGeometry() {
	}

	static int folderTopDropZonePx(int listRowHeight) {
		return Math.min(22, Math.max(14, listRowHeight / 2));
	}

	static boolean listContains(double mouseX, double mouseY, int listLeft, int listTop, int listWidth, int listHeight) {
		return UiListViewport.contains(mouseX, mouseY, listLeft, listTop, listWidth, listHeight);
	}

	static boolean listContainsWithExtraTop(
		double mouseX,
		double mouseY,
		int listLeft,
		int listTop,
		int listWidth,
		int listHeight,
		int extraTopPx
	) {
		return UiListViewport.containsWithExtraTop(mouseX, mouseY, listLeft, listTop, listWidth, listHeight, extraTopPx);
	}

	static List<Integer> folderIndices(List<ListEntry> listEntries) {
		return folderIndices(listEntries, entry -> false);
	}

	static List<Integer> folderIndices(List<ListEntry> listEntries, Predicate<ListEntry> excluded) {
		if (listEntries == null || listEntries.isEmpty()) {
			return List.of();
		}
		List<Integer> out = new ArrayList<>();
		int minimumIndent = Integer.MAX_VALUE;
		for (ListEntry entry : listEntries) {
			if (entry != null && entry.folderHeader) minimumIndent = Math.min(minimumIndent, entry.indent);
		}
		for (int i = 0; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry != null && entry.folderHeader && entry.indent == minimumIndent
				&& (excluded == null || !excluded.test(entry))) {
				out.add(i);
			}
		}
		return out;
	}

	static boolean mouseInFolderSection(double mouseY, List<Integer> folderIndices, IntUnaryOperator rowTopForIndex, int listRowHeight) {
		if (folderIndices == null || folderIndices.isEmpty()) {
			return false;
		}
		int firstIdx = folderIndices.get(0);
		int lastIdx = folderIndices.get(folderIndices.size() - 1);
		int top = rowTopForIndex.applyAsInt(firstIdx);
		int bottom = rowTopForIndex.applyAsInt(lastIdx) + listRowHeight;
		return mouseY >= top && mouseY <= bottom;
	}

	static boolean emptyListSpaceDrop(
		double mouseX,
		double mouseY,
		List<ListEntry> listEntries,
		int listLeft,
		int listTop,
		int listWidth,
		int listHeight,
		IntUnaryOperator rowTopForIndex,
		int listRowHeight
	) {
		if (!listContains(mouseX, mouseY, listLeft, listTop, listWidth, listHeight)) {
			return false;
		}
		if (listEntries.isEmpty()) {
			return true;
		}
		int lastIdx = listEntries.size() - 1;
		int lastBottom = rowTopForIndex.applyAsInt(lastIdx) + listRowHeight;
		return mouseY > lastBottom;
	}

	static ListEntry uniformEntryAt(double mouseY, List<ListEntry> entries, double[] tops,
		int listTop, int listHeight, int spacing, int rowHeight) {
		if (mouseY < listTop || mouseY >= listTop + listHeight || entries.isEmpty() || spacing <= 0) return null;
		int row = (int) Math.floor((mouseY - Math.round(tops[0])) / spacing);
		// Fractional scrolling can round a later top to the neighboring pixel. Use the drawn bounds.
		for (int i = Math.min(row + 1, entries.size() - 1); i >= Math.max(0, row - 1); --i) {
			long top = Math.round(tops[i]);
			if (mouseY >= top && mouseY < top + rowHeight) return entries.get(i);
		}
		return null;
	}

	static ListEntry entryAt(
		double mouseY,
		List<ListEntry> listEntries,
		double[] rowTops,
		double[] rowClipTops,
		double[] rowClipBottoms,
		float[] rowReveal,
		int listTop,
		int listHeight,
		int listRowHeight
	) {
		if (listEntries == null || listEntries.isEmpty() || rowTops == null) {
			return null;
		}
		// Later rows render over earlier rows while a reveal offset makes them overlap.
		for (int i = listEntries.size() - 1; i >= 0; i--) {
			ListEntry entry = listEntries.get(i);
			if (entry == null) {
				continue;
			}
			RowBounds bounds = visibleRowBounds(i, listEntries, rowTops, rowClipTops, rowClipBottoms,
				rowReveal, listTop, listHeight, listRowHeight);
			if (bounds != null && mouseY >= bounds.top && mouseY < bounds.bottom) {
				return entry;
			}
		}
		return null;
	}

	static DropTarget nearestFolderDropTarget(double mouseY, List<Integer> folderIndices, List<ListEntry> listEntries, IntUnaryOperator rowTopForIndex, int listRowHeight) {
		if (folderIndices == null || folderIndices.isEmpty() || listEntries == null || listEntries.isEmpty()) {
			return null;
		}
		int bestIdx = folderIndices.get(0);
		double bestDist = Double.POSITIVE_INFINITY;
		for (int idx : folderIndices) {
			int rowY = rowTopForIndex.applyAsInt(idx);
			double center = rowY + (listRowHeight / 2.0);
			double dist = Math.abs(mouseY - center);
			if (dist < bestDist) {
				bestDist = dist;
				bestIdx = idx;
			}
		}
		return bestIdx >= 0 && bestIdx < listEntries.size() ? new DropTarget(listEntries.get(bestIdx), false) : null;
	}

	static DropTarget folderReorderTarget(double mouseY, List<ListEntry> listEntries, IntUnaryOperator rowTopForIndex, int listRowHeight) {
		return folderReorderTarget(mouseY, folderIndices(listEntries), listEntries, rowTopForIndex, listRowHeight);
	}

	static DropTarget folderReorderTarget(
		double mouseY,
		List<Integer> folderIndices,
		List<ListEntry> listEntries,
		IntUnaryOperator rowTopForIndex,
		int listRowHeight
	) {
		if (listEntries == null || listEntries.isEmpty()) {
			return null;
		}
		if (folderIndices == null || folderIndices.isEmpty()) {
			return null;
		}
		int firstIdx = folderIndices.get(0);
		int firstTop = rowTopForIndex.applyAsInt(firstIdx);
		int topZone = folderTopDropZonePx(listRowHeight);
		if (mouseY <= firstTop + topZone) {
			return new DropTarget(listEntries.get(firstIdx), false);
		}
		for (int idx : folderIndices) {
			int rowY = rowTopForIndex.applyAsInt(idx);
			if (mouseY <= rowY + (listRowHeight / 2.0)) {
				return new DropTarget(listEntries.get(idx), false);
			}
		}
		int lastIdx = folderIndices.get(folderIndices.size() - 1);
		return new DropTarget(listEntries.get(lastIdx), true);
	}

	static DropTarget containerBlockDropTarget(
		ListEntry containerEntry,
		double mouseY,
		List<ListEntry> listEntries,
		double[] rowTops,
		double[] rowClipTops,
		double[] rowClipBottoms,
		float[] rowReveal,
		int listTop,
		int listHeight,
		int listRowHeight
	) {
		if (containerEntry == null || listEntries == null || listEntries.isEmpty()) {
			return null;
		}
		int targetIndex = listEntries.indexOf(containerEntry);
		if (targetIndex < 0) {
			return null;
		}
		int baseIndent = containerEntry.indent;
		int endIndex = targetIndex;
		for (int i = targetIndex + 1; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry == null || entry.indent <= baseIndent) {
				break;
			}
			endIndex = i;
		}
		RowBounds headerBounds = visibleRowBounds(targetIndex, listEntries, rowTops, rowClipTops,
			rowClipBottoms, rowReveal, listTop, listHeight, listRowHeight);
		if (headerBounds == null) {
			return null;
		}
		RowBounds endBounds = null;
		for (int i = endIndex; i >= targetIndex; i--) {
			endBounds = visibleRowBounds(i, listEntries, rowTops, rowClipTops, rowClipBottoms,
				rowReveal, listTop, listHeight, listRowHeight);
			if (endBounds != null) {
				break;
			}
		}
		double top = headerBounds.top;
		double bottom = endBounds != null ? endBounds.bottom : headerBounds.bottom;
		boolean dropAfter = mouseY >= (top + bottom) / 2.0;
		return new DropTarget(containerEntry, dropAfter);
	}

	static ListEntry hoveredContainerEntry(
		double mouseX,
		double mouseY,
		List<ListEntry> listEntries,
		double[] rowTops,
		double[] rowClipTops,
		double[] rowClipBottoms,
		float[] rowReveal,
		int listLeft,
		int listTop,
		int listWidth,
		int listHeight,
		int listRowHeight
	) {
		if (rowTops == null || listEntries == null || listEntries.isEmpty()) {
			return null;
		}
		if (!listContains(mouseX, mouseY, listLeft, listTop, listWidth, listHeight)) {
			return null;
		}
		ListEntry best = null;
		int bestIndent = -1;
		for (int i = 0; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry == null || (!entry.folderHeader && !entry.groupHeader)) {
				continue;
			}
			RowBounds headerBounds = visibleRowBounds(i, listEntries, rowTops, rowClipTops,
				rowClipBottoms, rowReveal, listTop, listHeight, listRowHeight);
			if (headerBounds == null) {
				continue;
			}
			int endIndex = i;
			for (int j = i + 1; j < listEntries.size(); j++) {
				ListEntry next = listEntries.get(j);
				if (next == null || next.indent <= entry.indent) {
					break;
				}
				endIndex = j;
			}
			RowBounds endBounds = null;
			for (int j = endIndex; j >= i; j--) {
				endBounds = visibleRowBounds(j, listEntries, rowTops, rowClipTops, rowClipBottoms,
					rowReveal, listTop, listHeight, listRowHeight);
				if (endBounds != null) {
					break;
				}
			}
			double bottom = endBounds != null ? endBounds.bottom : headerBounds.bottom;
			if (mouseY >= headerBounds.top && mouseY < bottom && entry.indent > bestIndent) {
				bestIndent = entry.indent;
				best = entry;
			}
		}
		return best;
	}

	static RowBounds visibleRowBounds(
		int index,
		List<ListEntry> listEntries,
		double[] rowTops,
		double[] rowClipTops,
		double[] rowClipBottoms,
		float[] rowReveal,
		int listTop,
		int listHeight,
		int listRowHeight
	) {
		if (listEntries == null || rowTops == null || index < 0 || index >= listEntries.size() || index >= rowTops.length) {
			return null;
		}
		ListEntry entry = listEntries.get(index);
		if (entry == null) {
			return null;
		}
		float reveal = rowReveal != null && index < rowReveal.length ? rowReveal[index] : 1.0f;
		if (!Float.isFinite(reveal) || reveal <= 0.0f) {
			return null;
		}
		int animationOffset = Math.round((1.0f - Math.min(1.0f, reveal)) * 6.0f);
		double drawTop = Math.round(rowTops[index] - animationOffset);
		double drawBottom = drawTop + listRowHeight;
		double clipTop = rowClipTops != null && index < rowClipTops.length ? rowClipTops[index] : listTop;
		double clipBottom = rowClipBottoms != null && index < rowClipBottoms.length
			? rowClipBottoms[index]
			: listTop + listHeight;
		double visibleTop = Math.max(drawTop, Math.max(listTop, clipTop));
		double visibleBottom = Math.min(drawBottom, Math.min(listTop + listHeight, clipBottom));
		return visibleBottom > visibleTop ? new RowBounds(visibleTop, visibleBottom) : null;
	}

	static boolean containerMoveIntoZone(ListEntry entry, double mouseX, int listLeft, int listInnerPadding) {
		if (entry == null) {
			return false;
		}
		int childIndent = entry.indent + 1;
		int thresholdX = listLeft + listInnerPadding + (childIndent * 14) - 2;
		return mouseX >= thresholdX;
	}

	static DropTarget emptySpaceDropTarget(List<ListEntry> listEntries, Set<String> movingIds) {
		if (listEntries == null || listEntries.isEmpty() || movingIds == null || movingIds.isEmpty()) {
			return null;
		}
		for (int i = listEntries.size() - 1; i >= 0; i--) {
			ListEntry entry = listEntries.get(i);
			if (entry == null || entry.waypoint == null) {
				continue;
			}
			if (entry.indent != 0) {
				continue;
			}
			if (movingIds.contains(entry.waypoint.getId())) {
				continue;
			}
			return new DropTarget(entry, true);
		}
		for (int i = listEntries.size() - 1; i >= 0; i--) {
			ListEntry entry = listEntries.get(i);
			if (entry == null || entry.waypoint == null) {
				continue;
			}
			if (movingIds.contains(entry.waypoint.getId())) {
				continue;
			}
			return new DropTarget(entry, true);
		}
		return null;
	}

	static DropTarget visibleRowDropTarget(
		double mouseY,
		List<ListEntry> listEntries,
		double[] rowTops,
		double[] rowClipTops,
		double[] rowClipBottoms,
		float[] rowReveal,
		int listTop,
		int listHeight,
		int listRowHeight
	) {
		RowBounds previousBounds = null;
		ListEntry previousEntry = null;
		for (int i = 0; listEntries != null && i < listEntries.size(); i++) {
			RowBounds bounds = visibleRowBounds(i, listEntries, rowTops, rowClipTops, rowClipBottoms,
				rowReveal, listTop, listHeight, listRowHeight);
			if (bounds == null) {
				continue;
			}
			ListEntry entry = listEntries.get(i);
			if (mouseY < bounds.top) {
				if (previousBounds == null) {
					return new DropTarget(entry, false);
				}
				double gapMidpoint = (previousBounds.bottom + bounds.top) / 2.0;
				return mouseY <= gapMidpoint
					? new DropTarget(previousEntry, true)
					: new DropTarget(entry, false);
			}
			if (mouseY < bounds.bottom) {
				return new DropTarget(entry, mouseY > (bounds.top + bounds.bottom) / 2.0);
			}
			previousBounds = bounds;
			previousEntry = entry;
		}
		return null;
	}

	record RowBounds(double top, double bottom) {
	}
}







