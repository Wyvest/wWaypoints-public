package com.wwaypoints.client;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSharingCodecTest {
	@Test
	void oneTimeShareKeepsSenderInheritedBlockPropertiesWithDifferentRecipientDefaults() {
		ModConfig config = WaypointsClient.getConfig();
		ResolvedWaypointSettings originalDefaults = WaypointSettingsResolver.resolve(null, config);
		try {
			for (WaypointSharingCodec.AppearancePolicy policy : WaypointSharingCodec.AppearancePolicy.values()) {
				setBlockDefaults(config, 68, 29, 2.5F, false);
				WaypointManager sender = new WaypointManager();
				Waypoint original = sender.createWaypointWithId("sender", BlockPos.ZERO, "Shared", 0x55AAFF,
					"minecraft:grass_block", false, Waypoint.Type.NORMAL);
				original.clearOutlineOpacityPercentOverride();
				original.clearFillOpacityPercentOverride();
				original.clearOutlineThicknessOverride();
				original.clearRenderThroughWallsOverride();
				var payload = WaypointSharingCodec.snapshotWaypoint(sender, original, policy);
				assertFalse(original.hasOutlineOpacityPercentOverride());
				assertFalse(original.hasFillOpacityPercentOverride());
				assertFalse(original.hasOutlineThicknessOverride());
				assertFalse(original.hasRenderThroughWallsOverride());

				setBlockDefaults(config, 10, 90, 0.75F, true);
				Waypoint received = WaypointSharingCodec.importOneTime(new WaypointManager(), payload, "defaults-" + policy);
				assertNotNull(received);
				assertBlockProperties(received, config, 68, 29, 2.5F, false);
			}
		} finally {
			setBlockDefaults(config, originalDefaults.outlineOpacityPercent, originalDefaults.fillOpacityPercent,
				originalDefaults.outlineThickness, originalDefaults.renderThroughWalls);
		}
	}

	@Test
	void sharedFolderUpdatesKeepExactBlockOverridesAndIgnoreRecipientDefaults() {
		ModConfig config = WaypointsClient.getConfig();
		ResolvedWaypointSettings originalDefaults = WaypointSettingsResolver.resolve(null, config);
		try {
			setBlockDefaults(config, 66, 22, 1.5F, false);
			WaypointManager sender = new WaypointManager();
			Waypoint member = sender.createWaypointWithId("member", BlockPos.ZERO, "Shared", 0x55AAFF,
				"minecraft:grass_block", false, Waypoint.Type.NORMAL);
			Waypoint folder = sender.createWaypointWithId("folder", BlockPos.ZERO, "Folder", 0x55AAFF,
				"minecraft:grass_block", false, Waypoint.Type.FOLDER);
			sender.addMemberToFolder(folder, member);
			var initialPayload = WaypointSharingCodec.snapshotFolder(sender, folder.getId());
			setBlockDefaults(config, 10, 90, 0.75F, true);
			WaypointManager recipient = new WaypointManager();
			WaypointSharingCodec.replaceSharedFolder(recipient, null, initialPayload);
			Waypoint received = recipient.getById(member.getId());
			assertBlockProperties(received, config, 66, 22, 1.5F, false);

			member.setOutlineOpacityPercentOverride(37);
			member.setFillOpacityPercentOverride(54);
			member.setOutlineThicknessOverride(3.25F);
			member.setRenderThroughWallsOverride(true);
			var updatePayload = WaypointSharingCodec.snapshotFolder(sender, folder.getId());
			setBlockDefaults(config, 100, 0, 0.5F, false);
			WaypointSharingCodec.replaceSharedFolder(recipient, folder.getId(), updatePayload);
			assertSame(received, recipient.getById(member.getId()));
			assertBlockProperties(received, config, 37, 54, 3.25F, true);
			assertEquals(WaypointSharingCodec.hash(updatePayload),
				WaypointSharingCodec.hash(WaypointSharingCodec.snapshotFolder(recipient, folder.getId())));
		} finally {
			setBlockDefaults(config, originalDefaults.outlineOpacityPercent, originalDefaults.fillOpacityPercent,
				originalDefaults.outlineThickness, originalDefaults.renderThroughWalls);
		}
	}

	private static void setBlockDefaults(ModConfig config, int outline, int fill, float thickness, boolean throughWalls) {
		config.outlineOpacityPercent = outline;
		config.fillOpacityPercent = fill;
		config.outlineThickness = thickness;
		config.renderThroughWalls = throughWalls;
	}

	private static void assertBlockProperties(Waypoint waypoint, ModConfig config, int outline, int fill, float thickness, boolean throughWalls) {
		assertTrue(waypoint.hasOutlineOpacityPercentOverride());
		assertTrue(waypoint.hasFillOpacityPercentOverride());
		assertTrue(waypoint.hasOutlineThicknessOverride());
		assertTrue(waypoint.hasRenderThroughWallsOverride());
		ResolvedWaypointSettings actual = WaypointSettingsResolver.resolve(waypoint, config);
		assertEquals(outline, actual.outlineOpacityPercent);
		assertEquals(fill, actual.fillOpacityPercent);
		assertEquals(thickness, actual.outlineThickness);
		assertEquals(throughWalls, actual.renderThroughWalls);
	}

	@Test
	void partyFolderTreeCanBeIdentifiedAndRemovedWithoutTouchingLocalWaypoints() {
		WaypointManager manager = new WaypointManager();
		Waypoint local = manager.createWaypointWithId("local-id", new BlockPos(8, 64, 8), "Local", 0x44AAEE,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		Waypoint member = manager.createWaypointWithId("party-member", new BlockPos(1, 64, 2), "Party", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		Waypoint folder = manager.createWaypointWithId("party-folder", BlockPos.ZERO, "Party Folder", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		manager.addMemberToFolder(folder, member);

		assertEquals(java.util.Set.of(folder.getId(), member.getId()),
			WaypointSharingCodec.containerTreeIds(manager, folder.getId()));
		WaypointSharingCodec.removeFolderTree(manager, folder.getId());

		assertSame(local, manager.getById(local.getId()));
		assertEquals(1, manager.getWaypoints().size());
		assertNull(manager.getById(folder.getId()));
		assertNull(manager.getById(member.getId()));
	}

	@Test
	void oneTimeShareImportsAnIndependentIdempotentCopy() {
		WaypointManager sender = new WaypointManager();
		Waypoint original = sender.createWaypointWithId("sender-id", new BlockPos(12, 70, -4), "Village", 0x55AAFF,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		WaypointManager recipient = new WaypointManager();

		Waypoint received = WaypointSharingCodec.importOneTime(recipient,
			WaypointSharingCodec.snapshotWaypoint(sender, original), "00112233445566778899aabbccddeeff");

		assertNotNull(received);
		assertEquals("shared-once-00112233445566778899aabbccddeeff", received.getId());
		assertEquals("Village", received.getName());
		assertNotSame(original, received);
		original.setName("Renamed locally");
		assertEquals("Village", received.getName());
		assertEquals(received, WaypointSharingCodec.importOneTime(recipient,
			WaypointSharingCodec.snapshotWaypoint(sender, original), "00112233445566778899aabbccddeeff"));
	}

	@Test
	void oneTimeSelectionExpandsContainersAndRemapsEveryImportedId() {
		WaypointManager sender = new WaypointManager();
		Waypoint member = sender.createWaypointWithId("member-id", new BlockPos(3, 64, 7), "Mine", 0x55AAFF,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		Waypoint folder = sender.createWaypointWithId("folder-id", BlockPos.ZERO, "Trip", 0x7755EE,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		folder.setHidden(true);
		sender.addMemberToFolder(folder, member);
		Waypoint loose = sender.createWaypointWithId("loose-id", new BlockPos(9, 70, 2), "Portal", 0xFFAA33,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);

		WaypointManager recipient = new WaypointManager();
		Waypoint existing = recipient.createWaypointWithId("member-id", BlockPos.ZERO, "Keep me", 0xFFFFFF,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		Waypoint imported = WaypointSharingCodec.importOneTime(recipient,
			WaypointSharingCodec.snapshotSelection(sender, List.of(folder, loose),
				WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE), "delivery");

		assertNotNull(imported);
		assertEquals(Waypoint.Type.FOLDER, imported.getType());
		assertTrue(imported.isHidden());
		assertEquals(List.of("shared-once-delivery-2"), recipient.getFolderData(imported.getId()).getMemberIds());
		assertEquals("Portal", recipient.getById("shared-once-delivery-1").getName());
		assertEquals("Mine", recipient.getById("shared-once-delivery-2").getName());
		assertSame(existing, recipient.getById("member-id"));
		assertEquals("Keep me", existing.getName());
	}

	@Test
	void sharedFolderSnapshotReplacesThePreviousLocalRevision() {
		WaypointManager sender = new WaypointManager();
		Waypoint member = sender.createWaypointWithId("member-id", new BlockPos(1, 64, 2), "Mine", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		Waypoint folder = sender.createWaypointWithId("folder-id", BlockPos.ZERO, "Shared Folder", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		sender.addMemberToFolder(folder, member);
		WaypointManager recipient = new WaypointManager();

		String localFolderId = WaypointSharingCodec.replaceSharedFolder(recipient, null,
			WaypointSharingCodec.snapshotFolder(sender, folder.getId()));
		assertEquals("folder-id", localFolderId);
		assertEquals(List.of("member-id"), recipient.getFolderData("folder-id").getMemberIds());
		Waypoint firstImportedMember = recipient.getById("member-id");

		member.setName("Deep Mine");
		WaypointSharingCodec.replaceSharedFolder(recipient, localFolderId,
			WaypointSharingCodec.snapshotFolder(sender, folder.getId()));
		assertEquals("Deep Mine", recipient.getById("member-id").getName());
		assertSame(firstImportedMember, recipient.getById("member-id"));
		assertEquals(2, recipient.getWaypoints().size());
	}

	@Test
	void sharedFolderDoesNotSynchronizeLocalNavigationKeybinds() {
		WaypointManager sender = new WaypointManager();
		Waypoint folder = sender.createWaypointWithId("folder-id", BlockPos.ZERO, "Shared Folder", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		folder.setFolderNavigationKeybind("key.keyboard.g");

		var snapshot = WaypointSharingCodec.snapshotFolder(sender, folder.getId());
		var item = snapshot.getAsJsonArray("items").get(0).getAsJsonObject();

		assertEquals(false, item.has("properties") && item.getAsJsonObject("properties").has("folderKeybind"));
	}

	@Test
	void sharedFolderSnapshotKeepsFolderVisibilityLocalAndWaypointVisibilityShared() {
		WaypointManager sender = new WaypointManager();
		Waypoint waypoint = sender.createWaypointWithId("waypoint-id", BlockPos.ZERO, "Waypoint", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		Waypoint subfolder = sender.createWaypointWithId("subfolder-id", BlockPos.ZERO, "Subfolder", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		Waypoint root = sender.createWaypointWithId("folder-id", BlockPos.ZERO, "Shared Folder", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		sender.addMemberToFolder(root, subfolder);
		sender.addMemberToFolder(subfolder, waypoint);
		var visibleSnapshot = WaypointSharingCodec.snapshotFolder(sender, root.getId());
		root.setHidden(true);
		subfolder.setHidden(true);
		var folderHiddenSnapshot = WaypointSharingCodec.snapshotFolder(sender, root.getId());
		waypoint.setHidden(true);

		var snapshot = WaypointSharingCodec.snapshotFolder(sender, root.getId());

		assertEquals(visibleSnapshot, folderHiddenSnapshot);
		assertNotEquals(folderHiddenSnapshot, snapshot);
		assertFalse(item(snapshot, root.getId()).getAsJsonObject("display").has("hidden"));
		assertFalse(item(snapshot, subfolder.getId()).getAsJsonObject("display").has("hidden"));
		assertTrue(item(snapshot, waypoint.getId()).getAsJsonObject("display").get("hidden").getAsBoolean());
	}

	@Test
	void sharedFolderRefreshPreservesLocalFolderVisibilityAndAppliesWaypointVisibility() {
		WaypointManager sender = new WaypointManager();
		Waypoint waypoint = sender.createWaypointWithId("waypoint-id", BlockPos.ZERO, "Waypoint", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		Waypoint subfolder = sender.createWaypointWithId("subfolder-id", BlockPos.ZERO, "Subfolder", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		Waypoint root = sender.createWaypointWithId("folder-id", BlockPos.ZERO, "Shared Folder", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		sender.addMemberToFolder(root, subfolder);
		sender.addMemberToFolder(subfolder, waypoint);
		WaypointManager recipient = new WaypointManager();
		WaypointSharingCodec.replaceSharedFolder(recipient, null,
			WaypointSharingCodec.snapshotFolder(sender, root.getId()));
		recipient.getById(root.getId()).setHidden(true);
		recipient.getById(subfolder.getId()).setHidden(true);

		waypoint.setHidden(true);
		WaypointSharingCodec.replaceSharedFolder(recipient, root.getId(),
			WaypointSharingCodec.snapshotFolder(sender, root.getId()));

		assertTrue(recipient.getById(root.getId()).isHidden());
		assertTrue(recipient.getById(subfolder.getId()).isHidden());
		assertTrue(recipient.getById(waypoint.getId()).isHidden());
	}

	@Test
	void legacySharedFolderVisibilityDoesNotBecomeRecipientVisibility() {
		WaypointManager sender = new WaypointManager();
		Waypoint waypoint = sender.createWaypointWithId("waypoint-id", BlockPos.ZERO, "Waypoint", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		Waypoint folder = sender.createWaypointWithId("folder-id", BlockPos.ZERO, "Shared Folder", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		sender.addMemberToFolder(folder, waypoint);
		folder.setHidden(true);
		waypoint.setHidden(true);
		var legacyPayload = WaypointStorageSerializer.buildLegacyRoot(
			sender.getWaypoints(), sender.getClumpsByIdInternal(), sender.getGroupsByIdInternal(), sender.getFoldersByIdInternal());

		WaypointManager recipient = new WaypointManager();
		WaypointSharingCodec.replaceSharedFolder(recipient, null, legacyPayload);

		assertFalse(recipient.getById(folder.getId()).isHidden());
		assertTrue(recipient.getById(waypoint.getId()).isHidden());
	}

	@Test
	void sharedFolderSnapshotIsStableAfterImport() {
		WaypointManager sender = new WaypointManager();
		Waypoint member = sender.createWaypointWithId("member-id", new BlockPos(1, 64, 2), "Base", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		Waypoint folder = sender.createWaypointWithId("folder-id", BlockPos.ZERO, "Shared Folder", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		sender.addMemberToFolder(folder, member);
		WaypointManager recipient = new WaypointManager();

		var original = WaypointSharingCodec.snapshotFolder(sender, folder.getId());
		WaypointSharingCodec.replaceSharedFolder(recipient, null, original);
		var roundTrip = WaypointSharingCodec.snapshotFolder(recipient, folder.getId());

		assertEquals(original, roundTrip);
		assertEquals(WaypointSharingCodec.hash(original), WaypointSharingCodec.hash(roundTrip));
	}

	@Test
	void databaseObjectOrderingMustNotBecomeTheLocalChangeBaseline() {
		WaypointManager sender = new WaypointManager();
		Waypoint folder = sender.createEmptyFolder("Shared Folder", 0x55AAEE);
		Waypoint member = sender.createWaypointWithId("member-id", new BlockPos(101, 80, 101), "Point", 0x55AAEE,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		sender.addMemberToFolder(folder, member);
		var original = WaypointSharingCodec.snapshotFolder(sender, folder.getId());
		var remote = new com.google.gson.JsonObject();
		original.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
			.forEach(entry -> remote.add(entry.getKey(), entry.getValue().deepCopy()));
		assertEquals(original, remote);
		assertNotEquals(WaypointSharingCodec.hash(original), WaypointSharingCodec.hash(remote));
		WaypointManager recipient = new WaypointManager();
		String localId = WaypointSharingCodec.replaceSharedFolder(recipient, null, remote);
		var baseline = WaypointSharingCodec.snapshotFolder(recipient, localId);
		assertEquals(original, baseline);
		assertEquals(WaypointSharingCodec.hash(original), WaypointSharingCodec.hash(baseline));
		assertEquals(WaypointSharingCodec.hash(baseline),
			WaypointSharingCodec.hash(WaypointSharingCodec.snapshotFolder(recipient, localId)));
	}

	@Test
	void legacyInitialLabelIsMaterializedForTheRecipient() {
		WaypointManager sender = new WaypointManager();
		Waypoint member = sender.createWaypointWithId("member-id", new BlockPos(1, 64, 2), "Base", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		member.clearSourcePresetId();
		member.clearLabelComposition();
		member.clearLabelGlobals();
		member.setLabelType(Waypoint.LabelType.INITIAL);
		Waypoint folder = sender.createWaypointWithId("folder-id", BlockPos.ZERO, "Shared Folder", 0xCC8844,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		sender.addMemberToFolder(folder, member);
		WaypointManager recipient = new WaypointManager();

		WaypointSharingCodec.replaceSharedFolder(recipient, null,
			WaypointSharingCodec.snapshotFolder(sender, folder.getId()));

		Waypoint imported = recipient.getById("member-id");
		assertEquals(Waypoint.LabelType.STYLIST, imported.getLabelType());
		assertNotNull(LabelPresetStore.effectiveComposition(imported, null));
	}

	@Test
	void sharedAppearanceUpdatesEveryVisualFieldInPlace() {
		WaypointManager sender = new WaypointManager();
		Waypoint member = sender.createWaypointWithId("member-id", new BlockPos(4, 70, 9), "Base", 0x44AAEE,
			"minecraft:diamond_block", false, Waypoint.Type.NORMAL);
		member.setOutlineOpacityPercentOverride(73);
		member.setFillOpacityPercentOverride(24);
		member.setIconScaleOverride(1.65F);
		member.setBlockModelShape(BlockModelShape.fromVoxelShape(Shapes.box(0.0, 0.0, 0.0, 0.75, 1.0, 0.5)));
		LabelComposition firstStyle = BuiltInPresets.compositionFor("builtin.icon");
		firstStyle.icon.source = IconElement.Source.BLOCK;
		firstStyle.icon.iconId = "minecraft:emerald_block";
		member.setLabelComposition(firstStyle);
		member.setLabelType(Waypoint.LabelType.STYLIST);
		Waypoint folder = sender.createWaypointWithId("folder-id", BlockPos.ZERO, "Shared Folder", 0x44AAEE,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		sender.addMemberToFolder(folder, member);

		WaypointManager recipient = new WaypointManager();
		WaypointSharingCodec.replaceSharedFolder(recipient, null,
			WaypointSharingCodec.snapshotFolder(sender, folder.getId()));
		Waypoint received = recipient.getById("member-id");
		assertEquals("minecraft:diamond_block", received.getIconId());
		assertEquals("minecraft:emerald_block", received.getLabelComposition().icon.iconId);
		assertEquals(73, received.getOutlineOpacityPercentOverride());
		assertEquals(24, received.getFillOpacityPercentOverride());
		assertEquals(1.65F, received.getIconScaleOverride());
		assertTrue(member.getBlockModelShape().sameAs(received.getBlockModelShape()));

		member.setIconId("minecraft:gold_block");
		LabelComposition nextStyle = BuiltInPresets.compositionFor("builtin.icon");
		nextStyle.icon.source = IconElement.Source.BLOCK;
		nextStyle.icon.iconId = "minecraft:redstone_block";
		member.setLabelComposition(nextStyle);
		member.setOutlineOpacityPercentOverride(41);
		WaypointSharingCodec.replaceSharedFolder(recipient, folder.getId(),
			WaypointSharingCodec.snapshotFolder(sender, folder.getId()));

		assertSame(received, recipient.getById("member-id"));
		assertEquals("minecraft:gold_block", received.getIconId());
		assertEquals("minecraft:redstone_block", received.getLabelComposition().icon.iconId);
		assertEquals(41, received.getOutlineOpacityPercentOverride());
	}

	@Test
	void recipientDefaultsPolicyKeepsLocalPresetAndIconWhileSyncingOtherChanges() {
		WaypointManager sender = new WaypointManager();
		Waypoint member = sender.createWaypointWithId("member-id", new BlockPos(2, 65, 8), "Base", 0x55BB88,
			"minecraft:diamond_block", false, Waypoint.Type.NORMAL);
		member.setLabelComposition(BuiltInPresets.compositionFor("builtin.text"));
		member.setLabelType(Waypoint.LabelType.STYLIST);
		Waypoint folder = sender.createWaypointWithId("folder-id", BlockPos.ZERO, "Shared Folder", 0x55BB88,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		sender.addMemberToFolder(folder, member);

		var firstPayload = WaypointSharingCodec.snapshotFolder(sender, folder.getId(),
			WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS);
		var memberJson = firstPayload.getAsJsonArray("items").asList().stream()
			.map(element -> element.getAsJsonObject())
			.filter(item -> "member-id".equals(item.get("id").getAsString()))
			.findFirst().orElseThrow();
		assertFalse(memberJson.has("icon"));
		assertFalse(memberJson.has("label"));
		assertEquals(WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS,
			WaypointSharingCodec.appearancePolicy(firstPayload));

		WaypointManager recipient = new WaypointManager();
		WaypointSharingCodec.replaceSharedFolder(recipient, null, firstPayload);
		Waypoint received = recipient.getById("member-id");
		received.setIconId("minecraft:copper_block");
		LabelComposition localStyle = BuiltInPresets.compositionFor("builtin.icon");
		localStyle.icon.source = IconElement.Source.BLOCK;
		localStyle.icon.iconId = "minecraft:lapis_block";
		received.setLabelComposition(localStyle);
		received.setLabelType(Waypoint.LabelType.STYLIST);

		member.setName("Renamed Base");
		member.setIconId("minecraft:gold_block");
		LabelComposition senderStyle = BuiltInPresets.compositionFor("builtin.icon");
		senderStyle.icon.source = IconElement.Source.BLOCK;
		senderStyle.icon.iconId = "minecraft:redstone_block";
		member.setLabelComposition(senderStyle);
		WaypointSharingCodec.replaceSharedFolder(recipient, folder.getId(),
			WaypointSharingCodec.snapshotFolder(sender, folder.getId(), WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS));

		assertEquals("Renamed Base", received.getName());
		assertEquals("minecraft:copper_block", received.getIconId());
		assertEquals("minecraft:lapis_block", received.getLabelComposition().icon.iconId);
	}

	private static com.google.gson.JsonObject item(com.google.gson.JsonObject snapshot, String id) {
		return snapshot.getAsJsonArray("items").asList().stream()
			.map(element -> element.getAsJsonObject())
			.filter(item -> id.equals(item.get("id").getAsString()))
			.findFirst()
			.orElseThrow();
	}
}
