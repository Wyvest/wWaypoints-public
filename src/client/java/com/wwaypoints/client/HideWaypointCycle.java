package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class HideWaypointCycle {
	public static final int SHOW_ALL = -1;
	public static final int HIDE_ALL = 0;
	public static final int DEFAULT_WITHIN_BLOCKS = 100;
	public static final int MAX_BLOCKS = 100000;
	public static final int MAX_BLOCKS_IN_CYCLE = 5;

	private static volatile ResolvedCycle lastCycle;

	private HideWaypointCycle() {
	}

	public static int[] fromLegacyThreshold(int threshold) {
		int clamped = clampThreshold(threshold);
		return clamped > 0 ? new int[]{SHOW_ALL, clamped, HIDE_ALL} : new int[]{SHOW_ALL, HIDE_ALL};
	}

	public static int[] normalize(int[] raw, int legacyThreshold) {
		if (raw == null || raw.length == 0) {
			return fromLegacyThreshold(legacyThreshold);
		}
		ArrayList<Integer> values = new ArrayList<>();
		boolean hasShowAll = false;
		for (int value : raw) {
			int normalized = clampThreshold(value);
			if (normalized == SHOW_ALL) {
				hasShowAll = true;
				continue;
			}
			if (!values.contains(normalized)) {
				values.add(normalized);
			}
		}
		ArrayList<Integer> result = new ArrayList<>();
		result.add(SHOW_ALL);
		if (!hasShowAll && raw.length > 0) {
			hasShowAll = true;
		}
		for (int value : values) {
			if (result.size() >= MAX_BLOCKS_IN_CYCLE) {
				break;
			}
			result.add(value);
		}
		if (!hasShowAll) {
			result.set(0, SHOW_ALL);
		}
		ensureMinimumCycle(result);
		return toArray(result);
	}

	public static int[] canonicalOrder(int[] raw, int legacyThreshold) {
		int[] normalized = normalize(raw, legacyThreshold);
		ArrayList<Integer> within = new ArrayList<>();
		boolean hideAll = false;
		for (int value : normalized) {
			if (value > 0) {
				within.add(value);
			} else if (value == HIDE_ALL) {
				hideAll = true;
			}
		}
		within.sort((a, b) -> Integer.compare(b, a));
		ArrayList<Integer> result = new ArrayList<>();
		result.add(SHOW_ALL);
		for (int value : within) {
			if (result.size() >= MAX_BLOCKS_IN_CYCLE) {
				break;
			}
			result.add(value);
		}
		if (hideAll && result.size() < MAX_BLOCKS_IN_CYCLE) {
			result.add(HIDE_ALL);
		}
		ensureMinimumCycle(result);
		return toArray(result);
	}

	public static int[] addNextThreshold(int[] raw, int legacyThreshold) {
		int[] cycle = canonicalOrder(raw, legacyThreshold);
		if (cycle.length >= MAX_BLOCKS_IN_CYCLE) {
			return cycle;
		}
		int highest = highestWithin(cycle);
		int next = highest > 0 ? Math.min(MAX_BLOCKS, highest * 2) : DEFAULT_WITHIN_BLOCKS;
		if (contains(cycle, next)) {
			return cycle;
		}
		int[] expanded = new int[cycle.length + 1];
		System.arraycopy(cycle, 0, expanded, 0, cycle.length);
		expanded[cycle.length] = next;
		return canonicalOrder(expanded, legacyThreshold);
	}

	public static int[] replaceAt(int[] raw, int index, int value, int legacyThreshold) {
		int[] cycle = normalize(raw, legacyThreshold);
		if (index <= 0 || index >= cycle.length) {
			return cycle;
		}
		cycle[index] = clampThreshold(value);
		return canonicalOrder(cycle, legacyThreshold);
	}

	public static int[] deleteAt(int[] raw, int index, int legacyThreshold) {
		int[] cycle = normalize(raw, legacyThreshold);
		if (index <= 0 || index >= cycle.length) {
			return cycle;
		}
		ArrayList<Integer> next = new ArrayList<>();
		for (int i = 0; i < cycle.length; i++) {
			if (i != index) {
				next.add(cycle[i]);
			}
		}
		return normalize(toArray(next), legacyThreshold);
	}

	public static int[] move(int[] raw, int from, int to, int legacyThreshold) {
		int[] cycle = normalize(raw, legacyThreshold);
		if (from <= 0 || from >= cycle.length || to <= 0 || to >= cycle.length || from == to) {
			return cycle;
		}
		ArrayList<Integer> values = new ArrayList<>();
		for (int value : cycle) {
			values.add(value);
		}
		int moved = values.remove(from);
		values.add(to, moved);
		return normalize(toArray(values), legacyThreshold);
	}

	public static int activeThreshold(ModConfig cfg, int activeIndex) {
		if (cfg == null) {
			return SHOW_ALL;
		}
		int[] raw = cfg.hideWaypointCycleThresholds;
		int legacyThreshold = cfg.hideWaypointsDistanceThreshold;
		ResolvedCycle resolved = lastCycle;
		if (resolved == null || legacyThreshold != resolved.legacyThreshold() || !Arrays.equals(raw, resolved.raw())) {
			// Keep a snapshot so config edits in place also invalidate the render cache.
			int[] snapshot = raw == null ? null : raw.clone();
			resolved = new ResolvedCycle(snapshot, legacyThreshold, normalize(snapshot, legacyThreshold));
			lastCycle = resolved;
		}
		int[] cycle = resolved.thresholds();
		if (cycle.length == 0) {
			return SHOW_ALL;
		}
		int idx = Math.floorMod(activeIndex, cycle.length);
		return cycle[idx];
	}

	private record ResolvedCycle(int[] raw, int legacyThreshold, int[] thresholds) {
	}

	public static int nextIndex(ModConfig cfg, int currentIndex) {
		if (cfg == null) {
			return 0;
		}
		int[] cycle = normalize(cfg.hideWaypointCycleThresholds, cfg.hideWaypointsDistanceThreshold);
		if (cycle.length <= 0) {
			return 0;
		}
		return Math.floorMod(currentIndex + 1, cycle.length);
	}

	public static String label(int value) {
		if (value == SHOW_ALL) {
			return "Show All";
		}
		if (value == HIDE_ALL) {
			return "Hide All";
		}
		return "Show Within " + value;
	}

	public static int clampThreshold(int value) {
		if (value <= SHOW_ALL) {
			return SHOW_ALL;
		}
		if (value == HIDE_ALL) {
			return HIDE_ALL;
		}
		return Math.min(MAX_BLOCKS, value);
	}

	public static int highestWithin(int[] cycle) {
		int highest = 0;
		if (cycle != null) {
			for (int value : cycle) {
				if (value > highest) {
					highest = value;
				}
			}
		}
		return highest;
	}

	private static boolean contains(int[] values, int target) {
		if (values == null) {
			return false;
		}
		for (int value : values) {
			if (value == target) {
				return true;
			}
		}
		return false;
	}

	private static void ensureMinimumCycle(ArrayList<Integer> values) {
		if (values.size() == 1) {
			values.add(HIDE_ALL);
		}
	}

	private static int[] toArray(List<Integer> values) {
		int[] result = new int[values.size()];
		for (int i = 0; i < values.size(); i++) {
			result[i] = values.get(i);
		}
		return result;
	}
}
