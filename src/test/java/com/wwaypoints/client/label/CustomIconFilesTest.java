package com.wwaypoints.client.label;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
}
