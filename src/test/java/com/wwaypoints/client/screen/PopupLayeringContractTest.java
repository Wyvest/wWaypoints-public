package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class PopupLayeringContractTest {
	private static final Path SCREEN_PACKAGE = Path.of("src/client/java/com/wwaypoints/client/screen");

	@Test
	void independentFactoryResetPopupStartsAboveSettingsBatches() throws IOException {
		assertOverlayBeforeFill("SettingsFactoryResetPopup.java", "void render(SettingsScreen");
	}

	@Test
	void sharedImportPopupStartsAboveItsParentBatches() throws IOException {
		assertOverlayBeforeFill("ImportDropModalUi.java", "static void render(");
	}

	@Test
	void presetLibraryPopupsStartAboveLibraryBatches() throws IOException {
		assertOverlayBeforeFill("PresetLibraryRenderer.java", "void renderCreateFromView(");
		assertOverlayBeforeFill("PresetLibraryRenderer.java", "void renderImportModal(");
		assertOverlayBeforeFill("PresetLibraryRenderer.java", "void renderDuplicatePresetModal(");
	}

	@Test
	void presetDeletionUsesTheHostedPopupLayer() throws IOException {
		String library = Files.readString(SCREEN_PACKAGE.resolve("PresetLibraryScreen.java"));
		assertTrue(library.contains("ScreenPopupHost.open(popupParent, new PresetDeleteConfirmScreen("));
		assertOverlayBeforeFill("ScreenPopupHost.java", "public void render(GuiGraphics");
	}

	@Test
	void presetLibraryBlockPropertiesUsesTheHostedPopupLayer() throws IOException {
		String rows = Files.readString(SCREEN_PACKAGE.resolve("PresetLibraryMyPresetRows.java"));
		assertTrue(rows.contains("ScreenPopupHost.open(parent, new PresetBlockPropertiesScreen"));
		assertOverlayBeforeFill("ScreenPopupHost.java", "public void render(GuiGraphics");
	}

	private static void assertOverlayBeforeFill(String file, String method) throws IOException {
		String source = Files.readString(SCREEN_PACKAGE.resolve(file));
		int methodStart = source.indexOf(method);
		int overlay = source.indexOf("GuiCompat.beginOverlay(", methodStart);
		int fill = source.indexOf(".fill(", methodStart);
		assertTrue(methodStart >= 0 && overlay > methodStart && overlay < fill,
			() -> file + " must begin an independent layer before drawing its popup backdrop");
	}
}
