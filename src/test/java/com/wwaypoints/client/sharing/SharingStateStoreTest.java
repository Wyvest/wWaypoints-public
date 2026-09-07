package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SharingStateStoreTest {
	@TempDir Path tempDir;

	@Test
	void remoteMappingsAreScopedToTheMinecraftAccount() {
		Path path = tempDir.resolve("sharing.json");
		SharingStateStore store = new SharingStateStore(path);
		store.selectAccount("Alice");
		store.put(folder("remote", "alice-local"));
		store.selectAccount("Bob");
		assertNull(store.get("remote"));
		store.put(folder("remote", "bob-local"));

		SharingStateStore restored = new SharingStateStore(path);
		restored.selectAccount("ALICE");
		assertEquals("alice-local", restored.get("remote").localFolderId());
		restored.selectAccount("bob");
		assertEquals("bob-local", restored.get("remote").localFolderId());
	}

	@Test
	void legacyMappingIsClaimedOnlyAfterAnAuthoritativeRemoteMatch() {
		SharingStateStore store = new SharingStateStore(tempDir.resolve("legacy.json"));
		store.put(folder("remote", "legacy-local"));
		store.selectAccount("Alice");
		assertNull(store.get("remote"));

		store.claimLegacy("remote");
		assertEquals("legacy-local", store.get("remote").localFolderId());
		store.selectAccount("");
		assertNull(store.get("remote"));
	}

	private static SharingStateStore.FolderState folder(String remote, String local) {
		return new SharingStateStore.FolderState(remote, local, "server", "world", "dimension", 1L, "hash", true);
	}
}
