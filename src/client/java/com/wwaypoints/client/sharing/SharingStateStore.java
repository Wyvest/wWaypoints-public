package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.wwaypoints.client.AtomicJsonFile;
import com.wwaypoints.client.compat.LoaderPlatform;

import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class SharingStateStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private final Path path;
	private final Map<String, FolderState> folders = new HashMap<>();
	private final Set<String> released = new HashSet<>();
	private String accountUsername = "";

	SharingStateStore() {
		this(LoaderPlatform.configFolder().resolve("wwaypoints-sharing-state.json"));
	}

	SharingStateStore(Path path) {
		this.path = path;
		load();
	}

	synchronized List<FolderState> all() {
		return folders.values().stream().filter(this::selected).toList();
	}

	synchronized FolderState get(String remoteId) {
		return folders.get(key(accountUsername, remoteId));
	}

	synchronized FolderState forLocalFolder(String localFolderId) {
		if (localFolderId == null) return null;
		for (FolderState state : folders.values()) {
			if (!selected(state)) continue;
			if (localFolderId.equals(state.localFolderId())) return state;
		}
		return null;
	}

	synchronized void put(FolderState state) {
		if (state == null || state.remoteId() == null || state.remoteId().isBlank()) return;
		FolderState scoped = state.accountUsername() == null || state.accountUsername().isBlank()
			? state.withAccount(accountUsername) : state;
		folders.put(key(scoped.accountUsername(), scoped.remoteId()), scoped);
		save();
	}

	synchronized void remove(String remoteId) {
		if (remoteId != null && release(remoteId)) save();
	}

	synchronized void removeAll(List<String> remoteIds) {
		boolean changed = false;
		for (String remoteId : remoteIds) changed |= release(remoteId);
		if (changed) save();
	}

	private boolean release(String remoteId) {
		FolderState state = folders.remove(key(accountUsername, remoteId));
		if (state != null) released.add(syncedKey(state.localFolderId(), state.payloadHash()));
		return state != null;
	}

	/** Whether this is exactly what the cloud last had, for a folder left this session or linked by any account. */
	synchronized boolean unchangedSinceSync(String localFolderId, String hash) {
		return released.contains(syncedKey(localFolderId, hash)) || folders.values().stream()
			.anyMatch(state -> syncedKey(state.localFolderId(), state.payloadHash()).equals(syncedKey(localFolderId, hash)));
	}

	private static String syncedKey(String localFolderId, String hash) { return localFolderId + "\u0000" + hash; }

	synchronized void selectAccount(String username) {
		accountUsername = normalize(username);
	}

	/** Legacy links are claimed only after this account receives the remote ID authoritatively. */
	synchronized void claimLegacy(String remoteId) {
		if (accountUsername.isBlank() || remoteId == null) return;
		FolderState legacy = folders.remove(key("", remoteId));
		if (legacy == null) return;
		FolderState scoped = legacy.withAccount(accountUsername);
		folders.put(key(accountUsername, remoteId), scoped);
		save();
	}

	private void load() {
		if (path == null) return;
		if (!load(path)) load(path.resolveSibling(path.getFileName() + ".bak"));
	}

	private boolean load(Path candidate) {
		if (!Files.isRegularFile(candidate)) return false;
		try (BufferedReader reader = Files.newBufferedReader(candidate)) {
			StoredState stored = GSON.fromJson(reader, StoredState.class);
			if (stored == null || stored.folders == null) return false;
			for (FolderState state : stored.folders) {
				if (state != null && state.remoteId() != null && !state.remoteId().isBlank())
					folders.put(key(state.accountUsername(), state.remoteId()), state);
			}
			return true;
		} catch (Exception ignored) {
			folders.clear();
			return false;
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
		boolean owned,
		String accountUsername
	) {
		FolderState(String remoteId, String localFolderId, String serverKey, String worldKey, String dimensionKey,
			long revision, String payloadHash, boolean owned) {
			this(remoteId, localFolderId, serverKey, worldKey, dimensionKey, revision, payloadHash, owned, "");
		}
		FolderState withSnapshot(String localId, long nextRevision, String nextHash, boolean nextOwned) {
			return new FolderState(remoteId, localId, serverKey, worldKey, dimensionKey, nextRevision, nextHash, nextOwned, accountUsername);
		}
		FolderState withAccount(String value) {
			return new FolderState(remoteId, localFolderId, serverKey, worldKey, dimensionKey, revision, payloadHash, owned, normalize(value));
		}
	}

	private boolean selected(FolderState state) { return normalize(state.accountUsername()).equals(accountUsername); }
	private static String key(String account, String remoteId) { return normalize(account) + "\u0000" + remoteId; }
	private static String normalize(String value) { return value == null ? "" : value.trim().toLowerCase(java.util.Locale.ROOT); }
}
