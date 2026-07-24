package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsComposerPropsCoordinatorTest {
	@Test
	void viewportIntersectionUsesHalfOpenBounds() {
		assertFalse(SettingsComposerPropsCoordinator.intersectsViewport(80, 20, 100, 200));
		assertFalse(SettingsComposerPropsCoordinator.intersectsViewport(200, 20, 100, 200));
		assertTrue(SettingsComposerPropsCoordinator.intersectsViewport(81, 20, 100, 200));
		assertTrue(SettingsComposerPropsCoordinator.intersectsViewport(199, 20, 100, 200));
	}
}
