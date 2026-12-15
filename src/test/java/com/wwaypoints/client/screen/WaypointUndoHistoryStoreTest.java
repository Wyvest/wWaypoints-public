package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointStorage;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WaypointUndoHistoryStoreTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final String NETHER = "minecraft:the_nether";
	private static final String CUSTOM = "test:mines";
	private final WaypointStorage.WorldLocation home = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "History");
	private final WaypointStorage.WorldLocation server = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, "History");
	private Field dimension;
	private String previousDimension;
	private WaypointStorage.WorldLocation previousLocation;

	@BeforeEach
	void setUp() throws ReflectiveOperationException {
		dimension = WaypointsClient.class.getDeclaredField("activeDimensionId");
		dimension.setAccessible(true);
		previousDimension = WaypointsClient.getActiveDimensionId();
		previousLocation = WaypointStorage.getActiveLocation();
		WaypointStorage.setActiveLocation(home);
		dimension.set(null, OVERWORLD);
	}

	@AfterEach
	void restore() throws IllegalAccessException {
		for (var location : List.of(home, server)) {
			WaypointStorage.setActiveLocation(location);
			for (String id : List.of(OVERWORLD, NETHER, CUSTOM)) WaypointUndoHistoryStore.invalidateDimension(id);
		}
		WaypointStorage.setActiveLocation(previousLocation);
		dimension.set(null, previousDimension);
	}

	@Test
	void switchingAndClosingBackInThePlayersDimensionCannotMoveUndoOrRedo() throws IllegalAccessException {
		UndoState before = snapshot("home");
		WaypointListUndoController.pushUndoState(before);
		UndoHistory homeHistory = WaypointUndoHistoryStore.current();
		UndoState after = snapshot("renamed");
		assertSame(before, WaypointUndoStackModel.undoTarget(homeHistory.undoStack, homeHistory.redoStack, after));

		dimension.set(null, NETHER);
		assertTrue(WaypointUndoHistoryStore.current().redoStack.isEmpty());
		assertFalse(WaypointListUndoController.belongsToCurrentContext(after));
		WaypointListUndoController.pushUndoState(before);
		assertTrue(WaypointUndoHistoryStore.current().undoStack.isEmpty());
		UndoState fortress = snapshot("fortress");
		WaypointListUndoController.pushUndoState(fortress);
		dimension.set(null, CUSTOM);
		assertTrue(WaypointUndoHistoryStore.current().undoStack.isEmpty());

		dimension.set(null, OVERWORLD);
		assertSame(homeHistory, WaypointUndoHistoryStore.current());
		assertTrue(homeHistory.undoStack.isEmpty());
		assertSame(after, WaypointUndoStackModel.redoTarget(homeHistory.undoStack, homeHistory.redoStack, before, 50));
		dimension.set(null, NETHER);
		assertSame(fortress, WaypointUndoHistoryStore.current().undoStack.peek());
		assertTrue(WaypointUndoHistoryStore.current().redoStack.isEmpty());
	}

	@Test
	void aServerAndSingleplayerSaveWithTheSameNameCannotShareSnapshots() {
		UndoState local = snapshot("local");
		WaypointListUndoController.pushUndoState(local);
		WaypointStorage.setActiveLocation(server);
		assertFalse(local.context.isCurrent());
		assertFalse(WaypointListUndoController.belongsToCurrentContext(local));
		assertTrue(WaypointUndoHistoryStore.current().undoStack.isEmpty());
		WaypointListUndoController.pushUndoState(snapshot("remote"));
		WaypointStorage.setActiveLocation(home);
		assertTrue(local.context.isCurrent());
		assertSame(local, WaypointUndoHistoryStore.current().undoStack.peek());
	}

	@Test
	void copyingIntoAnotherDimensionRetiresOnlyItsPreviousHistory() throws IllegalAccessException {
		dimension.set(null, NETHER);
		WaypointListUndoController.pushUndoState(snapshot("before copy"));
		dimension.set(null, OVERWORLD);
		UndoState source = snapshot("source");
		WaypointListUndoController.pushUndoState(source);
		WaypointUndoHistoryStore.invalidateDimension(NETHER);
		assertSame(source, WaypointUndoHistoryStore.current().undoStack.peek());
		dimension.set(null, NETHER);
		assertTrue(WaypointUndoHistoryStore.current().undoStack.isEmpty());
	}

	@Test
	void changesOutsideTheEditorRetireBothDirectionsAndDelayedPushes() {
		UndoState pendingDrop = snapshot("before gameplay change");
		WaypointListUndoController.pushUndoState(pendingDrop);
		WaypointListUndoController.pushUndoState(snapshot("second edit"));
		UndoHistory history = WaypointUndoHistoryStore.current();
		assertNotNull(WaypointUndoStackModel.undoTarget(history.undoStack, history.redoStack, snapshot("third edit")));
		assertFalse(history.undoStack.isEmpty());
		assertFalse(history.redoStack.isEmpty());

		WaypointUndoHistoryStore.invalidateDimension(OVERWORLD);
		WaypointListUndoController.pushUndoState(pendingDrop);
		assertTrue(WaypointUndoHistoryStore.current().undoStack.isEmpty());
		assertTrue(WaypointUndoHistoryStore.current().redoStack.isEmpty());
		assertFalse(WaypointListUndoController.belongsToCurrentContext(pendingDrop));

		UndoState newEdit = snapshot("new edit");
		WaypointListUndoController.pushUndoState(newEdit);
		assertSame(newEdit, WaypointUndoHistoryStore.current().undoStack.peek());
	}

	@Test
	void aDelayedConfirmationIsValidOnlyInItsOriginalSave() throws IllegalAccessException {
		var stillHere = WaypointUndoHistoryStore.currentSaveGuard();
		assertTrue(stillHere.getAsBoolean());
		dimension.set(null, NETHER);
		assertFalse(stillHere.getAsBoolean());
		dimension.set(null, OVERWORLD);
		WaypointStorage.setActiveLocation(server);
		assertFalse(stillHere.getAsBoolean());
	}

	private static UndoState snapshot(String name) {
		WaypointManager manager = new WaypointManager();
		Waypoint point = new Waypoint("same-id", BlockPos.ZERO, name, 0x336699, "minecraft:stone", false, Waypoint.Type.NORMAL);
		manager.replaceAll(List.of(point), Map.of());
		return WaypointUndoSnapshotService.capture(manager, point.getId(), Set.of(), 0, 0, "");
	}
}
