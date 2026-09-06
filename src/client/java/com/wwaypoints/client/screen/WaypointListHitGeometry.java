package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntUnaryOperator;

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
			if (entry != null && entry.folderHeader && entry.indent == minimumIndent) {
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

	static ListEntry entryAt(
		double mouseY,
		List<ListEntry> listEntries,
		double[] rowTops,
		float[] rowReveal,
		int listTop,
		int listHeight,
		int listRowHeight
	) {
		if (listEntries == null || listEntries.isEmpty() || rowTops == null) {
			return null;
		}
		for (int i = 0; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry == null) {
				continue;
			}
			double y = rowTops[i];
			if (y + listRowHeight < listTop || y > listTop + listHeight) {
				continue;
			}
			float reveal = rowReveal != null && i < rowReveal.length ? rowReveal[i] : 1.0f;
			if (!entry.folderHeader && !entry.groupHeader && reveal < 0.35f) {
				continue;
			}
			if (mouseY >= y && mouseY <= y + listRowHeight) {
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
		if (listEntries == null || listEntries.isEmpty()) {
			return null;
		}
		List<Integer> folderIndices = folderIndices(listEntries);
		if (folderIndices.isEmpty()) {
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
		IntUnaryOperator rowTopForIndex,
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
		double top = rowTops != null && targetIndex < rowTops.length
			? rowTops[targetIndex]
			: rowTopForIndex.applyAsInt(targetIndex);
		double bottom = rowTops != null && endIndex < rowTops.length
			? rowTops[endIndex] + listRowHeight
			: rowTopForIndex.applyAsInt(endIndex) + listRowHeight;
		boolean dropAfter = mouseY >= (top + bottom) / 2.0;
		return new DropTarget(containerEntry, dropAfter);
	}

	static ListEntry hoveredContainerEntry(
		double mouseY,
		List<ListEntry> listEntries,
		double[] rowTops,
		double[] rowClipTops,
		double[] rowClipBottoms,
		int listTop,
		int listHeight,
		int listRowHeight
	) {
		if (rowTops == null || listEntries == null || listEntries.isEmpty()) {
			return null;
		}
		if (mouseY < listTop || mouseY > listTop + listHeight) {
			return null;
		}
		ListEntry best = null;
		int bestIndent = -1;
		for (int i = 0; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry == null || (!entry.folderHeader && !entry.groupHeader)) {
				continue;
			}
			double top = rowTops[i];
			if (rowClipTops != null && i < rowClipTops.length) {
				top = Math.max(top, rowClipTops[i]);
			}
			int endIndex = i;
			for (int j = i + 1; j < listEntries.size(); j++) {
				ListEntry next = listEntries.get(j);
				if (next == null || next.indent <= entry.indent) {
					break;
				}
				endIndex = j;
			}
			double bottom = rowTops[endIndex] + listRowHeight;
			if (rowClipBottoms != null && endIndex < rowClipBottoms.length) {
				bottom = Math.min(bottom, rowClipBottoms[endIndex]);
			}
			if (mouseY >= top && mouseY <= bottom && entry.indent > bestIndent) {
				bestIndent = entry.indent;
				best = entry;
			}
		}
		return best;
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
}







