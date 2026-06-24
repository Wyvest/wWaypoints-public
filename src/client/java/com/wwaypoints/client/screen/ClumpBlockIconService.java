package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;

final class ClumpBlockIconService {
	private ClumpBlockIconService() {
	}

	static String majorityIconId(
		Collection<ClumpData.Member> members,
		Function<BlockPos, String> iconResolver
	) {
		Analysis analysis = analyze(members, null, iconResolver);
		String best = null;
		int bestCount = -1;
		for (Map.Entry<String, Integer> entry : analysis.counts.entrySet()) {
			if (entry.getValue() > bestCount) {
				best = entry.getKey();
				bestCount = entry.getValue();
			}
		}
		return best;
	}

	static ClumpIconChoice mostCommonIcon(
		Collection<ClumpData.Member> members,
		String currentIconId,
		Function<BlockPos, String> iconResolver,
		String defaultIconId,
		IntUnaryOperator tiePicker
	) {
		Analysis analysis = analyze(members, currentIconId, iconResolver);
		if (analysis.bestIds.isEmpty()) {
			return new ClumpIconChoice(defaultIconId, defaultIconId.equals(currentIconId));
		}
		String picked = analysis.bestIds.size() == 1
			? analysis.bestIds.getFirst()
			: analysis.bestIds.get(tiePicker.applyAsInt(analysis.bestIds.size()));
		return new ClumpIconChoice(picked, analysis.containsCurrent);
	}

	private static Analysis analyze(
		Collection<ClumpData.Member> members,
		String currentIconId,
		Function<BlockPos, String> iconResolver
	) {
		HashMap<String, Integer> counts = new HashMap<>();
		ArrayList<String> bestIds = new ArrayList<>();
		int bestCount = 0;
		boolean containsCurrent = false;
		if (members == null || iconResolver == null) {
			return new Analysis(counts, bestIds, false);
		}
		for (ClumpData.Member member : members) {
			if (member == null) {
				continue;
			}
			String iconId = iconResolver.apply(member.pos());
			if (iconId == null || iconId.isBlank()) {
				continue;
			}
			if (iconId.equals(currentIconId)) {
				containsCurrent = true;
			}
			int next = counts.getOrDefault(iconId, 0) + 1;
			counts.put(iconId, next);
			if (next > bestCount) {
				bestCount = next;
				bestIds.clear();
				bestIds.add(iconId);
			} else if (next == bestCount && !bestIds.contains(iconId)) {
				bestIds.add(iconId);
			}
		}
		return new Analysis(counts, bestIds, containsCurrent);
	}

	private record Analysis(
		Map<String, Integer> counts,
		ArrayList<String> bestIds,
		boolean containsCurrent
	) {
	}
}
