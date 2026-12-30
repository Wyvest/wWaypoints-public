package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.client.SharedFolderFixture;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class SharedFolderKeptCopiesTest {
	@TempDir Path directory;
	private final WaypointManager owner = SharedFolderFixture.folder("Base");
	private final WaypointManager player = new WaypointManager();

	@Test void anEditedCopyOfTheSameFolderIsKeptNextToTheSharedOne() {
		var state = joinedAndLeft();
		player.getById("home").setName("My home");
		SharedFolderFixture.add(player, "extra", "Extra");

		assertEquals("Base (my copy)", join(state));

		Waypoint copy = named("Base (my copy)");
		assertEquals(List.of("My home", "Extra"), player.getFolderMembers(copy.getId()).stream().map(Waypoint::getName).toList());
		assertEquals(List.of("Home"), player.getFolderMembers("root").stream().map(Waypoint::getName).toList());
	}

	@Test void anUntouchedCopyBecomesTheSharedFolderAgainEvenWhenTheFriendWentOn() {
		var state = joinedAndLeft();
		owner.getById("home").setName("New home");

		assertNull(join(state));

		assertEquals(2, player.getWaypoints().size());
		assertEquals("New home", player.getById("home").getName());
	}

	@Test void anUntouchedCopyIsRecognisedAfterARestart() {
		joinedAndLeft();
		SharingEditAttribution.remove(Set.of("root", "home"));

		assertNull(join(new SharingStateStore(directory.resolve("restarted.json"))));

		assertEquals(2, player.getWaypoints().size());
	}

	@Test void aDifferentFolderDoesNotReplaceAWaypointKeptElsewhere() {
		var state = joinedAndLeft();
		player.getById("home").setName("My home");
		owner.createWaypointWithId("second", BlockPos.ZERO, "Second", 0x55AAFF, "minecraft:grass_block", false, Waypoint.Type.FOLDER);
		owner.removeWaypointFromFolder("home");
		owner.addMemberToFolder(owner.getById("second"), owner.getById("home"));
		JsonObject second = WaypointSharingCodec.snapshotFolder(owner, "second");

		assertNull(SharedFolderKeptCopies.setAside(player, state, Set.of(), second));
		WaypointSharingCodec.replaceSharedFolder(player, null, second);

		assertEquals(List.of("My home"), player.getFolderMembers("root").stream().map(Waypoint::getName).toList());
		assertEquals(List.of("Home"), player.getFolderMembers("second").stream().map(Waypoint::getName).toList());
		assertEquals("Base", player.getById("root").getName());
	}

	@Test void treesThatStillSyncKeepTheirIds() {
		var state = joinedAndLeft();
		player.getById("home").setName("Edited");
		assertNull(SharedFolderKeptCopies.setAside(player, state, Set.of("root", "home"), wire()), "Party Folder");
		state.put(new SharingStateStore.FolderState("other", "root", "server", "world", "overworld", 1, "hash", false));
		assertNull(join(state));
		assertEquals(2, player.getWaypoints().size());
	}

	@Test void aFirstJoinAndUnrelatedWaypointsAreLeftAlone() {
		Waypoint own = player.createWaypointWithId("own", BlockPos.ZERO, "Own", 0x55AAFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL);
		assertNull(join(store()));
		assertSame(own, player.getById("own"));
		assertEquals(3, player.getWaypoints().size());
	}

	@Test void aKeptClumpStaysComplete() {
		Waypoint clump = owner.createWaypointWithId("clump", BlockPos.ZERO, "Tower", 0x55AAFF, "minecraft:grass_block", false, Waypoint.Type.CLUMP);
		owner.addMemberToClump(clump, new BlockPos(0, 64, 0), "");
		owner.addMemberToClump(clump, new BlockPos(0, 65, 0), "");
		owner.addMemberToFolder(owner.getById("root"), clump);
		var state = joinedAndLeft();
		int blocks = player.getClumpData("clump").size();
		player.getById("clump").setName("My tower");

		assertNotNull(join(state));

		assertEquals(blocks, player.getClumpData(named("My tower").getId()).size());
		assertEquals(blocks, player.getClumpData("clump").size());
	}

	private SharingStateStore store() { return new SharingStateStore(directory.resolve("sharing.json")); }

	private JsonObject wire() { return WaypointSharingCodec.snapshotFolder(owner, "root"); }

	private SharingStateStore joinedAndLeft() {
		var state = store();
		state.selectAccount("Player");
		WaypointSharingCodec.replaceSharedFolder(player, null, wire());
		state.put(new SharingStateStore.FolderState("remote", "root", "server", "world", "overworld", 1,
			WaypointSharingCodec.hash(WaypointSharingCodec.snapshotFolder(player, "root")), false));
		state.remove("remote");
		return state;
	}

	private String join(SharingStateStore state) {
		String kept = SharedFolderKeptCopies.setAside(player, state, Set.of(), wire());
		WaypointSharingCodec.replaceSharedFolder(player, null, wire());
		return kept;
	}

	private Waypoint named(String name) {
		return player.getWaypoints().stream().filter(waypoint -> name.equals(waypoint.getName())).findFirst().orElseThrow();
	}
}
