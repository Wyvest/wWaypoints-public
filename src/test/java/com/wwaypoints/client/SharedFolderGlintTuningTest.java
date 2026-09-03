package com.wwaypoints.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

class SharedFolderGlintTuningTest {
	@AfterEach
	void resetSessionTuning() {
		SharedFolderGlintTuning.setStrengthPercent(100);
		SharedFolderGlintTuning.setStyle(SharedFolderGlintTuning.Style.ENCHANTED);
	}

	@Test
	void exposesAllTemporaryStylesInCommandOrder() {
		assertEquals(List.of("enchanted", "aurora", "sparkles"), SharedFolderGlintTuning.styleNames());
	}

	@Test
	void parsesStylesWithoutPersistingConfiguration() {
		assertEquals(SharedFolderGlintTuning.Style.AURORA, SharedFolderGlintTuning.parseStyle("AURORA").orElseThrow());
		assertTrue(SharedFolderGlintTuning.parseStyle("unknown").isEmpty());

		SharedFolderGlintTuning.setStyle(SharedFolderGlintTuning.Style.SPARKLES);
		assertEquals(SharedFolderGlintTuning.Style.SPARKLES, SharedFolderGlintTuning.style());
	}
}
