package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.BlockModelHighlightGeometry;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.sharing.ReceivedLabelAppearance;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;

/** Undo for the settings that support it. Each step holds one setting, so others keep their current value. */
final class SettingsConfigUndoModel {
	private static final int DEFAULT_LIMIT = 80;
	private static final Map<SettingsScreen, SettingsConfigUndoModel> BY_SCREEN = new WeakHashMap<>();
	private final int limit;
	private final Deque<Step> undoStack = new ArrayDeque<>();
	private final Deque<Step> redoStack = new ArrayDeque<>();

	enum Setting {
		USE_BLOCK_MODEL,
		RECEIVED_LABEL_APPEARANCE;

		private Step capture(ModConfig cfg) {
			return new Step(this, this == USE_BLOCK_MODEL ? (Object)cfg.useBlockModel : cfg.receivedLabelAppearance);
		}
	}

	private record Step(Setting setting, Object value) {
		void applyTo(ModConfig cfg) {
			switch (setting) {
				case USE_BLOCK_MODEL -> cfg.useBlockModel = (Boolean)value;
				case RECEIVED_LABEL_APPEARANCE -> cfg.receivedLabelAppearance = (ReceivedLabelAppearance)value;
			}
		}
	}

	SettingsConfigUndoModel(int limit) {
		this.limit = Math.max(1, limit);
	}

	/** Call before changing the setting. */
	static void push(SettingsScreen screen, ModConfig cfg, Setting setting) {
		model(screen).push(cfg, setting);
	}

	static boolean undo(SettingsScreen screen) {
		return restore(screen, model(screen).undo(WaypointsClient.getConfig()));
	}

	static boolean redo(SettingsScreen screen) {
		return restore(screen, model(screen).redo(WaypointsClient.getConfig()));
	}

	void push(ModConfig cfg, Setting setting) {
		if (cfg == null) {
			return;
		}
		undoStack.push(setting.capture(cfg));
		while (undoStack.size() > limit) {
			undoStack.removeLast();
		}
		redoStack.clear();
	}

	/** The setting that was put back, or null when there is nothing to undo. */
	Setting undo(ModConfig current) {
		return move(undoStack, redoStack, current);
	}

	Setting redo(ModConfig current) {
		return move(redoStack, undoStack, current);
	}

	private static Setting move(Deque<Step> from, Deque<Step> to, ModConfig cfg) {
		if (cfg == null || from.isEmpty()) {
			return null;
		}
		Step step = from.pop();
		to.push(step.setting().capture(cfg));
		step.applyTo(cfg);
		return step.setting();
	}

	private static SettingsConfigUndoModel model(SettingsScreen screen) {
		return BY_SCREEN.computeIfAbsent(screen, ignored -> new SettingsConfigUndoModel(DEFAULT_LIMIT));
	}

	private static boolean restore(SettingsScreen screen, Setting restored) {
		if (screen == null || restored == null) {
			return false;
		}
		WaypointsClient.saveConfig();
		if (restored == Setting.USE_BLOCK_MODEL) {
			BlockModelHighlightGeometry.clearLastAirShapeCache();
			WaypointsClient.saveWaypoints();
		}
		screen.init();
		return true;
	}
}
