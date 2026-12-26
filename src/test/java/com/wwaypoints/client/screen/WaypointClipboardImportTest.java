package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointClipboard;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointClipboardImportTest {
	private static final BlockPos FIRST = new BlockPos(1, 64, 1);
	private static final BlockPos SECOND = new BlockPos(2, 64, 1);

	@Test
	void pastedClumpKeepsEachBlocksColorAndIcon() {
		Waypoint clump = new Waypoint("clump", FIRST, "Clump", 0x112233, "minecraft:stone", false, Waypoint.Type.CLUMP);
		ClumpData data = new ClumpData("clump");
		data.putMember(new ClumpData.Member(FIRST, "", 0xFF0000, "minecraft:chest"));
		data.putMember(new ClumpData.Member(SECOND, "", 0x00FF00, "minecraft:barrel"));

		ClumpData pasted = paste(WaypointClipboard.toClipboardJson(
			List.of(clump), Map.of("clump", data), Map.of(), Map.of()));

		assertMember(pasted, FIRST, 0xFF0000, "minecraft:chest");
		assertMember(pasted, SECOND, 0x00FF00, "minecraft:barrel");
	}

	@Test
	void olderClipboardBlocksWithoutAStyleTakeTheClumps() {
		ClumpData pasted = paste("""
			{"format":"wwaypoints-waypoint-clipboard","formatVersion":1,"waypoints":[
			{"id":"clump","type":"CLUMP","x":1,"y":64,"z":1,"h":0,"s":1,"v":1,"iconId":"minecraft:stone",
			"members":[{"x":1,"y":64,"z":1},{"x":2,"y":64,"z":1,"color":255}]}]}
			""");

		assertMember(pasted, FIRST, 0xFF0000, "minecraft:stone");
		assertMember(pasted, SECOND, 0x0000FF, "minecraft:stone");
	}

	@Test
	void pasteThatAddsNothingRecordsNoUndoStep() {
		WaypointManager manager = new WaypointManager();
		manager.createWaypoint(FIRST, "Here", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		WaypointClipboard.Parsed parsed = new WaypointClipboard.Parsed(List.of(
			new Waypoint("copy", FIRST, "Here", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL)),
			Map.of(), Map.of(), Map.of());
		List<String> calls = new ArrayList<>();

		int imported = WaypointClipboardImportActions.importParsed(parsed, false, manager, () -> null, null, Set.of(),
			() -> { }, () -> calls.add("undo"), () -> { }, new HashSet<>(), () -> { }, () -> { }, () -> { }, calls::add);

		assertEquals(0, imported);
		assertEquals(List.of("Skipped 1 overlapping waypoint."), calls);
	}

	private static ClumpData paste(String json) {
		ClipboardImportBatch batch = WaypointClipboardImportService.prepareBatch(
			WaypointClipboard.parse(json), new WaypointManager());
		return batch.newClumps.get(batch.imported.get(0).getId());
	}

	private static void assertMember(ClumpData clump, BlockPos pos, int rgb, String iconId) {
		ClumpData.Member member = clump.getMembersByPos().get(pos);
		assertEquals(rgb, member.color() & 0xFFFFFF);
		assertEquals(iconId, member.iconId());
	}
}
