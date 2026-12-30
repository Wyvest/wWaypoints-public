package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharedFolderThrottledEditsTest {
	@Test
	void missingAcknowledgedTreeAfterReconnectPreservesEditsAndReportsOnce() {
		var edits = new SharedFolderThrottledEdits();
		var notices = new java.util.concurrent.atomic.AtomicInteger();
		edits.throttled("folder");
		assertTrue(edits.unresolved("folder", 1, notices::incrementAndGet));
		assertTrue(edits.unresolved("folder", 1, notices::incrementAndGet));
		assertEquals(1, notices.get());
		edits.observed("folder", 1, snapshot());
		assertFalse(edits.unresolved("folder", 1, notices::incrementAndGet));
		edits.remove("folder");
		assertFalse(edits.unresolved("folder", 1, notices::incrementAndGet));
	}
	@Test
	void throttledWriteKeepsQueuedAndInflightEditsWhenRemoteAdvances() {
		var edits = new SharedFolderThrottledEdits();
		var schedule = new SharingUploadSchedule();
		JsonObject base = snapshot("original"), sent = snapshot("original", "sent"), current = sent.deepCopy();
		edits.acknowledged("folder", 1, base);
		CompletableFuture<Long> upload = new CompletableFuture<>();
		upload.whenComplete((revision, error) -> {
			if (edits.failed("folder", error)) schedule.failed(error, 1_000L);
		});
		add(current, "edited-during-request");
		upload.completeExceptionally(new CompletionException(new SharingApiClient.SharingApiException(429, "rate_limited", 5_000)));
		assertFalse(schedule.ready(5_999L), "Retry-After applies even after newer local edits");
		assertTrue(schedule.ready(6_000L), "A rejected upload remains queued for the normal scheduler");
		JsonObject merged = edits.rebase("folder", 1, current, snapshot("original", "remote"));
		assertNotNull(item(merged, "sent"));
		assertNotNull(item(merged, "edited-during-request"));
		assertNotNull(item(merged, "remote"));
		assertNull(item(sent, "edited-during-request"), "The failed payload is never mutated or replayed");
	}

	@Test
	void successfulRetryAcknowledgesOnlySentSnapshotAndKeepsNewerEdits() {
		var edits = new SharedFolderThrottledEdits();
		edits.acknowledged("folder", 1, snapshot());
		edits.throttled("folder");
		JsonObject sent = snapshot("sent"), current = snapshot("sent", "newer");
		edits.acknowledged("folder", 2, sent);
		add(sent, "mutation-after-ack");
		JsonObject merged = edits.rebase("folder", 2, current, snapshot("sent", "remote"));
		assertNotNull(item(merged, "newer"));
		assertNotNull(item(merged, "remote"));
		assertNull(item(merged, "mutation-after-ack"));
	}

	@Test
	void ordinaryConflictsKeepSeparateLocalChanges() {
		var edits = new SharedFolderThrottledEdits();
		edits.acknowledged("folder", 1, snapshot());
		var conflict = new SharingApiClient.SharingApiException(409, "revision_conflict");
		assertFalse(edits.failed("folder", conflict));
		assertNotNull(item(edits.rebase("folder", 1, snapshot("local"), snapshot("remote")), "local"));
		assertFalse(edits.failed("folder", new SharingApiClient.SharingApiException(503, "unavailable", 2_000)),
			"An ambiguous failure must continue to authoritative refresh instead of directly retrying the write");
		edits.settled("folder");
		assertNotNull(item(edits.rebase("folder", 1, snapshot("local"), snapshot("remote")), "local"));
		assertNull(edits.rebase("folder", 2, snapshot("local"), snapshot("remote")), "Never merge against another revision");
	}

	@Test
	void unsafeCloudFolderIsNeverMerged() {
		var edits = new SharedFolderThrottledEdits();
		edits.acknowledged("folder", 1, snapshot());
		assertNull(edits.rebase("folder", 1, snapshot("local"), new JsonObject()));
	}

	@Test
	void leavingTheWorldKeepsAcknowledgedTreesButNotThrottling() {
		var edits = new SharedFolderThrottledEdits();
		edits.acknowledged("folder", 1, snapshot());
		edits.throttled("gone");
		edits.leftWorld();
		assertFalse(edits.unresolved("gone", 1, () -> fail("No notice for another world")));
		assertNotNull(edits.rebase("folder", 1, snapshot("local"), snapshot("remote")));
	}

	@Test
	void remoteCompetingFieldsAndDeletionWinDuringThrottleRecovery() {
		var edits = new SharedFolderThrottledEdits();
		JsonObject base = snapshot("edited", "deleted"), local = base.deepCopy(), remote = snapshot("edited", "remote");
		item(local, "edited").addProperty("name", "Local name");
		item(local, "edited").addProperty("color", 42);
		item(remote, "edited").addProperty("name", "Remote name");
		item(local, "deleted").addProperty("name", "Must stay deleted");
		edits.acknowledged("folder", 1, base);
		edits.throttled("folder");
		JsonObject merged = edits.rebase("folder", 1, local, remote);
		assertEquals("Remote name", item(merged, "edited").get("name").getAsString());
		assertEquals(42, item(merged, "edited").get("color").getAsInt());
		assertNull(item(merged, "deleted"));
	}

	@Test
	void revokedRemovedAndChangedLifecyclesCannotReuseProtectedEdits() {
		var edits = new SharedFolderThrottledEdits();
		for (String id : Set.of("revoked", "disbanded", "old-context")) {
			edits.acknowledged(id, 1, snapshot());
			edits.throttled(id);
		}
		edits.remove("revoked");
		edits.retain(Set.of("old-context"));
		assertNull(edits.rebase("revoked", 1, snapshot("local"), snapshot()));
		assertNull(edits.rebase("disbanded", 1, snapshot("local"), snapshot()));
		assertNull(edits.rebase("old-context", 2, snapshot("local"), snapshot()));
		edits.clear();
		assertNull(edits.rebase("old-context", 1, snapshot("local"), snapshot()));
	}

	@Test
	void sameRevisionReadDoesNotAcknowledgeUnsentLocalChanges() {
		var edits = new SharedFolderThrottledEdits();
		edits.observed("folder", 1, snapshot());
		edits.throttled("folder");
		edits.observed("folder", 1, snapshot("local"));
		assertNotNull(item(edits.rebase("folder", 1, snapshot("local"), snapshot("remote")), "local"));
	}

	private static JsonObject snapshot(String... ids) {
		JsonObject snapshot = JsonParser.parseString("{\"items\":[{\"id\":\"root\",\"type\":\"folder\",\"members\":[]}]}").getAsJsonObject();
		for (String id : ids) add(snapshot, id);
		return snapshot;
	}

	private static void add(JsonObject snapshot, String id) {
		JsonObject item = new JsonObject();
		item.addProperty("id", id); item.addProperty("type", "waypoint"); item.addProperty("name", id);
		snapshot.getAsJsonArray("items").add(item);
		item(snapshot, "root").getAsJsonArray("members").add(id);
	}

	private static JsonObject item(JsonObject snapshot, String id) {
		for (var item : snapshot.getAsJsonArray("items")) {
			if (id.equals(item.getAsJsonObject().get("id").getAsString())) return item.getAsJsonObject();
		}
		return null;
	}
}
