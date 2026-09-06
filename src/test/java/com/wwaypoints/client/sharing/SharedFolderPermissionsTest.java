package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharedFolderPermissionsTest {
	@Test void guestsNeedCurrentPermissionAndRevocationTakesEffectImmediately() {
		var access = new SharedFolderPermissions();
		assertFalse(access.canEdit("folder", false));
		assertTrue(access.canEdit("folder", true));
		assertTrue(access.update("folder", true));
		assertTrue(access.canEdit("folder", false));
		assertFalse(access.update("folder", true));
		assertTrue(access.update("folder", false));
		assertFalse(access.canEdit("folder", false));
		access.update("folder", true);
		access.clear();
		assertFalse(access.canEdit("folder", false));
	}
}
