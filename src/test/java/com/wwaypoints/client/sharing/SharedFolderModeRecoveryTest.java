package com.wwaypoints.client.sharing;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.TransientWaypointFilter;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class SharedFolderModeRecoveryTest {
	@Test
	void recoveryTreeSurvivesPartyRemovalWithIndependentIdsAndMembership() {
		WaypointManager manager = new WaypointManager();
		Waypoint party = manager.createEmptyFolder("Friends", 0x445566);
		Waypoint member = manager.createWaypointWithId("member", new BlockPos(12, 70, -4), "Home", 0x55AAFF,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		manager.addMemberToFolder(party, member);
		var originalIds = WaypointSharingCodec.containerTreeIds(manager, party.getId());
		Waypoint recovery = SharedFolderModeRecovery.copy(manager, party);
		assertNotNull(recovery);
		var recoveryIds = WaypointSharingCodec.containerTreeIds(manager, recovery.getId());
		assertTrue(Collections.disjoint(originalIds, recoveryIds));
		assertEquals(2, recoveryIds.size());
		assertSame(party, manager.getById(party.getId()));
		assertTrue(SharedFolderDraftService.isDraft(recovery));
		var saved = TransientWaypointFilter.filter(manager.getWaypoints(), java.util.Map.of(), java.util.Map.of(),
			java.util.Map.of(party.getId(), manager.getFolderData(party.getId()),
				recovery.getId(), manager.getFolderData(recovery.getId())), originalIds);
		assertEquals(recoveryIds, saved.waypoints().stream().map(Waypoint::getId).collect(java.util.stream.Collectors.toSet()));
		assertTrue(saved.folders().containsKey(recovery.getId()));
		assertFalse(saved.folders().containsKey(party.getId()));
		WaypointSharingCodec.removeFolderTree(manager, party.getId());
		assertEquals(recoveryIds, WaypointSharingCodec.containerTreeIds(manager, recovery.getId()));
		String copiedMember = manager.getFolderData(recovery.getId()).getMemberIds().get(0);
		assertEquals("Home", manager.getById(copiedMember).getName());
		assertEquals(new BlockPos(12, 70, -4), manager.getById(copiedMember).getPosition());
	}
}
