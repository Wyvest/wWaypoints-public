package com.wwaypoints.client.label;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FailedIconsTest {
	@Test
	void aFailureLastsUntilTheFileChangesOrIsRefreshed() {
		FailedIcons failed = new FailedIcons();
		failed.add("broken.gif", 1L);
		assertTrue(failed.contains("broken.gif", 1L));
		assertFalse(failed.contains("broken.gif", 2L));
		failed.remove("broken.gif");
		assertFalse(failed.contains("broken.gif", 1L));
		failed.add("broken.gif", 1L);
		failed.clear();
		assertFalse(failed.contains("broken.gif", 1L));
	}

	@Test
	void onlyTheNewestFailuresAreKept() {
		FailedIcons failed = new FailedIcons();
		for (int i = 0; i <= FailedIcons.MAX; i++) failed.add(i + ".gif", 1L);
		assertFalse(failed.contains("0.gif", 1L));
		assertTrue(failed.contains("1.gif", 1L));
		assertTrue(failed.contains(FailedIcons.MAX + ".gif", 1L));
	}
}
