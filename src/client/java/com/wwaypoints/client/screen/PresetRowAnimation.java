package com.wwaypoints.client.screen;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Reorder positions in content space, independent of viewport scrolling. */
final class PresetRowAnimation {
	private final Map<String, Double> positions = new HashMap<>();

	void advance(String id, int target, boolean animated) {
		if (id == null) return;
		double current = positions.getOrDefault(id, (double)target);
		double next = animated ? current + (target - current) * 0.14 : target;
		positions.put(id, Math.abs(next - target) < 0.35 ? target : next);
	}

	double screenY(String id, int target, int viewportTop, double scroll) {
		return viewportTop + positions.getOrDefault(id, (double)target) - Math.round(scroll);
	}

	void retainIds(Set<String> ids) {
		positions.keySet().retainAll(ids);
	}
}
