package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.SharedFolderFixture;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.compat.LoaderPlatform;
import com.wwaypoints.client.screen.UiToast;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Drives the running service's folder read. NeoForge's test loader has the config folder it needs. */
class SharedFolderReconcileTest {
	private static final SharingWorldContext PLACE = new SharingWorldContext("server", "world", "minecraft:overworld", "join", List.of());
	private final WaypointManager manager = WaypointsClient.waypointManager;
	private final WaypointManager friend = SharedFolderFixture.folder("Base");
	private WaypointSharingService service;
	private Object gateState;
	private Object previousConfig;
	@TempDir Path directory;

	@BeforeEach void start() throws Exception {
		Path folder = null;
		try { folder = LoaderPlatform.configFolder(); }
		catch (RuntimeException | LinkageError noLoader) { /* Handled by the assumption. */ }
		assumeTrue(folder != null, "This test runtime has no loader config folder");
		ModPaths.setGameDirOverrideForTests(directory);
		Field config = field(WaypointsClient.class, "config");
		previousConfig = config.get(null);
		config.set(null, new ModConfig());
		// "Checking" keeps every request on this machine.
		Field gate = field(SharingLaunchGate.class, "state");
		gateState = gate.get(SharingLaunchGate.SHARED);
		for (Object value : gate.getType().getEnumConstants()) if ("CHECKING".equals(value.toString())) gate.set(SharingLaunchGate.SHARED, value);
		service = WaypointSharingService.get();
		clean();
	}

	@AfterEach void stop() throws Exception {
		if (service == null) return;
		clean();
		com.wwaypoints.client.WaypointStorage.flushPendingSaves();
		field(SharingLaunchGate.class, "state").set(SharingLaunchGate.SHARED, gateState);
		field(WaypointsClient.class, "config").set(null, previousConfig);
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test void aGuestEditorsUnsentWaypointIsStillThereAndSentAfterRejoining() throws Exception {
		read(1, true);
		SharedFolderFixture.add(manager, "mine", "Mine");
		service.onWorldDisconnect();

		read(1, true);

		assertEquals("Mine", manager.getById("mine").getName());
		assertTrue(uploading());
	}

	@Test void aRestartKeepsTheEditToo() throws Exception {
		SharedFolderFixture.addVariety(friend);
		JsonObject cloud = wire();
		SharingEditAttribution.annotateLocalChanges(cloud, "Friend");
		read(cloud(1, true, cloud));
		SharedFolderFixture.add(manager, "mine", "Mine");
		restart();
		SharedFolderFixture.reload(manager);
		int waypoints = manager.getWaypoints().size();

		read(cloud(1, true, cloud));

		assertNotNull(manager.getById("mine"));
		assertEquals(waypoints, manager.getWaypoints().size());
		assertTrue(uploading());
		assertEquals("Friend", SharingEditAttribution.get("home").editor(), "Untouched waypoints keep their last editor");
	}

	@Test void rejoiningWithoutEditsSendsNothing() throws Exception {
		SharedFolderFixture.addVariety(friend);
		JsonObject cloud = wire();
		SharingEditAttribution.annotateLocalChanges(cloud, "Friend");
		read(cloud(1, true, cloud));
		restart();
		SharedFolderFixture.reload(manager);
		int waypoints = manager.getWaypoints().size();

		read(cloud(1, true, cloud));
		read(cloud(1, true, cloud));

		assertFalse(uploading());
		assertEquals(waypoints, manager.getWaypoints().size());
	}

	@Test void aViewerNeverSendsAndSeesTheSharedVersion() throws Exception {
		read(1, true);
		SharedFolderFixture.add(manager, "mine", "Mine");
		service.onWorldDisconnect();

		read(1, false);
		read(1, true);

		assertNull(manager.getById("mine"));
		assertFalse(uploading());
	}

	@Test void losingAccessNeverSends() throws Exception {
		read(1, true);
		SharedFolderFixture.add(manager, "mine", "Mine");
		service.onWorldDisconnect();

		read();

		assertNotNull(manager.getById("mine"));
		assertFalse(uploading());
	}

	@Test void aNewerFriendEditAndAnUnsentEditAreBothThereAfterRejoining() throws Exception {
		read(1, true);
		SharedFolderFixture.add(manager, "mine", "Mine");
		service.onWorldDisconnect();
		SharedFolderFixture.add(friend, "theirs", "Theirs");

		read(2, true);

		assertNotNull(manager.getById("mine"));
		assertNotNull(manager.getById("theirs"));
	}

	@Test void twoEditorsAddingWaypointsAtTheSameTimeKeepBoth() throws Exception {
		read(1, true);
		SharedFolderFixture.add(manager, "mine", "Mine");
		SharedFolderFixture.add(friend, "theirs", "Theirs");

		read(2, true);

		assertNotNull(manager.getById("mine"));
		assertNotNull(manager.getById("theirs"));
		read(2, true);
		assertTrue(uploading(), "The merged folder still has to reach the friend");
	}

	@Test void aFriendsUpdateWithoutLocalEditsIsTakenOverAndNotSentBack() throws Exception {
		read(1, true);
		SharedFolderFixture.add(friend, "theirs", "Theirs");

		read(2, true);
		read(2, true);

		assertNotNull(manager.getById("theirs"));
		assertFalse(uploading());
	}

	@Test void joiningAgainKeepsTheCopyThatWasEditedAfterLeaving() throws Exception {
		read(1, true);
		state().remove("remote");
		manager.getById("home").setName("My home");

		read(1, false);

		assertEquals("Home", manager.getById("home").getName());
		assertEquals(1, manager.getWaypoints().stream().filter(waypoint -> "My home".equals(waypoint.getName())).count());
		assertEquals("Your own copy was kept", UiToast.current(System.currentTimeMillis()).title());
		assertFalse(uploading());
	}

	private JsonObject wire() { return WaypointSharingCodec.snapshotFolder(friend, "root"); }

	private void read(long revision, boolean canEdit) throws Exception { read(cloud(revision, canEdit, wire())); }

	private static SharingApiClient.SharedFolder cloud(long revision, boolean canEdit, JsonObject folder) {
		return new SharingApiClient.SharedFolder("remote", "Friend", "", false, "server", "world", "minecraft:overworld", "Base",
			revision, folder, List.of(), canEdit, Map.of(), Map.of());
	}

	private void read(SharingApiClient.SharedFolder... folders) throws Exception {
		var reconcile = WaypointSharingService.class.getDeclaredMethod("reconcileFolders", String.class, SharingWorldContext.class, List.class);
		reconcile.setAccessible(true);
		reconcile.invoke(service, "test-session", PLACE, List.of(folders));
	}

	private void restart() throws Exception {
		service.onWorldDisconnect();
		((SharedFolderThrottledEdits) field(WaypointSharingService.class, "folderEdits").get(service)).clear();
		SharingEditAttribution.remove(Set.of("root", "home", "mine", "theirs", "styled", "clump", "nested"));
	}

	private void clean() throws Exception {
		restart();
		((SharedFolderPermissions) field(WaypointSharingService.class, "permissions").get(service)).clear();
		state().remove("remote");
		manager.replaceAll(List.of(), Map.of());
		UiToast.clear();
	}

	private boolean uploading() throws Exception {
		return ((Set<?>) field(WaypointSharingService.class, "folderUpdatesPending").get(service)).contains("remote");
	}

	private SharingStateStore state() throws Exception {
		return (SharingStateStore) field(WaypointSharingService.class, "state").get(service);
	}

	private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
		Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}
}
