package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class XaeroImportPositionsTest {
	@Test
	void resolvesOverlapsInManagerOrderAndIndexesOnlyRequestedBlocks() {
		WaypointManager manager = new WaypointManager();
		var small = point("small", 0, Waypoint.Type.CLUMP);
		var large = point("large", 1, Waypoint.Type.CLUMP);
		var first = point("first", 2, Waypoint.Type.NORMAL);
		var second = point("second", 2, Waypoint.Type.NORMAL);
		var data = new ClumpData("large");
		var extra = new ClumpData("small");
		for (int x = -6; x < 500; x++) {
			var member = new ClumpData.Member(pos(x), "", 0x123456, "minecraft:stone");
			data.putMember(member);
			if (x == 2 || x == 3) extra.putMember(member);
		}
		manager.replaceAll(List.of(small, large, first, second), Map.of("small", extra, "large", data));
		var rows = new ArrayList<XaeroWaypointParser.Parsed>();
		for (int x = -10; x <= 20; x++) {
			rows.add(new XaeroWaypointParser.Parsed("Incoming", x, 65, -2, null, false));
		}
		rows.add(rows.get(0));
		var positions = new XaeroImportPositions(manager, rows);
		for (var row : rows) {
			BlockPos pos = XaeroImportPositions.position(row);
			assertSame(manager.getWaypointAt(pos), positions.at(pos));
		}
		assertSame(first, positions.at(pos(2)));
		assertSame(small, positions.at(pos(3)));
		assertNull(positions.at(pos(300)));
		Waypoint added = point("new", -10, Waypoint.Type.NORMAL);
		positions.added(added);
		assertSame(added, positions.at(XaeroImportPositions.position(rows.get(rows.size() - 1))));
	}

	private static BlockPos pos(int x) {
		return new BlockPos(x, 64, -2);
	}

	private static Waypoint point(String id, int x, Waypoint.Type type) {
		return new Waypoint(id, pos(x), id, 0xffffff, "minecraft:stone", false, type);
	}
}
