package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.client.SharedFolderFixture;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Two clients editing one cloud folder, with the server's rule that only the current revision may be replaced. */
class SharedFolderConflictTest {
	private JsonObject cloud = WaypointSharingCodec.snapshotFolder(SharedFolderFixture.folder("Base"), "root");
	private long revision = 1;
	private int uploads;

	@BeforeEach @AfterEach void forgetEditors() { SharingEditAttribution.remove(Set.of("root", "home", "a", "b")); }

	@Test void separateChangesFromBothEditorsSurviveAndTheUploadsStop() {
		Client a = new Client(), b = new Client();
		a.manager.getById("home").setName("Renamed");
		SharedFolderFixture.add(a.manager, "a", "From A");
		SharedFolderFixture.add(b.manager, "b", "From B");

		settle(a, b);

		assertEquals(2, uploads, "One upload for each edit");
		for (Client client : new Client[]{a, b}) {
			assertEquals("Renamed", client.manager.getById("home").getName());
			assertNotNull(client.manager.getById("a"));
			assertNotNull(client.manager.getById("b"));
		}
	}

	@Test void theFirstChangeToTheSameNameWinsForBoth() {
		Client a = new Client(), b = new Client();
		a.manager.getById("home").setName("A's name");
		b.manager.getById("home").setName("B's name");

		settle(a, b);

		assertEquals(1, uploads);
		assertEquals("A's name", a.manager.getById("home").getName());
		assertEquals("A's name", b.manager.getById("home").getName());
	}

	@Test void aFriendsDeletionStillWins() {
		Client a = new Client(), b = new Client();
		a.manager.removeWaypoint(a.manager.getById("home"));
		b.manager.getById("home").setName("Edited");

		settle(a, b);

		assertNull(a.manager.getById("home"));
		assertNull(b.manager.getById("home"));
	}

	private void settle(Client... clients) {
		for (int round = 0; round < 10; round++) {
			int before = uploads;
			// Both send against the revision they know, then both read the result.
			for (Client client : clients) client.upload();
			for (Client client : clients) client.read();
			if (uploads == before && round > 1) return;
		}
		fail("The two clients keep uploading");
	}

	private final class Client {
		final WaypointManager manager = new WaypointManager();
		final SharedFolderThrottledEdits edits = new SharedFolderThrottledEdits();
		long known;
		String hash;

		Client() { take(cloud); }

		JsonObject tree() { return WaypointSharingCodec.snapshotFolder(manager, "root"); }

		void take(JsonObject folder) {
			WaypointSharingCodec.replaceSharedFolder(manager, manager.getById("root") == null ? null : "root", folder);
			known = revision;
			hash = WaypointSharingCodec.hash(tree());
			edits.acknowledged("remote", known, tree());
		}

		void upload() {
			JsonObject tree = tree();
			if (WaypointSharingCodec.hash(tree).equals(hash)) return;
			if (known != revision) {
				assertFalse(edits.failed("remote", new SharingApiClient.SharingApiException(409, "revision_conflict")));
				return;
			}
			uploads++;
			cloud = SharingWireJson.copy(tree);
			known = ++revision;
			hash = WaypointSharingCodec.hash(tree);
			edits.acknowledged("remote", known, tree);
		}

		void read() {
			if (known == revision) return;
			JsonObject tree = tree();
			JsonObject merged = WaypointSharingCodec.hash(tree).equals(hash) ? null : edits.rebase("remote", known, tree, cloud);
			take(cloud);
			if (merged != null) WaypointSharingCodec.replaceSharedFolder(manager, "root", merged);
		}
	}
}
