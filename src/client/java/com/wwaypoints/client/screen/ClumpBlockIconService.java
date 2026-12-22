package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import net.minecraft.core.BlockPos;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

final class ClumpBlockIconService {
	private ClumpBlockIconService() {
	}

	static String majorityIconId(
		Collection<ClumpData.Member> members,
		Function<BlockPos, String> iconResolver
	) {
		Map<String, Integer> counts = countIcons(members, iconResolver);
		String best = null;
		int bestCount = -1;
		for (Map.Entry<String, Integer> entry : counts.entrySet()) {
			if (entry.getValue() > bestCount) {
				best = entry.getKey();
				bestCount = entry.getValue();
			}
		}
		return best;
	}

	private static Map<String, Integer> countIcons(
		Collection<ClumpData.Member> members,
		Function<BlockPos, String> iconResolver
	) {
		HashMap<String, Integer> counts = new HashMap<>();
		if (members == null || iconResolver == null) {
			return counts;
		}
		for (ClumpData.Member member : members) {
			if (member == null) {
				continue;
			}
			String iconId = iconResolver.apply(member.pos());
			if (iconId == null || iconId.isBlank()) {
				continue;
			}
			counts.put(iconId, counts.getOrDefault(iconId, 0) + 1);
		}
		return counts;
	}
}
