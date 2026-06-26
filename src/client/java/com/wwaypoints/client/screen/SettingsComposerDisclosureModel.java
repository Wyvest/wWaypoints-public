package com.wwaypoints.client.screen;

import java.util.Map;

final class SettingsComposerDisclosureModel {
	private SettingsComposerDisclosureModel() {
	}

	static String key(String kind, String property) {
		String k = kind != null && !kind.isBlank() ? kind : "global";
		String p = property != null && !property.isBlank() ? property : "group";
		return k + ":" + p;
	}

	static float progress(Map<String, ComposerDisclosureState> states, String key, boolean expanded) {
		if (key == null || key.isBlank()) {
			return expanded ? 1.0F : 0.0F;
		}
		ComposerDisclosureState state = states.get(key);
		if (state == null) {
			state = new ComposerDisclosureState(expanded ? 1.0F : 0.0F);
			states.put(key, state);
		} else if (!state.active && state.targetExpanded != expanded) {
			state.progress = expanded ? 1.0F : 0.0F;
			state.startProgress = state.progress;
			state.targetProgress = state.progress;
			state.targetExpanded = expanded;
		}
		return state.progress;
	}

	static void startAnimation(Map<String, ComposerDisclosureState> states, String key, boolean expanded) {
		if (key == null || key.isBlank()) {
			return;
		}
		if (!UiAnimations.enabled()) {
			ComposerDisclosureState state = states.get(key);
			if (state == null) {
				state = new ComposerDisclosureState(expanded ? 1.0F : 0.0F);
				states.put(key, state);
			}
			state.progress = expanded ? 1.0F : 0.0F;
			state.startProgress = state.progress;
			state.targetProgress = state.progress;
			state.targetExpanded = expanded;
			state.active = false;
			return;
		}
		long now = System.currentTimeMillis();
		ComposerDisclosureState state = states.get(key);
		float current = state != null ? state.current(now) : (expanded ? 0.0F : 1.0F);
		if (state == null) {
			state = new ComposerDisclosureState(current);
			states.put(key, state);
		}
		state.startProgress = current;
		state.progress = current;
		state.targetProgress = expanded ? 1.0F : 0.0F;
		state.targetExpanded = expanded;
		state.startMs = now;
		state.active = Math.abs(state.targetProgress - state.startProgress) > 0.001F;
	}

	static boolean updateAnimations(boolean activePage, Map<String, ComposerDisclosureState> states) {
		if (!activePage || states.isEmpty()) {
			return false;
		}
		if (!UiAnimations.enabled()) {
			boolean changed = false;
			for (ComposerDisclosureState state : states.values()) {
				if (state.active) {
					state.progress = state.targetProgress;
					state.startProgress = state.targetProgress;
					state.active = false;
					changed = true;
				}
			}
			return changed;
		}
		long now = System.currentTimeMillis();
		boolean changed = false;
		for (ComposerDisclosureState state : states.values()) {
			if (state.active) {
				float before = state.progress;
				state.progress = state.current(now);
				if (Math.abs(before - state.progress) > 0.001F) {
					changed = true;
				}
				if (now - state.startMs >= ComposerDisclosureState.DURATION_MS) {
					state.progress = state.targetProgress;
					state.active = false;
					changed = true;
				}
			}
		}
		return changed;
	}

	static EndResult endGroup(
		Map<String, ComposerDisclosureState> states,
		Map<String, ComposerDisclosureClip> clips,
		String key,
		int startY,
		int fullY,
		boolean expanded,
		int scrollContentBottom
	) {
		float progress = progress(states, key, expanded);
		int animatedBottom = startY + Math.round(Math.max(0, fullY - startY) * progress);
		clips.put(key, new ComposerDisclosureClip(startY, fullY, animatedBottom));
		return new EndResult(animatedBottom, Math.max(scrollContentBottom, animatedBottom));
	}

	record EndResult(int animatedBottom, int scrollContentBottom) {
	}
}







