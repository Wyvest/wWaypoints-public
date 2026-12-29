package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.screen.WaypointListCoordinateDraft.Texts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListCoordinateDraftTest {
	private static final Texts SAVED = new Texts("100", "64", "-20");

	private static Texts merge(Texts typed, Texts filled, Texts saved) {
		return WaypointListCoordinateDraft.merge(typed, filled, saved);
	}

	@Test
	void unfinishedTextSurvivesWhenTheWaypointIsUnchanged() {
		for (Texts typed : new Texts[]{new Texts("-", "64", "-20"), new Texts("100", "~-", "-20"),
			new Texts("100", "64", ""), new Texts("500", "64", "-")}) {
			assertEquals(typed, merge(typed, SAVED, SAVED));
		}
	}

	@Test
	void aNewerValueOfTheSameCoordinateWins() {
		assertEquals(new Texts("7", "64", "-20"), merge(new Texts("-", "64", "-20"), SAVED, new Texts("7", "64", "-20")));
	}

	@Test
	void aNewerValueOfAnotherCoordinateIsShownBesideTheUnfinishedOne() {
		assertEquals(new Texts("-", "70", "-20"), merge(new Texts("-", "64", "-20"), SAVED, new Texts("100", "70", "-20")));
	}

	@Test
	void completeCoordinatesAlwaysShowWhatIsSaved() {
		assertEquals(SAVED, merge(new Texts("500", "64", "-20"), SAVED, SAVED));
		Texts moved = new Texts("7", "64", "-20");
		assertEquals(moved, merge(new Texts("-", "64", "33"), SAVED, moved), "Nothing is left unfinished, so nothing unsaved may show");
	}

	@Test
	void aCoordinateSavedWhileTypingBecomesTheNewStartingPoint() {
		Texts saved = new Texts("12", "64", "-20");
		Texts filled = WaypointListCoordinateDraft.afterEdit(new Texts("12", "64", "-20"), SAVED, saved);
		assertEquals(saved, filled);
		filled = WaypointListCoordinateDraft.afterEdit(new Texts("-", "64", "-20"), filled, saved);
		assertEquals(saved, filled, "Unfinished text is not a saved value");
		assertEquals(new Texts("-", "64", "-20"), merge(new Texts("-", "64", "-20"), filled, saved));
	}

	@Test
	void savedTextsMatchWhatTheEditorShows() {
		Waypoint waypoint = new Waypoint("id", new BlockPos(100, 64, -20), "", 0xFFFFFF, "", false, Waypoint.Type.NORMAL);
		assertEquals(SAVED, Texts.of(waypoint));
		waypoint.setDynamicY(true);
		assertEquals(new Texts("100", waypoint.getDynamicYLabel(), "-20"), Texts.of(waypoint));
	}

	@Test
	void resizingAndLiveRefreshesCaptureBeforeTheFieldsAreFilledAgain() throws IOException {
		assertOrder("WaypointListInitControlsCoordinator.java", "screen.clearWaypointWidgets();", "screen.finishInitLayoutAndRestoreSelection(");
		assertOrder("WaypointListTickController.java", "WaypointListNavigationActions.reloadNavigation(screen);",
			"WaypointListSelectionController.reconcileVisibleSelection(screen);");
	}

	private static void assertOrder(String file, String firstChange, String lastChange) throws IOException {
		String source = Files.readString(Path.of("src/client/java/com/wwaypoints/client/screen").resolve(file));
		int capture = source.indexOf("WaypointListCoordinateDraft.capture(screen)");
		assertTrue(capture >= 0 && capture < source.indexOf(firstChange), file);
		assertTrue(source.indexOf(lastChange) < source.indexOf("WaypointListCoordinateDraft.restore(screen, coordinateDraft)"), file);
	}
}
