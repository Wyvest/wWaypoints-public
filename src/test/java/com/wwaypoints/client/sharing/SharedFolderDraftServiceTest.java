package com.wwaypoints.client.sharing;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharedFolderDraftServiceTest {
	@Test
	void creationRequiresAConnectedPatreonAccount() {
		assertTrue(SharedFolderDraftService.canCreate(snapshot(SharingAuthService.Status.SIGNED_IN, true)));
		assertFalse(SharedFolderDraftService.canCreate(snapshot(SharingAuthService.Status.SIGNED_IN, false)));
		assertFalse(SharedFolderDraftService.canCreate(snapshot(SharingAuthService.Status.CHECKING, true)));
	}

	@Test
	void marksOnlyFoldersAsLocalSharedDrafts() {
		Waypoint folder = waypoint(Waypoint.Type.FOLDER);
		Waypoint normal = waypoint(Waypoint.Type.NORMAL);

		SharedFolderDraftService.mark(folder);
		SharedFolderDraftService.mark(normal);

		assertTrue(SharedFolderDraftService.isDraft(folder));
		assertFalse(SharedFolderDraftService.isDraft(normal));
	}

	private static SharingAuthService.Snapshot snapshot(SharingAuthService.Status status, boolean patreonConnected) {
		return new SharingAuthService.Snapshot(status, false, patreonConnected, "", "", "", "");
	}

	private static Waypoint waypoint(Waypoint.Type type) {
		return new Waypoint("id", BlockPos.ZERO, "Name", 0xFFC043, "minecraft:stone", false, type);
	}
}
