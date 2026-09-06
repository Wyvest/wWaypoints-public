package com.wwaypoints.client.sharing;

import com.wwaypoints.client.WaypointColors;
import com.wwaypoints.client.WaypointManager;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class SharedFolderModeServiceTest {
	@Test
	void normalConversionPreservesCustomColor() {
		var folder = new WaypointManager().createEmptyFolder("Our folder", 0x123456);
		SharedFolderModeService.applyNormalFolderAppearance(folder);
		assertEquals(0x123456, folder.getColor());
	}

	@Test
	void newSharedFolderUsesTheExistingAquaBluePalette() {
		assertEquals(WaypointColors.presetRgb(true, 6), SharedFolderDraftService.defaultColor());
	}

	@Test
	void normalConversionRenamesDefaultPartyFolderAndUsesBlueGradientBase() {
		var manager = new WaypointManager();
		var folder = manager.createEmptyFolder("Party Folder", 0xB15AE9);
		String originalId = folder.getId();
		SharedFolderModeService.applyNormalFolderAppearance(folder);
		assertEquals("Shared Folder", folder.getName());
		assertEquals(WaypointColors.presetRgb(true, 6), folder.getColor());
		assertEquals(originalId, folder.getId());
	}

	@Test
	void partyConversionRenamesDefaultSharedFolderAndUsesPurple() {
		var folder = new WaypointManager().createEmptyFolder("Shared Folder", SharedFolderDraftService.defaultColor());
		String originalId = folder.getId();
		SharedFolderModeService.applyPartyFolderAppearance(folder);
		assertEquals("Party Folder", folder.getName());
		assertEquals(0xB15AE9, folder.getColor());
		assertEquals(originalId, folder.getId());
	}

	@Test
	void partyConversionPreservesCustomAppearance() {
		var folder = new WaypointManager().createEmptyFolder("Our Folder", 0x123456);
		SharedFolderModeService.applyPartyFolderAppearance(folder);
		assertEquals("Our Folder", folder.getName());
		assertEquals(0x123456, folder.getColor());
	}

	@Test
	void normalConversionPreservesCustomNameWhileChangingColor() {
		var manager = new WaypointManager();
		var folder = manager.createEmptyFolder("Our Party Folder", 0xB15AE9);
		SharedFolderModeService.applyNormalFolderAppearance(folder);
		assertEquals("Our Party Folder", folder.getName());
		assertEquals(WaypointColors.presetRgb(true, 6), folder.getColor());
	}

	@Test
	void remoteMembershipConflictKeepsExistingSharingAndRoster() {
		AtomicReference<Consumer<WaypointSharingService.Result<String>>> reply = new AtomicReference<>();
		AtomicReference<WaypointSharingService.Result<String>> result = new AtomicReference<>();
		SharedFolderModeService.runTransition(reply::set,
			callback -> fail("Existing sharing must survive a failed membership check"),
			callback -> fail("Must not start a party when already joined"), result::set);
		assertNull(result.get());
		reply.get().accept(WaypointSharingService.Result.failure("Already in a party. Sharing mode is unchanged."));
		assertFalse(result.get().successful());
		assertFalse(result.get().error().contains("Previous sharing has ended"));
	}

	@Test
	void verifiedMembershipPrecedesStoppingAndStarting() {
		List<String> operations = new ArrayList<>();
		SharedFolderModeService.runTransition(callback -> {
			operations.add("verify");
			callback.accept(WaypointSharingService.Result.success(""));
		}, callback -> {
			operations.add("stop");
			callback.accept(WaypointSharingService.Result.success(""));
		}, callback -> {
			operations.add("start");
			callback.accept(WaypointSharingService.Result.success(""));
		}, result -> assertTrue(result.successful()));
		assertEquals(List.of("verify", "stop", "start"), operations);
	}

	@Test
	void waitsForPreviousRosterToEndBeforeStartingNewMode() {
		List<String> operations = new ArrayList<>();
		AtomicReference<Consumer<WaypointSharingService.Result<String>>> stopReply = new AtomicReference<>();
		AtomicReference<WaypointSharingService.Result<String>> result = new AtomicReference<>();
		SharedFolderModeService.runTransition(callback -> {
			operations.add("stop");
			stopReply.set(callback);
		}, callback -> {
			operations.add("start");
			callback.accept(WaypointSharingService.Result.success("Started"));
		}, result::set);
		assertEquals(List.of("stop"), operations);
		assertNull(result.get());
		stopReply.get().accept(WaypointSharingService.Result.success("Stopped"));
		assertEquals(List.of("stop", "start"), operations);
		assertEquals("Started", result.get().value());
	}

	@Test
	void leavesPreviousModeAloneWhenStoppingFails() {
		AtomicReference<WaypointSharingService.Result<String>> result = new AtomicReference<>();
		SharedFolderModeService.runTransition(
			callback -> callback.accept(WaypointSharingService.Result.failure("Offline")),
			callback -> fail("Must not create another sharing mode while the previous roster remains active"),
			result::set);
		assertEquals("Offline", result.get().error());
	}

	@Test
	void reportsRecoveryWhenNewModeFails() {
		AtomicReference<WaypointSharingService.Result<String>> result = new AtomicReference<>();
		SharedFolderModeService.runTransition(
			callback -> callback.accept(WaypointSharingService.Result.success("Stopped")),
			callback -> callback.accept(WaypointSharingService.Result.failure("Folder limit reached.")),
			result::set);
		assertFalse(result.get().successful());
		assertTrue(result.get().error().startsWith("Folder limit reached."));
		assertTrue(result.get().error().contains("Previous sharing has ended"));
	}
}
