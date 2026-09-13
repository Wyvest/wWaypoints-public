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

	@Test void corruptPrimaryRecoversBindingsFromAtomicBackup() throws Exception {
		Path path = tempDir.resolve("sharing.json");
		SharingStateStore store = new SharingStateStore(path);
		store.selectAccount("Alice");
		store.put(folder("remote", "local"));
		store.put(folder("second", "local-2"));
		java.nio.file.Files.writeString(path, "{ interrupted");
		SharingStateStore restored = new SharingStateStore(path);
		restored.selectAccount("Alice");
		assertEquals("local", restored.get("remote").localFolderId());
	}

	@Test void repeatedRevisionsAndRestartsDoNotAccumulateBindings() {
		Path path = tempDir.resolve("sharing.json");
		for (int revision = 1; revision <= 100; revision++) {
			SharingStateStore store = new SharingStateStore(path);
			store.selectAccount("Alice");
			store.put(folder("remote", "local").withSnapshot("local", revision, "hash-" + revision, true));
			assertEquals(1, store.all().size());
			assertEquals(revision, store.get("remote").revision());
		}
	}
}
