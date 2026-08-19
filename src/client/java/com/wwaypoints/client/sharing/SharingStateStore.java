package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.wwaypoints.client.AtomicJsonFile;
import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class SharingStateStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private final Path path;
	private final Map<String, FolderState> folders = new HashMap<>();

	SharingStateStore() {
		this(FabricLoader.getInstance().getConfigDir().resolve("wwaypoints-sharing-state.json"));
	}

	SharingStateStore(Path path) {
		this.path = path;
		load();
	}

	synchronized List<FolderState> all() {
		return new ArrayList<>(folders.values());
	}

	synchronized FolderState get(String remoteId) {
		return folders.get(remoteId);
	}

	synchronized FolderState forLocalFolder(String localFolderId) {
		if (localFolderId == null) return null;
		for (FolderState state : folders.values()) {
			if (localFolderId.equals(state.localFolderId())) return state;
		}
		return null;
	}

	synchronized void put(FolderState state) {
		if (state == null || state.remoteId() == null || state.remoteId().isBlank()) return;
		folders.put(state.remoteId(), state);
		save();
	}

	synchronized void remove(String remoteId) {
		if (remoteId != null && folders.remove(remoteId) != null) save();
	}

	synchronized void removeAll(List<String> remoteIds) {
		boolean changed = false;
		for (String remoteId : remoteIds) changed |= folders.remove(remoteId) != null;
		if (changed) save();
	}

	private void load() {
		if (path == null || !Files.isRegularFile(path)) return;
		try (BufferedReader reader = Files.newBufferedReader(path)) {
			StoredState stored = GSON.fromJson(reader, StoredState.class);
			if (stored == null || stored.folders == null) return;
			for (FolderState state : stored.folders) {
				if (state != null && state.remoteId() != null && !state.remoteId().isBlank()) folders.put(state.remoteId(), state);
			}
		} catch (Exception ignored) {
			folders.clear();
		}
	}

	private void save() {
		AtomicJsonFile.write(path, GSON, new StoredState(new ArrayList<>(folders.values())));
	}

	private record StoredState(List<FolderState> folders) {
	}

	record FolderState(
		String remoteId,
		String localFolderId,
		String serverKey,
		String worldKey,
		String dimensionKey,
		long revision,
		String payloadHash,
		boolean owned
	) {
		FolderState withSnapshot(String localId, long nextRevision, String nextHash, boolean nextOwned) {
			return new FolderState(remoteId, localId, serverKey, worldKey, dimensionKey, nextRevision, nextHash, nextOwned);
		}
	}
}
