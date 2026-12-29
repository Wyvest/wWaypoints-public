package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.screen.WaypointCoordinateEdits.Text;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointCoordinateEditsTest {
	private final Waypoint waypoint = new Waypoint("id", new BlockPos(100, 64, 200), "", 0xFFFFFF, "", false, Waypoint.Type.NORMAL);
	private final WaypointCoordinateEdits edits = new WaypointCoordinateEdits();

	WaypointCoordinateEditsTest() { edits.filled(Text.of(waypoint)); }

	@Test
	void anotherPlayersMoveSurvivesAnEditOfADifferentAxis() {
		waypoint.setPosition(new BlockPos(100, 70, 300));
		assertEquals(new Text("101", "70", "300"), edits.resolve(new Text("101", "64", "200"), waypoint));
	}

	@Test
	void aHeightThatStartedToFollowThePlayerIsKept() {
		waypoint.setDynamicY(true);
		waypoint.setDynamicYOffset(2.0);
		assertEquals(waypoint.getDynamicYLabel(), edits.resolve(new Text("101", "64", "200"), waypoint).y());
	}

	@Test
	void editingAnyAxisWithoutAnOutsideChangeKeepsTheOthers() {
		for (Text typed : new Text[] {new Text("5", "64", "200"), new Text("100", "5", "200"), new Text("100", "64", "5"),
			new Text("100", "~2", "200"), new Text("", "64", "200"), new Text("-", "64", "200")}) {
			edits.filled(Text.of(waypoint));
			assertEquals(typed, edits.resolve(typed, waypoint));
		}
	}

	@Test
	void aTypedValueStaysAfterItsPositionWasRefused() {
		edits.resolve(new Text("101", "64", "200"), waypoint);
		waypoint.setPosition(new BlockPos(150, 64, 300));
		assertEquals(new Text("101", "9", "300"), edits.resolve(new Text("101", "9", "200"), waypoint));
	}

	@Test
	void typingTheOriginalNumberAgainIsStillAnEdit() {
		edits.resolve(new Text("10", "64", "200"), waypoint);
		waypoint.setPosition(new BlockPos(10, 64, 200));
		assertEquals(new Text("100", "64", "200"), edits.resolve(new Text("100", "64", "200"), waypoint));
	}

	@Test
	void selectingAgainForgetsWhatWasTyped() {
		edits.resolve(new Text("101", "64", "200"), waypoint);
		edits.filled(Text.of(waypoint));
		waypoint.setPosition(new BlockPos(150, 64, 200));
		assertEquals(new Text("150", "64", "7"), edits.resolve(new Text("100", "64", "7"), waypoint));
	}
}
