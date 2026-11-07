package com.wwaypoints.client.screen;

import com.wwaypoints.client.NotificationPreferences;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NotificationPreviewTest {
	@Test void everyCategoryVariesWithoutImmediateRepeats() {
		for (var category : NotificationPreferences.Category.values()) {
			var seen = new HashSet<String>();
			NotificationPreview.Sample previous = null;
			for (int i = 0; i < 40; i++) {
				var sample = NotificationPreview.nextSample(category);
				assertNotNull(sample.level());
				assertFalse(sample.text().isBlank());
				assertNotEquals(previous, sample, category.name());
				seen.add(sample.text());
				previous = sample;
			}
			assertTrue(seen.size() >= 2, category.name());
		}
	}

	@Test void anotherCategoryDoesNotResetThePreviousSelection() {
		var previous = NotificationPreview.nextSample(NotificationPreferences.Category.SHARED_FOLDER_SYNC);
		NotificationPreview.nextSample(NotificationPreferences.Category.BACKEND);
		assertNotEquals(previous, NotificationPreview.nextSample(NotificationPreferences.Category.SHARED_FOLDER_SYNC));
	}
}
