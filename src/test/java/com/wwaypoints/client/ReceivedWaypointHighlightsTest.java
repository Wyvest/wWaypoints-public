package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReceivedWaypointHighlightsTest {
	@Test
	void waitsUntilVisibleThenFadesOnceAndExpires() {
		WaypointManager manager = new WaypointManager();
		create(manager, "received", Waypoint.Type.NORMAL);
		ReceivedWaypointHighlights.mark(manager, List.of("received"), 1_000);
		assertEquals(1, ReceivedWaypointHighlights.visibleStrength(manager, "received", 60_000));
		assertTrue(ReceivedWaypointHighlights.visibleStrength(manager, "received", 60_200) > 0.5f);
		float previous = ReceivedWaypointHighlights.visibleStrength(manager, "received", 60_200);
		for (long elapsed = 250; elapsed < ReceivedWaypointHighlights.ANIMATION_MILLIS; elapsed += 50) {
			float strength = ReceivedWaypointHighlights.visibleStrength(manager, "received", 60_000 + elapsed);
			assertTrue(strength <= previous, "Highlight must not brighten again after fading starts");
			previous = strength;
		}
		assertTrue(previous < 0.1f);
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(manager, "received", 60_000 + ReceivedWaypointHighlights.ANIMATION_MILLIS));
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(manager, "received", 62_000));
	}

	@Test
	void duplicateMarksCannotRestartAnActiveOrCompletedHighlight() {
		WaypointManager manager = new WaypointManager();
		create(manager, "received", Waypoint.Type.NORMAL);
		ReceivedWaypointHighlights.mark(manager, List.of("received"), 0);
		assertEquals(1, ReceivedWaypointHighlights.visibleStrength(manager, "received", 100));
		float previous = 1;
		for (long now = 150; now <= 2_000; now += 50) {
			ReceivedWaypointHighlights.mark(manager, List.of("received"), now);
			float strength = ReceivedWaypointHighlights.visibleStrength(manager, "received", now);
			assertTrue(strength <= previous, "A duplicate mark must not brighten or replay the highlight");
			previous = strength;
		}
		assertEquals(0, previous);
	}

	@Test
	void replacementObjectWithTheSameIdCanReceiveItsOwnHighlight() {
		WaypointManager manager = new WaypointManager();
		Waypoint original = create(manager, "received", Waypoint.Type.NORMAL);
		ReceivedWaypointHighlights.mark(manager, List.of("received"), 0);
		ReceivedWaypointHighlights.visibleStrength(manager, "received", 0);
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(manager, "received", 2_000));
		manager.removeWaypoint(original);
		create(manager, "received", Waypoint.Type.NORMAL);
		ReceivedWaypointHighlights.mark(manager, List.of("received"), 2_000);
		assertEquals(1, ReceivedWaypointHighlights.visibleStrength(manager, "received", 2_000));
	}

	@Test
	void hiddenRowsExpireAndOtherManagersNeverInheritFeedback() {
		WaypointManager first = new WaypointManager();
		WaypointManager second = new WaypointManager();
		create(first, "same-id", Waypoint.Type.NORMAL);
		create(second, "same-id", Waypoint.Type.NORMAL);
		ReceivedWaypointHighlights.mark(first, List.of("same-id"), 0);
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(second, "same-id", 200));
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(first, "same-id", ReceivedWaypointHighlights.PENDING_MILLIS));
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(first, "same-id", ReceivedWaypointHighlights.PENDING_MILLIS + 200));
	}

	@Test
	void oneTimeFolderMarksEveryItemButDuplicateDeliveryDoesNotRestart() {
		WaypointManager sender = new WaypointManager();
		Waypoint folder = create(sender, "folder", Waypoint.Type.FOLDER);
		Waypoint child = create(sender, "child", Waypoint.Type.NORMAL);
		sender.addMemberToFolder(folder, child);
		var payload = WaypointSharingCodec.snapshotFolder(sender, folder.getId());
		WaypointManager recipient = new WaypointManager();
		WaypointSharingCodec.importOneTime(recipient, payload, "delivery");
		long now = System.nanoTime() / 1_000_000L;
		for (Waypoint received : recipient.getWaypoints()) {
			ReceivedWaypointHighlights.visibleStrength(recipient, received.getId(), now);
			assertTrue(ReceivedWaypointHighlights.visibleStrength(recipient, received.getId(), now + 200) > 0.5f);
			assertEquals(0, ReceivedWaypointHighlights.visibleStrength(recipient, received.getId(), now + 4_000));
		}
		WaypointSharingCodec.importOneTime(recipient, payload, "delivery");
		for (Waypoint received : recipient.getWaypoints()) {
			ReceivedWaypointHighlights.visibleStrength(recipient, received.getId(), now);
			assertEquals(0, ReceivedWaypointHighlights.visibleStrength(recipient, received.getId(), now + 200));
		}
	}

	@Test
	void sharedFolderRefreshPreservesPendingAndActiveAnimationsWithoutRestarting() {
		WaypointManager sender = new WaypointManager();
		Waypoint folder = create(sender, "folder", Waypoint.Type.FOLDER);
		Waypoint child = create(sender, "child", Waypoint.Type.NORMAL);
		sender.addMemberToFolder(folder, child);
		var payload = WaypointSharingCodec.snapshotFolder(sender, folder.getId());
		WaypointManager recipient = new WaypointManager();
		WaypointSharingCodec.replaceSharedFolder(recipient, null, payload);
		long now = System.nanoTime() / 1_000_000L;

		// An ordinary refresh before opening the list retains the pending arrival.
		WaypointSharingCodec.replaceSharedFolder(recipient, "folder", payload);
		ReceivedWaypointHighlights.visibleStrength(recipient, "folder", now);
		assertTrue(ReceivedWaypointHighlights.visibleStrength(recipient, "folder", now + 200) > 0.5f);
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(recipient, "child", now + 200));

		// Another refresh must neither cancel an active highlight nor extend its lifetime.
		WaypointSharingCodec.replaceSharedFolder(recipient, "folder", payload);
		assertTrue(ReceivedWaypointHighlights.visibleStrength(recipient, "folder", now + 400) > 0.5f);
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(recipient, "folder", now + ReceivedWaypointHighlights.ANIMATION_MILLIS));
		WaypointSharingCodec.replaceSharedFolder(recipient, "folder", payload);
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(recipient, "folder", now + 2_000));
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(recipient, "child", now + 2_000));
	}

	@Test
	void sharedFolderRefreshHighlightsOnlyNewItems() {
		WaypointManager sender = new WaypointManager();
		Waypoint folder = create(sender, "folder", Waypoint.Type.FOLDER);
		Waypoint existing = create(sender, "existing", Waypoint.Type.NORMAL);
		sender.addMemberToFolder(folder, existing);
		WaypointManager recipient = new WaypointManager();
		WaypointSharingCodec.replaceSharedFolder(recipient, null, WaypointSharingCodec.snapshotFolder(sender, folder.getId()));
		long now = System.nanoTime() / 1_000_000L;
		for (Waypoint item : recipient.getWaypoints()) {
			ReceivedWaypointHighlights.visibleStrength(recipient, item.getId(), now);
			ReceivedWaypointHighlights.visibleStrength(recipient, item.getId(), now + 4_000);
		}
		Waypoint added = create(sender, "added", Waypoint.Type.NORMAL);
		sender.addMemberToFolder(folder, added);
		WaypointSharingCodec.replaceSharedFolder(recipient, "folder", WaypointSharingCodec.snapshotFolder(sender, folder.getId()));
		ReceivedWaypointHighlights.visibleStrength(recipient, "added", now);
		assertTrue(ReceivedWaypointHighlights.visibleStrength(recipient, "added", now + 200) > 0.5f);
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(recipient, "existing", now + 200));
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(recipient, "folder", now + 200));
	}

	private static Waypoint create(WaypointManager manager, String id, Waypoint.Type type) {
		return manager.createWaypointWithId(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:grass_block", false, type);
	}
}
