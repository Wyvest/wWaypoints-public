package com.wwaypoints.client.label;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomIconFilesTest {
	@Test
	void extensionMatchesExistingLastDotLowercaseRule() {
		assertEquals("png", CustomIconFiles.extension("Marker.PNG"));
		assertEquals("gif", CustomIconFiles.extension("folder.name/icon.gif"));
		assertEquals("", CustomIconFiles.extension("icon"));
		assertEquals("", CustomIconFiles.extension(null));
	}

	@Test
	void supportedImageNameUsesSharedCustomIconExtensions() {
		assertTrue(CustomIconFiles.isSupportedImageName("marker.png"));
		assertTrue(CustomIconFiles.isSupportedImageName("marker.JPEG"));
		assertTrue(CustomIconFiles.isSupportedImageName("marker.tga"));
		assertFalse(CustomIconFiles.isSupportedImageName("marker.webp"));
		assertFalse(CustomIconFiles.isSupportedImageName("marker"));
	}

	@Test
	void everyFileNameAndFrameHasItsOwnValidTexture() {
		var names = java.util.List.of("team flag.png", "team_flag.png", "Team flag.png", "team_0020flag.png", "图标.png", "图示.png", "a.gif");
		var paths = new java.util.HashSet<String>();
		for (String name : names) for (int frame : new int[]{0, 1, 11}) {
			String path = CustomIconFiles.texturePath(name, frame);
			assertTrue(path.matches("[a-z0-9_./-]+"), path);
			assertTrue(paths.add(path), path);
		}
	}

	@Test
	void importingATakenNameKeepsTheOldIconAndSavesTheNewOneUnderAFreeName(@TempDir Path root) throws IOException {
		Path icons = Files.createDirectory(root.resolve("icons"));
		Path downloads = Files.createDirectory(root.resolve("downloads"));
		Files.writeString(icons.resolve("marker.png"), "old");
		Path source = Files.writeString(downloads.resolve("marker.png"), "new");

		assertEquals("marker (2).png", CustomIconFiles.importImage(source, icons));
		assertEquals("marker (3).png", CustomIconFiles.importImage(source, icons));
		assertEquals("old", Files.readString(icons.resolve("marker.png")));
		assertEquals("new", Files.readString(icons.resolve("marker (2).png")));
		assertTrue(CustomIconFiles.isLocalImageFilename("marker (2).png"));
	}

	@Test
	void builtInIconNamesCountAsTaken(@TempDir Path root) throws IOException {
		Path icons = Files.createDirectory(root.resolve("icons"));
		Path source = Files.writeString(root.resolve("AutoPick.PNG"), "mine");

		assertEquals("AutoPick (2).PNG", CustomIconFiles.importImage(source, icons));
		assertFalse(Files.exists(icons.resolve("AutoPick.PNG")));
		assertNull(CustomIconFiles.bundledPath("AutoPick (2).PNG"));
		assertEquals(CustomIconFiles.bundledPath("supply_drop.png"), CustomIconFiles.bundledPath("Supply_Drop.png"));
	}

	@Test
	void importKeepsAFreeNameAndIgnoresFilesThatAreNotImages(@TempDir Path root) throws IOException {
		Path icons = Files.createDirectory(root.resolve("icons"));
		Path source = Files.writeString(root.resolve("team.flag.gif"), "image");

		assertEquals("team.flag.gif", CustomIconFiles.importImage(source, icons));
		assertNull(CustomIconFiles.importImage(Files.writeString(root.resolve("notes.txt"), "text"), icons));
		assertNull(CustomIconFiles.importImage(root.resolve("missing.png"), icons));
		assertNull(CustomIconFiles.importImage(null, icons));
		assertEquals("team.flag.gif", CustomIconFiles.importImage(icons.resolve("team.flag.gif"), icons));
		try (var saved = Files.list(icons)) {
			assertEquals(1, saved.count(), "An icon already in the folder is not copied again");
		}
	}
}
