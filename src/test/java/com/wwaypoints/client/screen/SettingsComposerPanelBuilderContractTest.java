package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsComposerPanelBuilderContractTest {
	private static final Path SOURCE =
		Path.of("src/client/java/com/wwaypoints/client/screen/SettingsComposerPanelBuilder.java");

	@Test
	void searchIndexReturnsBeforeAnyComposerStatePreparation() throws IOException {
		String source = Files.readString(SOURCE);
		int method = source.indexOf("static void buildLabelComposerPage(");
		int searchGuard = source.indexOf("if (screen.searchIndexingMode)", method);
		int addEntries = source.indexOf("screen.buildLabelComposerSearchIndex();", searchGuard);
		int earlyReturn = source.indexOf("return;", addEntries);
		int prepareComposition = source.indexOf("cfg.ensureLabelComposition();", method);
		int prepareElements = source.indexOf("screen.composerEnsureAllElements(cfg);", method);

		assertTrue(method >= 0 && searchGuard > method && addEntries > searchGuard
			&& earlyReturn > addEntries && prepareComposition > earlyReturn && prepareElements > earlyReturn,
			"search indexing must collect Label Stylist entries and return before mutable composer preparation");
	}
}
