package com.wwaypoints.client;

import com.wwaypoints.client.screen.WaypointUndoHistoryStore;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class QuickWaypointSharingTest {
	@Test
	void heldRemovalNotifiesImmediatelyButPersistsOnlyOnRelease() throws Exception {
		WaypointManager manager = new WaypointManager();
		BlockPos pos = new BlockPos(10, 70, 10);
		Waypoint first = manager.createWaypoint(pos, "", 0, "", false, Waypoint.Type.NORMAL);
		AtomicInteger changes = new AtomicInteger();
		AtomicInteger saves = new AtomicInteger();
		var controller = controller(manager, changes, saves, () -> assertNull(manager.getById(first.getId())));
		set(controller, "paintSubtractMode", true);
		set(controller, "paintSubtractSinglesOnly", true);
		controller.paintAt(pos.asLong());
		assertEquals(1, changes.get());
		assertEquals(0, saves.get());
		controller.paintAt(pos.asLong());
		assertEquals(1, changes.get(), "Painting empty space must not queue another upload");
		var finish = QuickWaypointController.class.getDeclaredMethod("finishPaintSession");
		finish.setAccessible(true);
		finish.invoke(controller);
		assertEquals(1, saves.get());
	}

	@Test
	void heldClumpAdditionAndLastRemovalNotifyAfterCompleteMutation() throws Exception {
		WaypointManager manager = new WaypointManager();
		BlockPos pos = new BlockPos(20, 70, 20);
		Waypoint clump = manager.createWaypoint(pos, "", 0, "", false, Waypoint.Type.CLUMP);
		manager.setClumpOpen(clump.getId(), true);
		AtomicInteger changes = new AtomicInteger();
		var controller = controller(manager, changes, new AtomicInteger(), () -> {});
		set(controller, "paintClumpId", clump.getId());
		controller.paintAt(pos.asLong());
		assertTrue(manager.getClumpData(clump.getId()).contains(pos));
		assertEquals(1, changes.get());
		controller.paintAt(pos.asLong());
		assertEquals(1, changes.get());
		set(controller, "paintSubtractMode", true);
		controller.paintAt(pos.asLong());
		assertNull(manager.getById(clump.getId()));
		assertEquals(2, changes.get());
	}

	@Test
	void lockedTargetDoesNotNotifyOrMutate() throws Exception {
		WaypointManager manager = new WaypointManager();
		BlockPos pos = new BlockPos(30, 70, 30);
		Waypoint locked = manager.createWaypoint(pos, "", 0, "", true, Waypoint.Type.NORMAL);
		AtomicInteger changes = new AtomicInteger();
		var controller = controller(manager, changes, new AtomicInteger(), () -> {});
		set(controller, "paintSubtractMode", true);
		set(controller, "paintSubtractSinglesOnly", true);
		controller.paintAt(pos.asLong());
		assertSame(locked, manager.getById(locked.getId()));
		assertEquals(0, changes.get());
	}

	@Test
	void aHeldKeyCannotCarryAnEraseIntoTheNextSaveOrSaveOnRelease() throws Exception {
		var manager = new WaypointManager();
		BlockPos pos = new BlockPos(10, 70, 10);
		manager.createWaypoint(pos, "", 0, "", false, Waypoint.Type.NORMAL);
		var saves = new AtomicInteger();
		var controller = controller(manager, new AtomicInteger(), saves, () -> {});
		var previous = WaypointStorage.getActiveLocation();
		try {
			WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "A"));
			var original = WaypointUndoHistoryStore.currentSaveGuard();
			set(controller, "pressOwner", original);
			set(controller, "down", true);
			set(controller, "held", true);
			set(controller, "paintSubtractMode", true);
			set(controller, "paintSubtractSinglesOnly", true);
			controller.paintAt(pos.asLong());
			assertTrue(manager.getWaypoints().isEmpty());
			assertFalse(controller.cancelStalePress(true));

			WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "B"));
			var fresh = manager.createWaypoint(pos, "", 0, "", false, Waypoint.Type.NORMAL);
			assertFalse(original.getAsBoolean());
			assertTrue(controller.cancelStalePress(true));
			assertTrue(controller.cancelStalePress(true));
			assertTrue(controller.cancelStalePress(false));
			assertFalse(controller.cancelStalePress(true));
			assertSame(fresh, manager.getWaypointAt(pos));
			assertEquals(0, saves.get());
		} finally {
			WaypointStorage.setActiveLocation(previous);
		}
	}

	private static QuickWaypointController controller(WaypointManager manager, AtomicInteger changes,
		AtomicInteger saves, Runnable onChange) {
		var context = (QuickWaypointController.Context) Proxy.newProxyInstance(
			QuickWaypointController.Context.class.getClassLoader(), new Class<?>[]{QuickWaypointController.Context.class},
			(proxy, method, args) -> switch (method.getName()) {
				case "waypointManager" -> manager;
				case "allowsWaypointInWaypointMenuNavigationScope" -> true;
				case "notifyWaypointsChanged" -> { onChange.run(); changes.incrementAndGet(); yield null; }
				case "saveWaypoints" -> { saves.incrementAndGet(); yield null; }
				default -> null;
			});
		return new QuickWaypointController(context);
	}

	private static void set(QuickWaypointController controller, String name, Object value) throws Exception {
		var field = QuickWaypointController.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(controller, value);
	}

	@Test
	void paintingRespectsLockedFoldersAndGroups() throws Exception {
		for (boolean group : new boolean[]{false, true}) {
			WaypointManager manager = new WaypointManager();
			BlockPos pos = new BlockPos(40, 70, 40);
			Waypoint member = manager.createWaypoint(pos, "", 0, "", false, Waypoint.Type.NORMAL);
			Waypoint container = group ? manager.createEmptyGroup("Locked", pos, 0) : manager.createEmptyFolder("Locked", 0);
			assertTrue(group ? manager.addMemberToGroup(container, member) : manager.addMemberToFolder(container, member));
			container.setLocked(true);
			AtomicInteger changes = new AtomicInteger();
			var controller = controller(manager, changes, new AtomicInteger(), () -> {});
			controller.paintAt(pos.asLong());
			set(controller, "paintSubtractMode", true);
			set(controller, "paintSubtractSinglesOnly", true);
			controller.paintAt(pos.asLong());
			assertSame(member, manager.getById(member.getId()));
			assertEquals(0, changes.get());
		}
	}

	@Test
	void aClumpInALockedFolderOnlyGrowsDuringThePressThatCreatedIt() throws Exception {
		WaypointManager manager = new WaypointManager();
		BlockPos pos = new BlockPos(50, 70, 50);
		Waypoint clump = manager.createWaypoint(pos, "", 0, "", false, Waypoint.Type.CLUMP);
		Waypoint folder = manager.createEmptyFolder("Locked", 0);
		assertTrue(manager.addMemberToFolder(folder, clump));
		folder.setLocked(true);
		var controller = controller(manager, new AtomicInteger(), new AtomicInteger(), () -> {});
		set(controller, "paintClumpId", clump.getId());
		controller.paintAt(pos.asLong());
		assertEquals(0, manager.getClumpData(clump.getId()).size());
		set(controller, "pressCreatedId", clump.getId());
		controller.paintAt(pos.asLong());
		assertEquals(1, manager.getClumpData(clump.getId()).size());
	}

	@Test
	void theHoldTimeoutWaitsForRelease() throws Exception {
		var controller = controller(new WaypointManager(), new AtomicInteger(), new AtomicInteger(), () -> {});
		set(controller, "down", true);
		set(controller, "tapPerformed", true);
		set(controller, "pressedAtMs", 1L);
		var tick = QuickWaypointController.class.getDeclaredMethod("continuePress", net.minecraft.client.Minecraft.class);
		tick.setAccessible(true);
		tick.invoke(controller, (Object) null);
		assertTrue(controller.cancelStalePress(true), "the held key must not start another tap");
		assertTrue(controller.cancelStalePress(false));
		assertFalse(controller.cancelStalePress(true));
	}

	@Test
	void paintingCanStartAtTheWorldOrigin() throws Exception {
		WaypointManager manager = new WaypointManager();
		Waypoint clump = manager.createWaypoint(BlockPos.ZERO, "", 0, "", false, Waypoint.Type.CLUMP);
		manager.setClumpOpen(clump.getId(), true);
		manager.addMemberToClump(clump, BlockPos.ZERO, "");
		manager.addMemberToClump(clump, new BlockPos(1, 0, 0), "");
		var controller = controller(manager, new AtomicInteger(), new AtomicInteger(), () -> {});
		set(controller, "tapPerformed", true);
		controller.enterPaintMode(false, false);
		assertFalse(manager.getClumpData(clump.getId()).contains(BlockPos.ZERO));
		assertTrue(manager.getClumpData(clump.getId()).contains(new BlockPos(1, 0, 0)));
	}

	@Test
	void tappingBesideAClumpInALockedContainerChangesNothing() throws Exception {
		for (boolean group : new boolean[]{false, true}) {
			WaypointManager manager = new WaypointManager();
			BlockPos clumpPos = new BlockPos(60, 70, 60), pos = clumpPos.east();
			Waypoint clump = manager.createWaypoint(clumpPos, "", 0, "", false, Waypoint.Type.CLUMP);
			manager.addMemberToClump(clump, clumpPos, "");
			Waypoint normal = manager.createWaypoint(pos, "Home", 0, "", false, Waypoint.Type.NORMAL);
			Waypoint container = group ? manager.createEmptyGroup("Locked", clumpPos, 0) : manager.createEmptyFolder("Locked", 0);
			assertTrue(group ? manager.addMemberToGroup(container, clump) : manager.addMemberToFolder(container, clump));
			container.setLocked(true);
			AtomicInteger saves = new AtomicInteger();
			var controller = controller(manager, new AtomicInteger(), saves, () -> {});

			assertEquals(QuickWaypointController.TapResult.LOCKED, controller.tapNormal(normal, pos, true));
			assertSame(normal, manager.getById(normal.getId()));
			assertSame(clump, manager.getById(clump.getId()));
			assertEquals(1, manager.getClumpData(clump.getId()).size());
			assertEquals(0, saves.get());

			// A clump that is itself locked still only loses the waypoint beside it.
			clump.setLocked(true);
			assertEquals(QuickWaypointController.TapResult.REMOVED_NORMAL, controller.tapNormal(normal, pos, true));
			assertNull(manager.getById(normal.getId()));
			assertEquals(1, manager.getClumpData(clump.getId()).size());
		}
	}

	@Test
	void tappingBesideAnUnlockedClumpStillMovesTheWaypointIn() {
		WaypointManager manager = new WaypointManager();
		BlockPos clumpPos = new BlockPos(70, 70, 70), pos = clumpPos.east();
		Waypoint clump = manager.createWaypoint(clumpPos, "", 0, "", false, Waypoint.Type.CLUMP);
		manager.addMemberToClump(clump, clumpPos, "");
		Waypoint normal = manager.createWaypoint(pos, "Home", 0, "", false, Waypoint.Type.NORMAL);
		var controller = controller(manager, new AtomicInteger(), new AtomicInteger(), () -> {});
		assertEquals(QuickWaypointController.TapResult.MOVED_INTO_CLUMP, controller.tapNormal(normal, pos, true));
		assertNull(manager.getById(normal.getId()));
		assertEquals("Home", manager.getClumpData(clump.getId()).getMembersByPos().get(pos).name());
	}
}
