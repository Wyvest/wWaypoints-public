package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointListHoverDistanceTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final String NETHER = "minecraft:the_nether";

	@Test void normalDistanceUsesThreeAxesAndExistingCompactBrackets() {
		assertEquals("[13m]", label(waypoint("normal", Waypoint.Type.NORMAL, 3, 4, 12), null));
		assertEquals("[1.5K]", label(waypoint("far", Waypoint.Type.NORMAL, 1500, 0, 0), null));
	}

	@Test void groupsUseDetailsRepresentativePositionInsteadOfNearestMemberOrStoredPosition() {
		Waypoint group = waypoint("group", Waypoint.Type.GROUP, 1000, 0, 0);
		Waypoint first = waypoint("first", Waypoint.Type.NORMAL, 10, 0, 0);
		Waypoint last = waypoint("last", Waypoint.Type.NORMAL, 30, 0, 0);
		GroupData data = new GroupData(group.getId());
		data.addMember(first.getId());
		data.addMember(last.getId());
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(group, first, last), Map.of(), Map.of(group.getId(), data));
		assertEquals("[20m]", label(group, manager));
	}

	@Test void clumpsUseMemberAverage() {
		Waypoint clump = waypoint("clump", Waypoint.Type.CLUMP, 1000, 0, 0);
		ClumpData data = new ClumpData(clump.getId());
		data.putMember(new ClumpData.Member(new BlockPos(10, 0, 0), "", 0, ""));
		data.putMember(new ClumpData.Member(new BlockPos(30, 0, 0), "", 0, ""));
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(clump), Map.of(clump.getId(), data));
		assertEquals("[20m]", label(clump, manager));
	}

	@Test void emptyGroupFallsBackToItsStoredPosition() {
		assertEquals("[12m]", label(waypoint("empty", Waypoint.Type.GROUP, 12, 0, 0), new WaypointManager()));
	}

	@Test void dynamicYUsesHorizontalDistanceLikeTheWorldLabel() {
		Waypoint waypoint = waypoint("dynamic", Waypoint.Type.NORMAL, 3, 1000, 4);
		waypoint.setDynamicY(true);
		waypoint.setDynamicYOffset(20);
		assertEquals("[5m]", label(waypoint, null));
	}

	@Test void crossDimensionDistanceProjectsPlayerIntoViewedCoordinates() {
		Waypoint target = waypoint("target", Waypoint.Type.NORMAL, 0, 0, 0);
		assertEquals("[10m]", WaypointListHoverDistance.label(target, null, new BlockPos(80, 0, 0), OVERWORLD, NETHER));
		assertEquals("[80m]", WaypointListHoverDistance.label(target, null, new BlockPos(10, 0, 0), NETHER, OVERWORLD));
		assertEquals("[1m]", WaypointListHoverDistance.label(target, null, new BlockPos(-1, 0, 0), OVERWORLD, NETHER));
		assertEquals("", WaypointListHoverDistance.label(target, null, BlockPos.ZERO, OVERWORLD, "minecraft:the_end"));
	}

	@Test void foldersAndMissingPlayerHaveNoDistance() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER, 10, 0, 0);
		assertEquals("", label(folder, null));
		assertEquals("", WaypointListHoverDistance.label(waypoint("normal", Waypoint.Type.NORMAL, 10, 0, 0), null, null, OVERWORLD, OVERWORLD));
	}

	private static String label(Waypoint waypoint, WaypointManager manager) {
		return WaypointListHoverDistance.label(waypoint, manager, BlockPos.ZERO, OVERWORLD, OVERWORLD);
	}

	private static Waypoint waypoint(String id, Waypoint.Type type, int x, int y, int z) {
		return new Waypoint(id, new BlockPos(x, y, z), id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
