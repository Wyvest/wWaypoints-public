package com.wwaypoints.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class LanWorldProfileStoreTest {
	@TempDir Path directory;

	@BeforeEach void setUp() {
		ModPaths.setGameDirOverrideForTests(directory);
	}

	@AfterEach void tearDown() {
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test void unselectedIdentityDoesNotCreateRegistryOrFolder() throws Exception {
		assertNull(LanWorldProfileStore.selected("identity"));
		assertFalse(Files.exists(registry()));
		String selected = LanWorldProfileStore.createSeparate("identity");
		assertEquals(selected, LanWorldProfileStore.selected("identity"));
	}

	@Test void identityOwnsStableProfileRegardlessOfOldConnectionFolders() throws Exception {
		String identity = "authenticated-host:world-id";
		String expected = "lan_" + UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
		assertEquals(expected, LanWorldProfileStore.resolve(identity));
		write("192.168.1.5_12345", "minecraft_overworld.json", "[]");
		write("192.168.1.17_55555", "minecraft_overworld.json", "[]");
		assertEquals(expected, LanWorldProfileStore.resolve(identity));
		assertNotEquals(expected, LanWorldProfileStore.resolve("authenticated-host:another-world"));
		assertTrue(Files.readString(registry()).contains(identity));
	}

	@Test void explicitManagedAliasPersistsAndNeverMergesProfiles() throws Exception {
		String original = LanWorldProfileStore.resolve("first");
		write(original, "minecraft_overworld.json", "[1]");
		String other = LanWorldProfileStore.resolve("second");
		write(other, "minecraft_overworld.json", "[2]");
		assertEquals(original, LanWorldProfileStore.useExisting("second", original));
		assertEquals(original, LanWorldProfileStore.resolve("second"));
		assertEquals("[1]", Files.readString(profile(original).resolve("minecraft_overworld.json")));
		assertEquals("[2]", Files.readString(profile(other).resolve("minecraft_overworld.json")));
	}

	@Test void oldSaveCopiesEveryDimensionAndBackupWithoutChangingOriginals() throws Exception {
		String old = "192.168.1.5_12345";
		List<String> names = List.of("minecraft_overworld.json", "minecraft_the_nether.json",
			"minecraft_the_end.json.bak", "custom_moon.json", "minecraft_overworld.json.pre-v11.bak",
			"backups/minecraft_overworld.2026-09-13_12-00-00.json");
		for (int index = 0; index < names.size(); index++) write(old, names.get(index), "[" + index + "]");
		write(old, "notes.txt", "leave this behind");
		String copied = LanWorldProfileStore.useExisting("identity", old);
		assertTrue(LanWorldProfileStore.isManagedName(copied));
		assertEquals(copied, LanWorldProfileStore.resolve("identity"));
		for (String name : names) {
			assertArrayEquals(Files.readAllBytes(profile(old).resolve(name)), Files.readAllBytes(profile(copied).resolve(name)));
		}
		assertFalse(Files.exists(profile(copied).resolve("notes.txt")));
		String secondCopy = LanWorldProfileStore.useExisting("identity", old);
		assertNotEquals(copied, secondCopy);
		assertTrue(Files.exists(profile(copied).resolve(names.get(0))));
	}

	@Test void createsSeparateProfileWithoutOverwritingThePriorOne() throws Exception {
		String original = LanWorldProfileStore.resolve("identity");
		write(original, "minecraft_overworld.json", "[1]");
		String separate = LanWorldProfileStore.createSeparate("identity");
		assertNotEquals(original, separate);
		assertTrue(Files.isDirectory(profile(separate)));
		assertEquals(separate, LanWorldProfileStore.resolve("identity"));
		assertEquals("[1]", Files.readString(profile(original).resolve("minecraft_overworld.json")));
		assertFalse(Files.exists(profile(separate).resolve("minecraft_overworld.json")));
	}

	@Test void normalizesLegacyDimensionFilenamesOnlyInTheCopy() throws Exception {
		write("old", "overworld.json", "[1]");
		write("old", "nether.json.bak", "[2]");
		write("old", "backups/end.2026-09-13_12-00-00.json", "[3]");
		String copy = LanWorldProfileStore.useExisting("identity", "old");
		assertEquals("[1]", Files.readString(profile(copy).resolve("minecraft_overworld.json")));
		assertEquals("[2]", Files.readString(profile(copy).resolve("minecraft_the_nether.json.bak")));
		assertEquals("[3]", Files.readString(profile(copy).resolve("backups/minecraft_the_end.2026-09-13_12-00-00.json")));
		assertEquals("[1]", Files.readString(profile("old").resolve("overworld.json")));
	}

	@Test void listsOnlySortedDataDirectoriesIncludingBackupOnlySaves() throws Exception {
		write("z-address", "minecraft_overworld.json.bak", "[]");
		write("a-address", "backups/custom_moon.2026-09-13_12-00-00.json", "[]");
		write("notes", "readme.txt", "text");
		write(".lan-copy-incomplete", "minecraft_overworld.json", "[]");
		Files.createDirectories(profile("empty"));
		assertEquals(List.of(new LanWorldProfileStore.Profile("a-address", false, "a-address"),
			new LanWorldProfileStore.Profile("z-address", false, "z-address")), LanWorldProfileStore.listProfiles());
	}

	@Test void corruptPrimaryRecoversBackupAndPreservesRecoveryForFutureWrites() throws Exception {
		String original = LanWorldProfileStore.resolve("identity");
		LanWorldProfileStore.resolve("other");
		String goodBackup = Files.readString(backup());
		Files.writeString(registry(), "{broken");
		assertEquals(original, LanWorldProfileStore.resolve("identity"));
		assertEquals(goodBackup, Files.readString(registry()));
		LanWorldProfileStore.resolve("third");
		assertEquals(goodBackup, Files.readString(backup()));
	}

	@Test void missingPrimaryRecoversExistingBackup() throws Exception {
		String original = LanWorldProfileStore.resolve("identity");
		LanWorldProfileStore.resolve("other");
		Files.delete(registry());
		assertEquals(original, LanWorldProfileStore.resolve("identity"));
		assertTrue(Files.exists(registry()));
	}

	@Test void malformedRegistryNeverBecomesAnEmptyRegistry() throws Exception {
		Files.createDirectories(registry().getParent());
		for (String invalid : List.of("{broken", "null", "[]", "{} trailing", "{\"identity\":12}",
			"{\"identity\":\"../escape\"}", "{identity:'invalid'}")) {
			Files.writeString(registry(), invalid);
			assertThrows(IOException.class, () -> LanWorldProfileStore.resolve("identity"), invalid);
			assertThrows(IOException.class, () -> LanWorldProfileStore.createSeparate("identity"), invalid);
			assertEquals(invalid, Files.readString(registry()));
		}
	}

	@Test void unsafeUnknownAndEmptySourcesCannotBeBound() throws Exception {
		String original = LanWorldProfileStore.resolve("identity");
		Files.createDirectories(profile("empty"));
		for (String name : List.of("../escape", "..", ".", "C:\\outside", "unknown", "empty", "trailing.")) {
			assertThrows(IOException.class, () -> LanWorldProfileStore.useExisting("identity", name));
		}
		assertEquals(original, LanWorldProfileStore.resolve("identity"));
	}

	@Test void invalidRegistryDoesNotCopyLegacySource() throws Exception {
		write("old-address", "minecraft_overworld.json", "[]");
		Files.createDirectories(registry().getParent());
		Files.writeString(registry(), "broken");
		assertThrows(IOException.class, () -> LanWorldProfileStore.useExisting("identity", "old-address"));
		assertEquals(List.of(new LanWorldProfileStore.Profile("old-address", false, "old-address")), LanWorldProfileStore.listProfiles());
	}

	@Test void symlinkProfilesAndDimensionFilesAreNeverUsed() throws Exception {
		write("real-address", "minecraft_overworld.json", "[]");
		try {
			Files.createSymbolicLink(profile("linked-address"), profile("real-address"));
		} catch (IOException | UnsupportedOperationException | SecurityException unavailable) {
			assumeTrue(false, "Symbolic link creation unavailable on this host");
		}
		assertThrows(IOException.class, () -> LanWorldProfileStore.useExisting("identity", "linked-address"));
		Files.createDirectories(profile("linked-file"));
		Files.createSymbolicLink(profile("linked-file").resolve("minecraft_overworld.json"),
			profile("real-address").resolve("minecraft_overworld.json"));
		assertEquals(List.of(new LanWorldProfileStore.Profile("real-address", false, "real-address")), LanWorldProfileStore.listProfiles());
	}

	@Test void friendlyLabelsRoundTripWithoutRewritingUnchangedMetadata() throws Exception {
		String name = LanWorldProfileStore.createSeparate("identity");
		write(name, "minecraft_overworld.json", "[]");
		LanWorldProfileStore.rememberLabel(name, "  Alex's world  ");
		assertEquals(List.of(new LanWorldProfileStore.Profile(name, true, "Alex's world")), LanWorldProfileStore.listProfiles());
		Path metadata = profile(name).resolve("lan-profile.meta");
		var time = Files.getLastModifiedTime(metadata);
		LanWorldProfileStore.rememberLabel(name, "Alex's world");
		assertEquals(time, Files.getLastModifiedTime(metadata));
		assertFalse(Files.exists(profile(name).resolve("lan-profile.meta.bak")));
		LanWorldProfileStore.rememberLabel(name, "A".repeat(300));
		assertEquals("A".repeat(256), LanWorldProfileStore.listProfiles().get(0).displayName());
		assertEquals(name, LanWorldProfileStore.selected("identity"));
	}

	@Test void metadataNeverCountsAsDimensionDataAndCorruptionFallsBackToFolderName() throws Exception {
		String name = LanWorldProfileStore.createSeparate("identity");
		LanWorldProfileStore.rememberLabel(name, "World");
		LanWorldProfileStore.rememberLabel(name, "Another world");
		assertTrue(LanWorldProfileStore.listProfiles().isEmpty());
		write(name, "minecraft_overworld.json", "[]");
		Files.writeString(profile(name).resolve("lan-profile.meta"), "{broken");
		assertEquals(name, LanWorldProfileStore.listProfiles().get(0).displayName());
		write("old-address", "minecraft_overworld.json", "[]");
		write("old-address", "lan-profile.meta", "{\"name\":\"Ignored label\"}");
		assertEquals("old-address", LanWorldProfileStore.listProfiles().stream()
			.filter(item -> !item.managed()).findFirst().orElseThrow().displayName());
	}

	private Path registry() {
		return ModPaths.configDir().resolve("lan-world-profiles.json");
	}

	private Path backup() {
		return registry().resolveSibling("lan-world-profiles.json.bak");
	}

	private Path profile(String name) {
		return ModPaths.worldDir(ModPaths.WorldKind.SERVER, name);
	}

	private void write(String name, String file, String content) throws IOException {
		Path path = profile(name).resolve(file);
		Files.createDirectories(path.getParent());
		Files.writeString(path, content);
	}
}
