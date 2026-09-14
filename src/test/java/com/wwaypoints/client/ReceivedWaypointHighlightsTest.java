package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReceivedWaypointHighlightsTest {
	@Test
	void waitsUntilVisibleThenPulsesAndExpires() {
		WaypointManager manager = new WaypointManager();
		create(manager, "received", Waypoint.Type.NORMAL);
		ReceivedWaypointHighlights.mark(manager, List.of("received"), 1_000);
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(manager, "received", 60_000));
		assertTrue(ReceivedWaypointHighlights.visibleStrength(manager, "received", 60_200) > 0.5f);
		assertTrue(ReceivedWaypointHighlights.visibleStrength(manager, "received", 63_900) < 0.1f);
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(manager, "received", 64_000));
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(manager, "received", 64_200));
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
		ReceivedWaypointHighlights.visibleStrength(recipient, "child", now);
		assertTrue(ReceivedWaypointHighlights.visibleStrength(recipient, "child", now + 200) > 0.5f);

		// Another refresh must neither cancel an active pulse nor extend its lifetime.
		WaypointSharingCodec.replaceSharedFolder(recipient, "folder", payload);
		assertTrue(ReceivedWaypointHighlights.visibleStrength(recipient, "child", now + 400) > 0.5f);
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(recipient, "child", now + 4_000));
		assertEquals(0, ReceivedWaypointHighlights.visibleStrength(recipient, "child", now + 4_200));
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
