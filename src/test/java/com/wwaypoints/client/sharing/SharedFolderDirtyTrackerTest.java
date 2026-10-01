package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class SharedFolderDirtyTrackerTest {
	private static final Set<String> ROOTS = Set.of("a", "b");
	private static final JsonObject APPEARANCE = new JsonObject();

	@Test void unrelatedSaveAndMenuNavigationDoNotDirtySharedFolders() {
		var tracker = ready();
		var saved = snapshot();
		saved.getAsJsonArray("items").get(4).getAsJsonObject().addProperty("name", "unrelated edit");
		saved.addProperty("uiState", "different navigation");
		tracker.observe(saved, ROOTS, APPEARANCE);
		assertFalse(tracker.pending("a")); assertFalse(tracker.pending("b"));
	}

	@Test void nestedGroupMemberAndCompactClumpEditsDirtyOnlyTheirSharedRoot() {
		var tracker = ready();
		var saved = snapshot();
		saved.getAsJsonArray("items").get(3).getAsJsonObject().addProperty("name", "nested member edit");
		tracker.observe(saved, ROOTS, APPEARANCE);
		assertTrue(tracker.pending("a")); assertFalse(tracker.pending("b"));
		tracker.consumed("a");
		var compact = saved.deepCopy();
		compact.getAsJsonArray("v11Clumps").get(0).getAsJsonObject().addProperty("cuboids", "new geometry");
		tracker.observe(compact, ROOTS, APPEARANCE);
		assertTrue(tracker.pending("a")); assertFalse(tracker.pending("b"));
	}

	@Test void removedOrMovedMemberInvalidatesBothSourceAndDestination() {
		var tracker = ready();
		var saved = snapshot();
		saved.getAsJsonArray("items").get(2).getAsJsonObject().getAsJsonArray("members").remove(0);
		saved.getAsJsonArray("items").get(1).getAsJsonObject().getAsJsonArray("members").add("member");
		tracker.observe(saved, ROOTS, APPEARANCE);
		assertTrue(tracker.pending("a")); assertTrue(tracker.pending("b"));
	}

	@Test void saveAndRebaseDuringFlightPreserveNewDirtyWorkUntilNextDispatch() {
		var tracker = ready();
		tracker.changed("a"); tracker.consumed("a"); // The first snapshot leaves the client.
		var saved = snapshot();
		saved.getAsJsonArray("items").get(3).getAsJsonObject().addProperty("name", "edit during flight");
		tracker.observe(saved, ROOTS, APPEARANCE);
		tracker.observe(saved.deepCopy(), ROOTS, APPEARANCE);
		assertTrue(tracker.pending("a"), "Another save cannot consume an unsent edit");
		tracker.consumed("a"); assertFalse(tracker.pending("a"));
		tracker.changed("a"); assertTrue(tracker.pending("a"), "A rejected request remains retryable");
	}

	@Test void unknownMutationAppearanceChangeAndLifecycleResetFallBackSafely() {
		var tracker = ready(); tracker.unknown();
		assertTrue(tracker.pending("a")); assertTrue(tracker.pending("b"));
		tracker.consumed("a"); assertFalse(tracker.pending("a"));
		tracker.observe(snapshot(), ROOTS, APPEARANCE); tracker.consumed("a"); tracker.consumed("b");
		var appearance = new JsonObject(); appearance.addProperty("preset", "changed outside waypoint data");
		tracker.observe(snapshot(), ROOTS, appearance);
		assertTrue(tracker.pending("a")); assertTrue(tracker.pending("b"));
		tracker.clear(); assertTrue(tracker.pending("a"));
	}

	@Test void durableUploadBudgetIsTwoAndDeferralDoesNotResetRejectionPause() {
		assertTrue(SharedFolderUploadWork.canDispatch(0)); assertTrue(SharedFolderUploadWork.canDispatch(1));
		assertFalse(SharedFolderUploadWork.canDispatch(2)); assertFalse(SharedFolderUploadWork.canDispatch(200));
		var schedule = new SharingUploadSchedule(); schedule.changed(0); schedule.consumed();
		schedule.failed(new SharingApiClient.SharingApiException(429, "sharing_rate_limited", 5_000), 350);
		schedule.queued(400);
		assertFalse(schedule.ready(5_349)); assertTrue(schedule.ready(5_350));
	}

	private static SharedFolderDirtyTracker ready() {
		var tracker = new SharedFolderDirtyTracker(); tracker.observe(snapshot(), ROOTS, APPEARANCE);
		tracker.consumed("a"); tracker.consumed("b"); return tracker;
	}
	private static JsonObject snapshot() {
		return JsonParser.parseString("""
			{"items":[{"id":"a","members":["group","clump"]},{"id":"b","members":[]},
			{"id":"group","members":["member"]},{"id":"member","name":"before"},{"id":"other","name":"unrelated"}],
			"v11Clumps":[{"id":"clump","cuboids":"before"}]}
			""").getAsJsonObject();
	}
}
