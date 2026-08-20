package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;

final class WaypointListFoldAnimationModel {
	private WaypointListFoldAnimationModel() {
	}

	static float progress(String id, Map<String, Float> animProgress, Set<String> foldedIds) {
		if (id == null) {
			return 1.0f;
		}
		Float p = animProgress.get(id);
		if (p != null) {
			return p;
		}
		return foldedIds.contains(id) ? 0.0f : 1.0f;
	}

	static float easedProgress(String id, Map<String, Float> animProgress, Map<String, Boolean> animTargets, Set<String> foldedIds) {
		float raw = progress(id, animProgress, foldedIds);
		Boolean target = animTargets.get(id);
		if (target == null) {
			return raw;
		}
		return target ? UiAnimations.easeOutCubic(raw) : UiAnimations.easeInCubic(raw);
	}

	static float entryProgress(
		ListEntry entry,
		boolean animationsEnabled,
		Map<String, Float> folderAnimProgress,
		Map<String, Boolean> folderAnimTargets,
		Set<String> foldedFolderIds,
		Map<String, Float> groupAnimProgress,
		Map<String, Boolean> groupAnimTargets,
		Set<String> foldedGroupIds
	) {
		if (!animationsEnabled || entry == null) {
			return 1.0f;
		}
		float progress = 1.0f;
		if (entry.folderId != null && !entry.folderHeader) {
			progress = Math.min(progress, easedProgress(entry.folderId, folderAnimProgress, folderAnimTargets, foldedFolderIds));
		}
		if (entry.groupId != null && !entry.groupHeader) {
			progress = Math.min(progress, easedProgress(entry.groupId, groupAnimProgress, groupAnimTargets, foldedGroupIds));
		}
		return progress;
	}

	static void setTarget(String id, boolean open, Map<String, Boolean> animTargets, Map<String, Float> animProgress) {
		if (id == null) {
			return;
		}
		animTargets.put(id, open);
		if (!animProgress.containsKey(id)) {
			animProgress.put(id, open ? 0.0f : 1.0f);
		}
	}

	static UpdateResult updateAnimations(
		boolean animationsEnabled,
		Map<String, Float> folderAnimProgress,
		Map<String, Boolean> folderAnimTargets,
		Set<String> foldedFolderIds,
		Set<String> closingFolderIds,
		Map<String, Float> groupAnimProgress,
		Map<String, Boolean> groupAnimTargets,
		Set<String> foldedGroupIds,
		Set<String> closingGroupIds,
		boolean rebuildPending,
		long lastUpdateMs,
		Runnable persistFoldedFolders,
		Runnable persistFoldedGroups,
		Runnable clearToggleAnimationTracking
	) {
		if (!animationsEnabled) {
			for (String id : new ArrayList<>(folderAnimTargets.keySet())) {
				Boolean open = folderAnimTargets.get(id);
				if (Boolean.FALSE.equals(open)) {
					foldedFolderIds.add(id);
					closingFolderIds.remove(id);
					persistFoldedFolders.run();
				}
				folderAnimProgress.remove(id);
			}
			for (String id : new ArrayList<>(groupAnimTargets.keySet())) {
				Boolean open = groupAnimTargets.get(id);
				if (Boolean.FALSE.equals(open)) {
					foldedGroupIds.add(id);
					closingGroupIds.remove(id);
				}
				groupAnimProgress.remove(id);
			}
			if (!folderAnimTargets.isEmpty() || !groupAnimTargets.isEmpty()) {
				rebuildPending = true;
			}
			folderAnimTargets.clear();
			groupAnimTargets.clear();
			clearToggleAnimationTracking.run();
			return new UpdateResult(System.currentTimeMillis(), rebuildPending);
		}
		long now = System.currentTimeMillis();
		if (lastUpdateMs == 0L) {
			return new UpdateResult(now, rebuildPending);
		}
		long elapsed = now - lastUpdateMs;
		if (elapsed <= 0L) {
			return new UpdateResult(lastUpdateMs, rebuildPending);
		}
		float step = Math.min(1.0f, elapsed / 140.0f);
		rebuildPending = updateTargets(
			folderAnimTargets,
			folderAnimProgress,
			closingFolderIds,
			foldedFolderIds,
			step,
			rebuildPending,
			persistFoldedFolders
		);
		rebuildPending = updateTargets(
			groupAnimTargets,
			groupAnimProgress,
			closingGroupIds,
			foldedGroupIds,
			step,
			rebuildPending,
			persistFoldedGroups
		);
		return new UpdateResult(now, rebuildPending);
	}

