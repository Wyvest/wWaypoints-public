package com.wwaypoints.client;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class WaypointColors {
	public record Entry(String name, int rgb) {}

	public static final List<Entry> PRESET = List.of(
		new Entry("White", 0xFFFFFF),
		new Entry("Red", 0xFF5555),
		new Entry("Orange", 0xFFAA00),
		new Entry("Yellow", 0xFFFF55),
		new Entry("Green", 0x55FF55),
		new Entry("Aqua", 0x55FFFF),
		new Entry("Blue", 0x5555FF),
		new Entry("Purple", 0xAA55FF),
		new Entry("Pink", 0xFF55FF)
	);

	private WaypointColors() {
	}

	public static Entry findClosest(int rgb) {
		int base = rgb & 0xFFFFFF;
		Entry best = PRESET.getFirst();
		int bestDist = Integer.MAX_VALUE;
		for (Entry entry : PRESET) {
			int dist = distSq(base, entry.rgb());
			if (dist < bestDist) {
				bestDist = dist;
				best = entry;
			}
		}
		return best;
	}

	public static Entry next(int currentRgb) {
		if (PRESET.isEmpty()) {
			return new Entry("White", 0xFFFFFF);
		}
		int base = currentRgb & 0xFFFFFF;
		for (int i = 0; i < PRESET.size(); i++) {
			if ((PRESET.get(i).rgb() & 0xFFFFFF) == base) {
				return PRESET.get((i + 1) % PRESET.size());
			}
		}
		return PRESET.getFirst();
	}

	public static Entry randomDifferent(int currentRgb) {
		if (PRESET.isEmpty()) {
			return new Entry("White", 0xFFFFFF);
		}
		int base = currentRgb & 0xFFFFFF;
		if (PRESET.size() == 1) {
			return PRESET.getFirst();
		}

		Entry pick = PRESET.get(ThreadLocalRandom.current().nextInt(PRESET.size()));
		for (int attempts = 0; attempts < 8; attempts++) {
			if ((pick.rgb() & 0xFFFFFF) != base) {
				return pick;
			}
			pick = PRESET.get(ThreadLocalRandom.current().nextInt(PRESET.size()));
		}
		return pick;
	}

	private static int distSq(int a, int b) {
		int ar = (a >> 16) & 0xFF;
		int ag = (a >> 8) & 0xFF;
		int ab = a & 0xFF;
		int br = (b >> 16) & 0xFF;
		int bg = (b >> 8) & 0xFF;
		int bb = b & 0xFF;
		int dr = ar - br;
		int dg = ag - bg;
		int db = ab - bb;
		return dr * dr + dg * dg + db * db;
	}
}
