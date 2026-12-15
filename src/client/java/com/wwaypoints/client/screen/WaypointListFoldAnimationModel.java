package com.wwaypoints.client.screen;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.Identifier;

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
		Map<String, Float> folderAnimProgress,
		Map<String, Boolean> folderAnimTargets,
		Set<String> foldedFolderIds,
		Map<String, Float> groupAnimProgress,
		Map<String, Boolean> groupAnimTargets,
		Set<String> foldedGroupIds
	) {
		if (entry == null) {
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
		Boolean previous = animTargets.put(id, open);
		Float raw = animProgress.get(id);
		if (raw == null) {
			animProgress.put(id, open ? 0.0f : 1.0f);
		} else if (previous != null && previous != open) {
			// Reverse from the same visible height when switching between the two cubic curves.
			float height = previous ? UiAnimations.easeOutCubic(raw) : UiAnimations.easeInCubic(raw);
			animProgress.put(id, open ? 1.0f - (float) Math.cbrt(1.0f - height) : (float) Math.cbrt(height));
		}
	}

	/** Folded IDs are the saved choice. Closing IDs only keep the children drawn during the transition. */
	static Set<String> setOpen(
		Set<String> ids, boolean open, Set<String> foldedIds, Set<String> closingIds,
		BiConsumer<String, Boolean> targetSetter
	) {
		Set<String> changed = new HashSet<>();
		for (String id : ids) {
			if (open ? foldedIds.remove(id) : foldedIds.add(id)) {
				if (open) closingIds.remove(id);
				else closingIds.add(id);
				targetSetter.accept(id, open);
				changed.add(id);
			}
		}
		return changed;
	}

	/** A closing container still has child rows until its last animation frame. */
	static boolean collapseForDrag(String id, Set<String> folded, Set<String> closing,
		Map<String, Boolean> targets, Map<String, Float> progress) {
		boolean hadChildren = folded.add(id);
		hadChildren |= closing.remove(id);
		targets.remove(id);
		progress.remove(id);
		return hadChildren;
	}

	static boolean advance(
		Map<String, Boolean> targets, Map<String, Float> progress, Set<String> closingIds, float step
	) {
		if (targets.isEmpty()) return false;
		boolean closed = false;
		var entries = targets.entrySet().iterator();
		while (entries.hasNext()) {
			var target = entries.next();
			String id = target.getKey();
			boolean open = target.getValue();
			float next = progress.getOrDefault(id, open ? 0.0f : 1.0f) + (open ? step : -step);
			if (open ? next >= 1.0f : next <= 0.0f) {
				entries.remove();
				progress.remove(id);
				closed |= closingIds.remove(id);
			} else {
				progress.put(id, next);
			}
		}
		return closed;
	}

	static Identifier folderIconTexture(
		String folderId,
		boolean folded,
		float easedProgress,
		Identifier closedIcon,
		Identifier openIcon,
		Identifier halfIcon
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

	static Identifier folderToggleIconTexture(
		Boolean targetOpen,
		Set<String> folderIds,
		Set<String> groupIds,
		Map<String, Boolean> folderAnimTargets,
		Map<String, Boolean> groupAnimTargets,
		Runnable clearToggleAnimationTracking,
		BooleanSupplier openSupplier,
		Identifier openIcon,
		Identifier closedIcon,
		Identifier halfIcon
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
}