	private static boolean updateTargets(
		Map<String, Boolean> animTargets,
		Map<String, Float> animProgress,
		Set<String> closingIds,
		Set<String> foldedIds,
		float step,
		boolean rebuildPending,
		Runnable persistFolded
	) {
		if (animTargets.isEmpty()) {
			return rebuildPending;
		}
		List<String> ids = new ArrayList<>(animTargets.keySet());
		for (String id : ids) {
			Boolean open = animTargets.get(id);
			if (open == null) {
				animTargets.remove(id);
				continue;
			}
			float p = animProgress.getOrDefault(id, open ? 0.0f : 1.0f);
			p += (open ? 1.0f : -1.0f) * step;
			p = net.minecraft.util.Mth.clamp(p, 0.0f, 1.0f);
			animProgress.put(id, p);
			if ((open && p >= 1.0f) || (!open && p <= 0.0f)) {
				animTargets.remove(id);
				if (!open) {
					if (closingIds.remove(id)) {
						foldedIds.add(id);
						persistFolded.run();
						rebuildPending = true;
					}
					animProgress.remove(id);
				}
			}
		}
		return rebuildPending;
	}

	static Set<String> startClosing(
		Set<String> ids,
		Set<String> foldedIds,
		Set<String> closingIds,
		BiConsumer<String, Boolean> targetSetter
	) {
		Set<String> animatedIds = new HashSet<>();
		for (String id : ids) {
			if (!foldedIds.contains(id) || closingIds.contains(id)) {
				closingIds.add(id);
				targetSetter.accept(id, false);
				animatedIds.add(id);
			}
		}
		return animatedIds;
	}

	static Set<String> startOpening(
		Set<String> ids,
		Set<String> foldedIds,
		Set<String> closingIds,
		BiConsumer<String, Boolean> targetSetter
	) {
		Set<String> animatedIds = new HashSet<>();
		foldedIds.removeAll(ids);
		closingIds.removeAll(ids);
		for (String id : ids) {
			targetSetter.accept(id, true);
			animatedIds.add(id);
		}
		return animatedIds;
	}

	static ResourceLocation folderIconTexture(
		String folderId,
		boolean folded,
		float easedProgress,
		ResourceLocation closedIcon,
		ResourceLocation openIcon,
		ResourceLocation halfIcon
	) {
		if (folderId == null) {
			return folded ? closedIcon : openIcon;
		}
		if (easedProgress <= 0.15f) {
			return closedIcon;
		}
		if (easedProgress >= 0.85f) {
			return openIcon;
		}
		return halfIcon;
	}

	static boolean toggleAnimationActive(
		Boolean targetOpen,
		Set<String> folderIds,
		Set<String> groupIds,
		Map<String, Boolean> folderAnimTargets,
		Map<String, Boolean> groupAnimTargets
	) {
		if (targetOpen == null) {
			return false;
		}
		folderIds.removeIf(id -> !targetOpen.equals(folderAnimTargets.get(id)));
		groupIds.removeIf(id -> !targetOpen.equals(groupAnimTargets.get(id)));
		return !folderIds.isEmpty() || !groupIds.isEmpty();
	}

	static ResourceLocation folderToggleIconTexture(
		Boolean targetOpen,
		Set<String> folderIds,
		Set<String> groupIds,
		Map<String, Boolean> folderAnimTargets,
		Map<String, Boolean> groupAnimTargets,
		Runnable clearToggleAnimationTracking,
		BooleanSupplier openSupplier,
		ResourceLocation openIcon,
		ResourceLocation closedIcon,
		ResourceLocation halfIcon
	) {
		if (targetOpen != null) {
			if (toggleAnimationActive(targetOpen, folderIds, groupIds, folderAnimTargets, groupAnimTargets)) {
				return halfIcon;
			}
			clearToggleAnimationTracking.run();
		}
		return openSupplier.getAsBoolean() ? openIcon : closedIcon;
	}

	static Boolean setToggleAnimationTracking(
		Set<String> targetFolderIds,
		Set<String> targetGroupIds,
		Set<String> folderIds,
		Set<String> groupIds,
		boolean open
	) {
		targetFolderIds.clear();
		targetGroupIds.clear();
		if (folderIds != null) {
			targetFolderIds.addAll(folderIds);
		}
		if (groupIds != null) {
			targetGroupIds.addAll(groupIds);
		}
		if (targetFolderIds.isEmpty() && targetGroupIds.isEmpty()) {
			return null;
		}
		return open;
	}

	static void clearToggleAnimationTracking(Set<String> folderIds, Set<String> groupIds) {
		folderIds.clear();
		groupIds.clear();
	}

	record UpdateResult(long lastUpdateMs, boolean rebuildPending) {
	}
}







