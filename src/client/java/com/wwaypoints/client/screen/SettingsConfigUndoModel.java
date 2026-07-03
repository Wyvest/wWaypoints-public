package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.BlockModelHighlightGeometry;
import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModConfig;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;

final class SettingsConfigUndoModel {
	private static final int DEFAULT_LIMIT = 80;
	private static final Map<SettingsScreen, SettingsConfigUndoModel> BY_SCREEN = new WeakHashMap<>();
	private final int limit;
	private final Deque<String> undoStack = new ArrayDeque<>();
	private final Deque<String> redoStack = new ArrayDeque<>();

	SettingsConfigUndoModel(int limit) {
		this.limit = Math.max(1, limit);
	}

	static void push(SettingsScreen screen, ModConfig cfg) {
		model(screen).push(cfg);
	}

	static boolean undo(SettingsScreen screen) {
		return restore(screen, model(screen).undo(WaypointsClient.getConfig()));
	}

	static boolean redo(SettingsScreen screen) {
		return restore(screen, model(screen).redo(WaypointsClient.getConfig()));
	}

	void push(ModConfig cfg) {
		String snapshot = snapshot(cfg);
		if (snapshot == null || snapshot.isBlank()) {
			return;
		}
		undoStack.push(snapshot);
		while (undoStack.size() > limit) {
			undoStack.removeLast();
		}
		redoStack.clear();
	}

	ModConfig undo(ModConfig current) {
		if (undoStack.isEmpty()) {
			return null;
		}
		String target = undoStack.pop();
		String currentSnapshot = snapshot(current);
		if (currentSnapshot != null && !currentSnapshot.isBlank()) {
			redoStack.push(currentSnapshot);
		}
		return ConfigStorage.fromJson(target);
	}

	ModConfig redo(ModConfig current) {
		if (redoStack.isEmpty()) {
			return null;
		}
		String target = redoStack.pop();
		String currentSnapshot = snapshot(current);
		if (currentSnapshot != null && !currentSnapshot.isBlank()) {
			undoStack.push(currentSnapshot);
		}
		return ConfigStorage.fromJson(target);
	}

	private static String snapshot(ModConfig cfg) {
		return ConfigStorage.toJson(cfg);
	}

	private static SettingsConfigUndoModel model(SettingsScreen screen) {
		return BY_SCREEN.computeIfAbsent(screen, ignored -> new SettingsConfigUndoModel(DEFAULT_LIMIT));
	}

	private static boolean restore(SettingsScreen screen, ModConfig cfg) {
		if (screen == null || cfg == null) {
			return false;
		}
		ModConfig current = WaypointsClient.getConfig();
		boolean blockModelChanged = current != null && current.useBlockModel != cfg.useBlockModel;
		WaypointsClient.applyConfig(cfg);
		if (blockModelChanged) {
			BlockModelHighlightGeometry.clearLastAirShapeCache();
			WaypointsClient.saveWaypoints();
		}
		screen.init();
		return true;
	}
}
